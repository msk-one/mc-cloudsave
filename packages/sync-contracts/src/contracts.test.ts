import { describe, expect, it } from 'vitest';

import { createSyncSessionRequestSchema } from './index.js';

describe('cloud sync contracts', () => {
  it('rejects filesystem paths in protocol manifests', () => {
    const parsed = createSyncSessionRequestSchema.safeParse({
      worldId: '16f09e50-d0ad-4bf2-b65c-85d099c1777f',
      deviceId: 'ba4ea33c-a6d7-443e-ae5b-1c26f1fb2ce8',
      manifest: {
        schemaVersion: 1,
        worldId: '16f09e50-d0ad-4bf2-b65c-85d099c1777f',
        snapshotId: '53c657b4-2c09-4580-b025-50a1e2a55079',
        createdAt: new Date().toISOString(),
        totalBytes: 1,
        manifestHash: 'a'.repeat(64),
        entries: [{
          path: '/Users/player/.minecraft/saves/world/level.dat',
          hash: 'b'.repeat(64),
          sizeBytes: 1,
          modifiedAt: new Date().toISOString()
        }]
      }
    });

    expect(parsed.success).toBe(false);
  });
});
