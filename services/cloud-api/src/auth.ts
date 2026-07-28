import type { HttpRequest } from '@azure/functions';
import type { AccountId } from '@mc-cloudsave/domain-core';
import { v5 as uuidv5 } from 'uuid';

const ACCOUNT_NAMESPACE = '676da8c5-b27e-43d0-967a-ecc76224bb05';

interface EasyAuthPrincipal {
  auth_typ?: string;
  claims?: Array<{ typ?: string; val?: string }>;
  name_typ?: string;
  role_typ?: string;
}

export interface AuthContext {
  accountId: AccountId;
  providerSubject: string;
  email?: string;
  provider: 'email' | 'overwolf';
}

export function authenticateRequest(request: HttpRequest): AuthContext {
  const encoded = request.headers.get('x-ms-client-principal');
  if (encoded) {
    const principal = JSON.parse(Buffer.from(encoded, 'base64').toString('utf8')) as EasyAuthPrincipal;
    const claims = new Map((principal.claims ?? []).map((claim) => [claim.typ ?? '', claim.val ?? '']));
    const subject = claims.get('http://schemas.xmlsoap.org/ws/2005/05/identity/claims/nameidentifier')
      ?? claims.get('sub');
    if (!subject) throw new UnauthorizedError('Authenticated principal is missing a subject');
    const issuer = claims.get('iss') ?? '';
    const email = claims.get('emails')
      ?? claims.get('http://schemas.xmlsoap.org/ws/2005/05/identity/claims/emailaddress');
    return {
      accountId: uuidv5(`${issuer}:${subject}`, ACCOUNT_NAMESPACE) as AccountId,
      providerSubject: subject,
      ...(email ? { email } : {}),
      provider: issuer.includes('overwolf') ? 'overwolf' : 'email'
    };
  }

  if (process.env.ALLOW_DEV_AUTH === 'true') {
    const developmentId = request.headers.get('x-dev-account-id');
    if (developmentId && /^[0-9a-f-]{36}$/i.test(developmentId)) {
      return {
        accountId: developmentId as AccountId,
        providerSubject: developmentId,
        provider: 'email'
      };
    }
  }
  throw new UnauthorizedError('Authentication is required');
}

export class UnauthorizedError extends Error {
  public readonly status = 401;
  public readonly code = 'unauthorized';
}
