import {
  app,
  type HttpRequest,
  type HttpResponseInit,
  type InvocationContext,
  type Timer
} from '@azure/functions';
import {
  deviceIdSchema,
  objectHashSchema,
  snapshotIdSchema,
  syncSessionIdSchema,
  worldIdSchema
} from '@mc-cloudsave/domain-core';
import {
  createSyncSessionRequestSchema,
  uploadGrantRequestSchema
} from '@mc-cloudsave/sync-contracts';
import { z } from 'zod';

import { authenticateRequest, UnauthorizedError } from './auth.js';
import { CosmosRecordRepository } from './repository.js';
import { AzureObjectStorage } from './storage.js';
import { ServiceError, SyncService } from './sync-service.js';

let service: SyncService | null = null;
const getService = (): SyncService => {
  service ??= new SyncService(new CosmosRecordRepository(), new AzureObjectStorage());
  return service;
};

app.http('health', {
  methods: ['GET'],
  authLevel: 'anonymous',
  route: 'health',
  handler: async () => json(200, {
    status: 'ok',
    service: 'mc-cloudsave-api',
    time: new Date().toISOString()
  })
});

app.http('account-get', {
  methods: ['GET'],
  authLevel: 'anonymous',
  route: 'v1/account',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const account = await getService().getAccountProfile(auth.accountId, {
      ...(auth.email ? { email: auth.email } : {}),
      provider: auth.provider
    });
    return json(200, {
      ...account
    });
  })
});

const deviceRegistrationSchema = z.object({
  id: deviceIdSchema,
  name: z.string().min(1).max(120),
  platform: z.enum(['windows', 'macos', 'linux']),
  appVersion: z.string().min(1).max(40)
});

app.http('device-register', {
  methods: ['PUT'],
  authLevel: 'anonymous',
  route: 'v1/devices/current',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const input = deviceRegistrationSchema.parse(await request.json());
    return json(200, await getService().registerDevice(auth.accountId, {
      ...input,
      lastSeenAt: new Date().toISOString()
    }));
  })
});

app.http('device-list', {
  methods: ['GET'],
  authLevel: 'anonymous',
  route: 'v1/devices',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    return json(200, { devices: await getService().listDevices(auth.accountId) });
  })
});

app.http('sync-session-create', {
  methods: ['POST'],
  authLevel: 'anonymous',
  route: 'v1/sync/sessions',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const input = createSyncSessionRequestSchema.parse(await request.json());
    return json(201, await getService().createSession(auth.accountId, input));
  })
});

app.http('sync-upload-grants', {
  methods: ['POST'],
  authLevel: 'anonymous',
  route: 'v1/sync/sessions/{sessionId}/upload-grants',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const sessionId = syncSessionIdSchema.parse(request.params.sessionId);
    const input = uploadGrantRequestSchema.parse(await request.json());
    const grants = await getService().createUploadGrants(auth.accountId, sessionId, input.hashes);
    return json(200, { grants });
  })
});

app.http('sync-finalize', {
  methods: ['POST'],
  authLevel: 'anonymous',
  route: 'v1/sync/sessions/{sessionId}/finalize',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const sessionId = syncSessionIdSchema.parse(request.params.sessionId);
    return json(200, await getService().finalize(auth.accountId, sessionId));
  })
});

app.http('snapshot-list', {
  methods: ['GET'],
  authLevel: 'anonymous',
  route: 'v1/worlds/{worldId}/snapshots',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const worldId = worldIdSchema.parse(request.params.worldId);
    return json(200, { snapshots: await getService().listSnapshots(auth.accountId, worldId) });
  })
});

app.http('snapshot-download-grants', {
  methods: ['POST'],
  authLevel: 'anonymous',
  route: 'v1/snapshots/{snapshotId}/download-grants',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const snapshotId = snapshotIdSchema.parse(request.params.snapshotId);
    const body = z.object({ hashes: z.array(objectHashSchema).min(1).max(256) }).parse(await request.json());
    const grants = await getService().createDownloadGrants(auth.accountId, snapshotId, body.hashes);
    return json(200, { grants });
  })
});

app.http('snapshot-trash', {
  methods: ['DELETE'],
  authLevel: 'anonymous',
  route: 'v1/snapshots/{snapshotId}',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const snapshotId = snapshotIdSchema.parse(request.params.snapshotId);
    return json(202, await getService().trashSnapshot(auth.accountId, snapshotId));
  })
});

app.http('snapshot-trash-restore', {
  methods: ['POST'],
  authLevel: 'anonymous',
  route: 'v1/trash/{snapshotId}/restore',
  handler: withErrors(async (request) => {
    const auth = authenticateRequest(request);
    const snapshotId = snapshotIdSchema.parse(request.params.snapshotId);
    return json(200, {
      snapshot: await getService().restoreTrashedSnapshot(auth.accountId, snapshotId)
    });
  })
});

app.timer('trash-cleanup', {
  schedule: '0 17 3 * * *',
  handler: async (_timer: Timer, context: InvocationContext) => {
    const removed = await getService().cleanupAllExpiredTrash();
    context.log('Expired trash cleanup completed', { removed });
  }
});

function withErrors(
  handler: (request: HttpRequest, context: InvocationContext) => Promise<HttpResponseInit>
): (request: HttpRequest, context: InvocationContext) => Promise<HttpResponseInit> {
  return async (request, context) => {
    try {
      return await handler(request, context);
    } catch (error) {
      const correlationId = context.invocationId;
      if (error instanceof z.ZodError) {
        return json(400, {
          code: 'invalid_request',
          message: 'Request validation failed',
          correlationId,
          details: { issues: error.issues }
        });
      }
      if (error instanceof ServiceError || error instanceof UnauthorizedError) {
        return json(error.status, {
          code: error.code,
          message: error.message,
          correlationId,
          ...('details' in error && error.details ? { details: error.details } : {})
        });
      }
      context.error('Unhandled cloud API error', {
        correlationId,
        error: error instanceof Error ? error.message : String(error)
      });
      return json(500, {
        code: 'internal_error',
        message: 'The service could not complete the request',
        correlationId
      });
    }
  };
}

function json(status: number, jsonBody: unknown): HttpResponseInit {
  return {
    status,
    jsonBody,
    headers: {
      'cache-control': 'no-store',
      'content-type': 'application/json'
    }
  };
}
