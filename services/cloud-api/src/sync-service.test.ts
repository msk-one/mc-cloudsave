import { describe, expect, it } from 'vitest';

import type {
  AccountId,
  DeviceId,
  ObjectHash,
  SnapshotId,
  WorldId,
  WorldManifest
} from '@mc-cloudsave/domain-core';

import { MemoryRecordRepository } from './repository.js';
import { MemoryObjectStorage } from './storage.js';
import { QuotaExceededError, SyncService } from './sync-service.js';

const accountId = '7c3ead19-a37a-4c53-a04a-b1cad9cb6280' as AccountId;
const worldId = '928e1d6d-4264-43a4-99fa-a1126a45fa7a' as WorldId;
const deviceId = '4fbb62a5-1855-4373-a242-94df7dbc4a44' as DeviceId;

describe('SyncService', () => {
  it('issues grants only for missing objects and finalizes idempotently', async () => {
    const records = new MemoryRecordRepository();
    const storage = new MemoryObjectStorage();
    const service = new SyncService(records, storage);
    const manifest = createManifest('a'.repeat(64) as ObjectHash, 5);

    const session = await service.createSession(accountId, { worldId, deviceId, manifest });
    expect(session.disposition).toBe('upload');
    expect(session.missingObjects).toEqual(['a'.repeat(64)]);
    const grants = await service.createUploadGrants(accountId, session.sessionId, session.missingObjects);
    expect(grants[0]?.method).toBe('PUT');

    storage.objects.set(`${accountId}:${'a'.repeat(64)}`, 5);
    const result = await service.finalize(accountId, session.sessionId);
    const repeated = await service.finalize(accountId, session.sessionId);
    expect(result.snapshot.id).toBe(manifest.snapshotId);
    expect(repeated.snapshot.id).toBe(manifest.snapshotId);
    expect(result.quota.usedBytes).toBe(5);
  });

  it('returns a conflict for a stale base snapshot', async () => {
    const records = new MemoryRecordRepository();
    const storage = new MemoryObjectStorage();
    const service = new SyncService(records, storage);
    const firstManifest = createManifest('b'.repeat(64) as ObjectHash, 2);
    const first = await service.createSession(accountId, { worldId, deviceId, manifest: firstManifest });
    storage.objects.set(`${accountId}:${'b'.repeat(64)}`, 2);
    await service.finalize(accountId, first.sessionId);

    const next = createManifest('c'.repeat(64) as ObjectHash, 3);
    const conflict = await service.createSession(accountId, {
      worldId,
      deviceId,
      baseSnapshotId: 'a30be8cf-1537-472f-af4c-80f3a0591851' as SnapshotId,
      manifest: next
    });
    expect(conflict.disposition).toBe('conflict');
    expect(conflict.cloudHeadSnapshotId).toBe(firstManifest.snapshotId);
  });

  it('enforces the account quota before issuing upload grants', async () => {
    const service = new SyncService(new MemoryRecordRepository(), new MemoryObjectStorage());
    const manifest = createManifest('d'.repeat(64) as ObjectHash, 3 * 1024 * 1024 * 1024);
    await expect(service.createSession(accountId, { worldId, deviceId, manifest }))
      .rejects.toBeInstanceOf(QuotaExceededError);
  });

  it('removes trashed snapshots from active quota and restores them within retention', async () => {
    const records = new MemoryRecordRepository();
    const storage = new MemoryObjectStorage();
    const service = new SyncService(records, storage);
    const manifest = createManifest('e'.repeat(64) as ObjectHash, 11);
    const session = await service.createSession(accountId, { worldId, deviceId, manifest });
    storage.objects.set(`${accountId}:${'e'.repeat(64)}`, 11);
    await service.finalize(accountId, session.sessionId);

    const trash = await service.trashSnapshot(accountId, manifest.snapshotId);
    expect(new Date(trash.purgeAfter).getTime() - new Date(trash.trashedAt).getTime())
      .toBe(7 * 24 * 60 * 60_000);
    expect((await service.getAccountProfile(accountId)).quota.usedBytes).toBe(0);
    expect((await service.getAccountProfile(accountId)).quota.reclaimableBytes).toBe(11);

    await service.restoreTrashedSnapshot(accountId, manifest.snapshotId);
    expect((await service.getAccountProfile(accountId)).quota.usedBytes).toBe(11);
    expect((await service.getAccountProfile(accountId)).quota.reclaimableBytes).toBe(0);
  });
});

function createManifest(hash: ObjectHash, sizeBytes: number): WorldManifest {
  const snapshotId = crypto.randomUUID() as SnapshotId;
  return {
    schemaVersion: 1,
    worldId,
    snapshotId,
    createdAt: new Date().toISOString(),
    entries: [{
      path: 'level.dat',
      hash,
      sizeBytes,
      modifiedAt: new Date().toISOString()
    }],
    totalBytes: sizeBytes,
    manifestHash: hash
  };
}
