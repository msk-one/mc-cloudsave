import { BlockBlobClient } from '@azure/storage-blob';
import type { ObjectHash } from '@mc-cloudsave/domain-core';
import {
  apiErrorSchema,
  createSyncSessionResponseSchema,
  finalizeSyncResponseSchema,
  uploadGrantResponseSchema,
  type CloudSyncApi,
  type CreateSyncSessionRequest,
  type CreateSyncSessionResponse,
  type FinalizeSyncResponse,
  type ObjectGrant,
  type UploadGrantRequest
} from '@mc-cloudsave/sync-contracts';

export interface CloudSyncClientOptions {
  apiBaseUrl: string;
  getAccessToken: () => Promise<string | null>;
}

export class CloudSyncClient implements CloudSyncApi {
  public constructor(private readonly options: CloudSyncClientOptions) {}

  public async createSession(
    input: CreateSyncSessionRequest,
    signal?: AbortSignal
  ): Promise<CreateSyncSessionResponse> {
    const response = await this.request('/v1/sync/sessions', {
      method: 'POST',
      body: JSON.stringify(input),
      ...(signal ? { signal } : {})
    });
    return createSyncSessionResponseSchema.parse(await response.json());
  }

  public async getUploadGrants(
    sessionId: string,
    input: UploadGrantRequest,
    signal?: AbortSignal
  ): Promise<ObjectGrant[]> {
    const response = await this.request(`/v1/sync/sessions/${encodeURIComponent(sessionId)}/upload-grants`, {
      method: 'POST',
      body: JSON.stringify(input),
      ...(signal ? { signal } : {})
    });
    return uploadGrantResponseSchema.parse(await response.json()).grants;
  }

  public async finalize(sessionId: string, signal?: AbortSignal): Promise<FinalizeSyncResponse> {
    const response = await this.request(`/v1/sync/sessions/${encodeURIComponent(sessionId)}/finalize`, {
      method: 'POST',
      ...(signal ? { signal } : {})
    });
    return finalizeSyncResponseSchema.parse(await response.json());
  }

  public async uploadObject(
    grant: ObjectGrant,
    filePath: string,
    options: {
      signal?: AbortSignal;
      onProgress?: (uploadedBytes: number) => void;
    } = {}
  ): Promise<void> {
    if (grant.method !== 'PUT') throw new Error('Upload requires a PUT grant');
    const client = new BlockBlobClient(grant.url);
    await client.uploadFile(filePath, {
      ...(options.signal ? { abortSignal: options.signal } : {}),
      conditions: { ifNoneMatch: '*' },
      onProgress: (event) => options.onProgress?.(event.loadedBytes)
    }).catch((error: unknown) => {
      // An immutable object may already exist because another device won the race.
      if (!isAzureStatus(error, 409) && !isAzureStatus(error, 412)) throw error;
    });
  }

  public async downloadObject(
    grant: ObjectGrant,
    filePath: string,
    options: {
      signal?: AbortSignal;
      onProgress?: (downloadedBytes: number) => void;
    } = {}
  ): Promise<void> {
    if (grant.method !== 'GET') throw new Error('Download requires a GET grant');
    const client = new BlockBlobClient(grant.url);
    await client.downloadToFile(filePath, 0, undefined, {
      ...(options.signal ? { abortSignal: options.signal } : {}),
      onProgress: (event) => options.onProgress?.(event.loadedBytes)
    });
  }

  public async getDownloadGrants(
    snapshotId: string,
    hashes: ObjectHash[],
    signal?: AbortSignal
  ): Promise<ObjectGrant[]> {
    const response = await this.request(`/v1/snapshots/${encodeURIComponent(snapshotId)}/download-grants`, {
      method: 'POST',
      body: JSON.stringify({ hashes }),
      ...(signal ? { signal } : {})
    });
    return uploadGrantResponseSchema.parse(await response.json()).grants;
  }

  private async request(pathname: string, init: RequestInit): Promise<Response> {
    const accessToken = await this.options.getAccessToken();
    if (!accessToken) throw new Error('Cloud account is not authenticated');
    const base = this.options.apiBaseUrl.replace(/\/+$/, '');
    const response = await fetch(`${base}${pathname}`, {
      ...init,
      headers: {
        'content-type': 'application/json',
        authorization: `Bearer ${accessToken}`,
        ...init.headers
      }
    });
    if (!response.ok) {
      const value: unknown = await response.json().catch(() => null);
      const parsed = apiErrorSchema.safeParse(value);
      throw new CloudApiError(
        response.status,
        parsed.success ? parsed.data.code : 'cloud_api_error',
        parsed.success ? parsed.data.message : `Cloud API returned ${response.status}`
      );
    }
    return response;
  }
}

export class CloudApiError extends Error {
  public constructor(
    public readonly status: number,
    public readonly code: string,
    message: string
  ) {
    super(message);
    this.name = 'CloudApiError';
  }
}

function isAzureStatus(error: unknown, status: number): boolean {
  return error instanceof Error
    && 'statusCode' in error
    && (error as { statusCode?: unknown }).statusCode === status;
}
