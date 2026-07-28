import {
  objectHashSchema,
  quotaUsageSchema,
  snapshotIdSchema,
  snapshotSummarySchema,
  syncSessionIdSchema,
  worldIdSchema,
  worldManifestSchema
} from '@mc-cloudsave/domain-core';
import { z } from 'zod';

export const createSyncSessionRequestSchema = z.object({
  worldId: worldIdSchema,
  baseSnapshotId: snapshotIdSchema.optional(),
  manifest: worldManifestSchema,
  deviceId: z.string().uuid()
});

export const createSyncSessionResponseSchema = z.object({
  sessionId: syncSessionIdSchema,
  disposition: z.enum(['upload', 'up-to-date', 'conflict']),
  missingObjects: z.array(objectHashSchema),
  cloudHeadSnapshotId: snapshotIdSchema.optional(),
  quota: quotaUsageSchema
});

export const uploadGrantRequestSchema = z.object({
  hashes: z.array(objectHashSchema).min(1).max(256)
});

export const objectGrantSchema = z.object({
  hash: objectHashSchema,
  url: z.string().url(),
  expiresAt: z.string().datetime(),
  method: z.enum(['PUT', 'GET'])
});

export const uploadGrantResponseSchema = z.object({
  grants: z.array(objectGrantSchema)
});

export const finalizeSyncResponseSchema = z.object({
  snapshot: snapshotSummarySchema,
  quota: quotaUsageSchema
});

export const cloudManifestResponseSchema = z.object({
  manifest: worldManifestSchema,
  downloadGrantEndpoint: z.string().min(1)
});

export const apiErrorSchema = z.object({
  code: z.string(),
  message: z.string(),
  correlationId: z.string().optional(),
  details: z.record(z.unknown()).optional()
});

export type CreateSyncSessionRequest = z.infer<typeof createSyncSessionRequestSchema>;
export type CreateSyncSessionResponse = z.infer<typeof createSyncSessionResponseSchema>;
export type UploadGrantRequest = z.infer<typeof uploadGrantRequestSchema>;
export type ObjectGrant = z.infer<typeof objectGrantSchema>;
export type UploadGrantResponse = z.infer<typeof uploadGrantResponseSchema>;
export type FinalizeSyncResponse = z.infer<typeof finalizeSyncResponseSchema>;

export interface CloudSyncApi {
  createSession(input: CreateSyncSessionRequest, signal?: AbortSignal): Promise<CreateSyncSessionResponse>;
  getUploadGrants(sessionId: string, input: UploadGrantRequest, signal?: AbortSignal): Promise<ObjectGrant[]>;
  finalize(sessionId: string, signal?: AbortSignal): Promise<FinalizeSyncResponse>;
}
