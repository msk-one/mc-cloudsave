import { createHash, randomBytes } from 'node:crypto';
import { createServer } from 'node:http';

import { shell } from 'electron';

import { accountProfileSchema, type AccountProfile } from '@mc-cloudsave/domain-core';

import type { ConfigStore } from './config-store.js';
import type { CredentialStore } from './credential-store.js';

interface StoredTokens {
  accessToken: string;
  refreshToken?: string;
  expiresAt: number;
}

export class AuthService {
  public constructor(
    private readonly configStore: ConfigStore,
    private readonly credentials: CredentialStore
  ) {}

  public async beginSignIn(): Promise<boolean> {
    const config = await this.configStore.getConfig();
    if (!config.externalIdAuthority || !config.externalIdClientId || !config.externalIdApiScope) {
      throw new Error('Microsoft Entra External ID is not configured');
    }

    const verifier = base64Url(randomBytes(64));
    const challenge = base64Url(createHash('sha256').update(verifier).digest());
    const state = base64Url(randomBytes(32));
    const nonce = base64Url(randomBytes(32));
    const callback = await createLoopbackCallback(state);
    const scopes = `openid offline_access ${config.externalIdApiScope}`;
    const authorizationUrl = new URL(`${trimSlash(config.externalIdAuthority)}/oauth2/v2.0/authorize`);
    authorizationUrl.search = new URLSearchParams({
      client_id: config.externalIdClientId,
      response_type: 'code',
      redirect_uri: callback.redirectUri,
      response_mode: 'query',
      scope: scopes,
      code_challenge: challenge,
      code_challenge_method: 'S256',
      state,
      nonce
    }).toString();

    await shell.openExternal(authorizationUrl.toString());
    const code = await callback.waitForCode();
    const tokenResponse = await fetch(`${trimSlash(config.externalIdAuthority)}/oauth2/v2.0/token`, {
      method: 'POST',
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        client_id: config.externalIdClientId,
        grant_type: 'authorization_code',
        code,
        redirect_uri: callback.redirectUri,
        code_verifier: verifier,
        scope: scopes
      })
    });
    const body = await tokenResponse.json() as Record<string, unknown>;
    if (!tokenResponse.ok || typeof body.access_token !== 'string') {
      throw new Error('External ID token exchange failed');
    }
    if (typeof body.id_token !== 'string' || jwtPayload(body.id_token).nonce !== nonce) {
      throw new Error('External ID nonce validation failed');
    }
    const expiresIn = typeof body.expires_in === 'number' ? body.expires_in : 3600;
    await this.credentials.set(JSON.stringify({
      accessToken: body.access_token,
      ...(typeof body.refresh_token === 'string' ? { refreshToken: body.refresh_token } : {}),
      expiresAt: Date.now() + expiresIn * 1000
    } satisfies StoredTokens));
    return true;
  }

  public async getAccessToken(): Promise<string | null> {
    const tokens = await this.readTokens();
    if (!tokens) return null;
    if (tokens.expiresAt > Date.now() + 60_000) return tokens.accessToken;
    if (!tokens.refreshToken) return null;
    return await this.refresh(tokens.refreshToken);
  }

  public async getAccount(): Promise<AccountProfile | null> {
    const config = await this.configStore.getConfig();
    const token = await this.getAccessToken();
    if (!token || !config.cloudApiBaseUrl) return null;
    const response = await fetch(`${trimSlash(config.cloudApiBaseUrl)}/v1/account`, {
      headers: { authorization: `Bearer ${token}` }
    });
    if (response.status === 401) return null;
    if (!response.ok) throw new Error(`Account API returned ${response.status}`);
    return accountProfileSchema.parse(await response.json()) as AccountProfile;
  }

  public async signOut(): Promise<void> {
    await this.credentials.clear();
  }

  private async refresh(refreshToken: string): Promise<string | null> {
    const config = await this.configStore.getConfig();
    const response = await fetch(`${trimSlash(config.externalIdAuthority)}/oauth2/v2.0/token`, {
      method: 'POST',
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        client_id: config.externalIdClientId,
        grant_type: 'refresh_token',
        refresh_token: refreshToken,
        scope: `openid offline_access ${config.externalIdApiScope}`
      })
    });
    const body = await response.json() as Record<string, unknown>;
    if (!response.ok || typeof body.access_token !== 'string') {
      await this.credentials.clear();
      return null;
    }
    const expiresIn = typeof body.expires_in === 'number' ? body.expires_in : 3600;
    const updated: StoredTokens = {
      accessToken: body.access_token,
      refreshToken: typeof body.refresh_token === 'string' ? body.refresh_token : refreshToken,
      expiresAt: Date.now() + expiresIn * 1000
    };
    await this.credentials.set(JSON.stringify(updated));
    return updated.accessToken;
  }

  private async readTokens(): Promise<StoredTokens | null> {
    try {
      const raw = await this.credentials.get();
      if (!raw) return null;
      const value = JSON.parse(raw) as Partial<StoredTokens>;
      return typeof value.accessToken === 'string' && typeof value.expiresAt === 'number'
        ? value as StoredTokens
        : null;
    } catch {
      return null;
    }
  }
}

async function createLoopbackCallback(expectedState: string): Promise<{
  redirectUri: string;
  waitForCode: () => Promise<string>;
}> {
  let resolveCode!: (code: string) => void;
  let rejectCode!: (error: Error) => void;
  const result = new Promise<string>((resolve, reject) => {
    resolveCode = resolve;
    rejectCode = reject;
  });
  const server = createServer((request, response) => {
    const url = new URL(request.url ?? '/', 'http://127.0.0.1');
    const code = url.searchParams.get('code');
    const state = url.searchParams.get('state');
    const error = url.searchParams.get('error_description') ?? url.searchParams.get('error');
    response.writeHead(code && state === expectedState ? 200 : 400, { 'content-type': 'text/plain; charset=utf-8' });
    response.end(code && state === expectedState ? 'Sign-in complete. You can return to MC Cloud Save.' : 'Sign-in failed.');
    server.close();
    if (error) rejectCode(new Error(`External ID authorization failed: ${error}`));
    else if (!code || state !== expectedState) rejectCode(new Error('External ID callback validation failed'));
    else resolveCode(code);
  });
  await new Promise<void>((resolve, reject) => {
    server.once('error', reject);
    server.listen(0, '127.0.0.1', () => resolve());
  });
  const address = server.address();
  if (!address || typeof address === 'string') throw new Error('Could not open loopback callback');
  const timeout = setTimeout(() => {
    server.close();
    rejectCode(new Error('External ID sign-in timed out'));
  }, 180_000);
  return {
    redirectUri: `http://127.0.0.1:${address.port}/callback`,
    waitForCode: async () => await result.finally(() => clearTimeout(timeout))
  };
}

function jwtPayload(token: string): Record<string, unknown> {
  const encoded = token.split('.')[1];
  if (!encoded) throw new Error('Invalid ID token');
  return JSON.parse(Buffer.from(encoded, 'base64url').toString('utf8')) as Record<string, unknown>;
}

function trimSlash(value: string): string {
  return value.replace(/\/+$/, '');
}

function base64Url(value: Buffer): string {
  return value.toString('base64url');
}
