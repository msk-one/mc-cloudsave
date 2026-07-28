import { randomUUID } from 'node:crypto';

import {
  type AccountId,
  type AccountProfile,
  type DeviceId,
  type DeviceRef,
  type ObjectHash,
  type QuotaUsage,
  type SnapshotId,
  type SnapshotSummary,
  type SyncSessionId,
  type WorldManifest
} from '@mc-cloudsave/domain-core';
import type {
  CreateSyncSessionRequest,
  CreateSyncSessionResponse,
  FinalizeSyncResponse,
  ObjectGrant
} from '@mc-cloudsave/sync-contracts';

import type {
  AccountRecord,
  DeviceRecord,
  ObjectRecord,
  SnapshotRecord,
  SyncSessionRecord,
  TrashRecord,
  WorldRecord
} from './models.js';
import type { RecordRepository } from './repository.js';
import type { ObjectStorage } from './storage.js';

const BETA_QUOTA_BYTES = 2 * 1024 * 1024 * 1024;

export class SyncService {
  public constructor(
    private readonly records: RecordRepository,
    private readonly storage: ObjectStorage
  ) {}

  public async getOrCreateAccount(
    accountId: AccountId,
    identity?: { email?: string; provider?: 'email' | 'overwolf' }
  ): Promise<AccountRecord> {
    const existing = await this.records.get<AccountRecord>(accountId, 'account');
    if (existing) return existing;
    const account: AccountRecord = {
      id: 'account',
      accountId,
      recordType: 'account',
      ...(identity?.email ? { email: identity.email } : {}),
      linkedProviders: [identity?.provider ?? 'email'],
      entitlement: { planId: 'beta-free', source: 'beta', active: true },
      quota: {
        usedBytes: 0,
        reservedBytes: 0,
        limitBytes: BETA_QUOTA_BYTES,
        reclaimableBytes: 0
      }
    };
    return await this.records.upsert(account);
  }

  public async getAccountProfile(
    accountId: AccountId,
    identity?: { email?: string; provider?: 'email' | 'overwolf' }
  ): Promise<AccountProfile> {
    const account = await this.getOrCreateAccount(accountId, identity);
    return {
      accountId,
      ...(account.email ? { email: account.email } : {}),
      ...(account.displayName ? { displayName: account.displayName } : {}),
      linkedProviders: account.linkedProviders,
      entitlement: account.entitlement,
      quota: account.quota
    };
  }

  public async registerDevice(accountId: AccountId, device: DeviceRef): Promise<DeviceRef> {
    await this.records.upsert<DeviceRecord>({
      id: `device:${device.id}`,
      accountId,
      recordType: 'device',
      deviceId: device.id,
      name: device.name,
      platform: device.platform,
      appVersion: device.appVersion,
      lastSeenAt: device.lastSeenAt
    });
    return device;
  }

  public async listDevices(accountId: AccountId): Promise<DeviceRef[]> {
    const devices = await this.records.query<DeviceRecord>(accountId, 'device');
    return devices.map((device) => ({
      id: device.deviceId,
      name: device.name,
      platform: device.platform,
      appVersion: device.appVersion,
      lastSeenAt: device.lastSeenAt
    })).sort((a, b) => b.lastSeenAt.localeCompare(a.lastSeenAt));
  }

  public async createSession(
    accountId: AccountId,
    input: CreateSyncSessionRequest
  ): Promise<CreateSyncSessionResponse> {
    validateManifestPaths(input);
    const account = await this.getOrCreateAccount(accountId);
    const world = await this.records.get<WorldRecord>(accountId, worldRecordId(input.worldId));

    if (world?.headSnapshotId && world.headSnapshotId !== input.baseSnapshotId) {
      const session = this.newSession(accountId, input, [], 0, 'conflict');
      await this.records.upsert(session);
      return {
        sessionId: session.sessionId,
        disposition: 'conflict',
        missingObjects: [],
        cloudHeadSnapshotId: world.headSnapshotId,
        quota: account.quota
      };
    }

    const uniqueEntries = new Map(input.manifest.entries.map((entry) => [entry.hash, entry]));
    const missingObjects: ObjectHash[] = [];
    let reservedBytes = 0;
    for (const entry of uniqueEntries.values()) {
      const record = await this.records.get<ObjectRecord>(accountId, objectRecordId(entry.hash));
      if (!record && !(await this.storage.hasObject(accountId, entry.hash as ObjectHash, entry.sizeBytes))) {
        missingObjects.push(entry.hash as ObjectHash);
        reservedBytes += entry.sizeBytes;
      }
    }

    if (account.quota.usedBytes + account.quota.reservedBytes + reservedBytes > account.quota.limitBytes) {
      throw new QuotaExceededError(account.quota, reservedBytes);
    }

    if (world?.headSnapshotId) {
      const head = await this.records.get<SnapshotRecord>(accountId, snapshotRecordId(world.headSnapshotId));
      if (head) {
        const headManifest = await this.storage.readManifest(accountId, head.manifestBlobName);
        if (headManifest.manifestHash === input.manifest.manifestHash) {
          return {
            sessionId: randomUUID() as SyncSessionId,
            disposition: 'up-to-date',
            missingObjects: [],
            cloudHeadSnapshotId: world.headSnapshotId,
            quota: account.quota
          };
        }
      }
    }

    const session = this.newSession(accountId, input, missingObjects, reservedBytes, 'pending');
    account.quota.reservedBytes += reservedBytes;
    await this.records.upsert(account);
    await this.records.upsert(session);
    return {
      sessionId: session.sessionId,
      disposition: 'upload',
      missingObjects,
      ...(world?.headSnapshotId ? { cloudHeadSnapshotId: world.headSnapshotId } : {}),
      quota: account.quota
    };
  }

  public async createUploadGrants(
    accountId: AccountId,
    sessionId: SyncSessionId,
    hashes: ObjectHash[]
  ): Promise<ObjectGrant[]> {
    const session = await this.requireSession(accountId, sessionId);
    if (session.state !== 'pending') throw new ConflictError('Sync session is not pending');
    const allowed = new Set(session.missingObjects);
    for (const hash of hashes) {
      if (!allowed.has(hash)) throw new ForbiddenObjectError(hash);
    }
    return await Promise.all(hashes.map(async (hash) =>
      await this.storage.createObjectGrant(accountId, hash, 'PUT')
    ));
  }

  public async finalize(accountId: AccountId, sessionId: SyncSessionId): Promise<FinalizeSyncResponse> {
    const session = await this.requireSession(accountId, sessionId);
    if (session.state === 'complete') {
      const existing = await this.records.get<SnapshotRecord>(
        accountId,
        snapshotRecordId(session.manifest.snapshotId)
      );
      if (!existing) throw new Error('Completed session snapshot is missing');
      const account = await this.getOrCreateAccount(accountId);
      return { snapshot: existing.snapshot, quota: account.quota };
    }
    if (session.state !== 'pending') throw new ConflictError('Sync session cannot be finalized');
    if (new Date(session.expiresAt).getTime() <= Date.now()) throw new ConflictError('Sync session expired');

    const uniqueEntries = new Map(session.manifest.entries.map((entry) => [entry.hash, entry]));
    for (const hash of session.missingObjects) {
      const entry = uniqueEntries.get(hash);
      if (!entry || !(await this.storage.hasObject(accountId, hash as ObjectHash, entry.sizeBytes))) {
        throw new MissingObjectError(hash);
      }
    }

    const manifestBlobName = await this.storage.writeManifest(
      accountId,
      session.manifest.snapshotId,
      session.manifest
    );
    const worldId = session.worldId;
    const world = await this.records.get<WorldRecord>(accountId, worldRecordId(worldId));
    if (world?.headSnapshotId && world.headSnapshotId !== session.baseSnapshotId) {
      throw new ConflictError('Cloud head changed while the session was uploading');
    }

    const snapshot: SnapshotSummary = {
      id: session.manifest.snapshotId,
      worldId,
      ...(session.baseSnapshotId ? { parentSnapshotId: session.baseSnapshotId } : {}),
      createdAt: session.manifest.createdAt,
      sourceDeviceId: session.deviceId,
      pinned: false,
      totalBytes: session.manifest.totalBytes,
      objectCount: session.manifest.entries.length,
      state: 'cloud'
    };

    for (const entry of uniqueEntries.values()) {
      const id = objectRecordId(entry.hash);
      const existing = await this.records.get<ObjectRecord>(accountId, id);
      await this.records.upsert<ObjectRecord>({
        id,
        accountId,
        recordType: 'object',
        hash: entry.hash,
        sizeBytes: entry.sizeBytes,
        referenceCount: (existing?.referenceCount ?? 0) + 1
      });
    }

    await this.records.upsert<SnapshotRecord>({
      id: snapshotRecordId(snapshot.id),
      accountId,
      recordType: 'snapshot',
      snapshot,
      manifestBlobName
    });
    await this.records.upsert<WorldRecord>({
      id: worldRecordId(worldId),
      accountId,
      recordType: 'world',
      worldId,
      name: world?.name ?? 'Minecraft World',
      headSnapshotId: snapshot.id
    });

    const account = await this.getOrCreateAccount(accountId);
    account.quota.reservedBytes = Math.max(0, account.quota.reservedBytes - session.reservedBytes);
    account.quota.usedBytes += session.reservedBytes;
    session.state = 'complete';
    await this.records.upsert(account);
    await this.records.upsert(session);
    return { snapshot, quota: account.quota };
  }

  public async listSnapshots(accountId: AccountId, worldId: string): Promise<SnapshotSummary[]> {
    const records = await this.records.query<SnapshotRecord>(accountId, 'snapshot');
    return records
      .filter((record) => record.snapshot.worldId === worldId && !record.trashedAt)
      .map((record) => record.snapshot)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  public async createDownloadGrants(
    accountId: AccountId,
    snapshotId: SnapshotId,
    hashes: ObjectHash[]
  ): Promise<ObjectGrant[]> {
    const snapshot = await this.records.get<SnapshotRecord>(accountId, snapshotRecordId(snapshotId));
    if (!snapshot || snapshot.trashedAt) throw new NotFoundError('Snapshot not found');
    const manifest = await this.storage.readManifest(accountId, snapshot.manifestBlobName);
    const allowed = new Set(manifest.entries.map((entry) => entry.hash));
    for (const hash of hashes) {
      if (!allowed.has(hash)) throw new ForbiddenObjectError(hash);
    }
    return await Promise.all(hashes.map(async (hash) =>
      await this.storage.createObjectGrant(accountId, hash, 'GET')
    ));
  }

  public async trashSnapshot(accountId: AccountId, snapshotId: SnapshotId): Promise<TrashRecord> {
    const record = await this.records.get<SnapshotRecord>(accountId, snapshotRecordId(snapshotId));
    if (!record) throw new NotFoundError('Snapshot not found');
    const existingTrash = await this.records.get<TrashRecord>(accountId, trashRecordId(snapshotId));
    if (existingTrash) return existingTrash;

    const manifest = await this.storage.readManifest(accountId, record.manifestBlobName);
    const account = await this.getOrCreateAccount(accountId);
    for (const entry of uniqueManifestEntries(manifest)) {
      const object = await this.records.get<ObjectRecord>(accountId, objectRecordId(entry.hash));
      if (!object || object.referenceCount <= 0) continue;
      object.referenceCount -= 1;
      if (object.referenceCount === 0) {
        account.quota.usedBytes = Math.max(0, account.quota.usedBytes - object.sizeBytes);
        account.quota.reclaimableBytes += object.sizeBytes;
      }
      await this.records.upsert(object);
    }

    const trashedAt = new Date().toISOString();
    const trash: TrashRecord = {
      id: trashRecordId(snapshotId),
      accountId,
      recordType: 'trash',
      trashId: randomUUID(),
      snapshotId,
      trashedAt,
      purgeAfter: new Date(Date.now() + 7 * 24 * 60 * 60_000).toISOString()
    };
    record.trashedAt = trashedAt;
    record.purgeAfter = trash.purgeAfter;
    record.snapshot = { ...record.snapshot, state: 'trashed' };

    const world = await this.records.get<WorldRecord>(accountId, worldRecordId(record.snapshot.worldId));
    if (world?.headSnapshotId === snapshotId) {
      if (record.snapshot.parentSnapshotId) world.headSnapshotId = record.snapshot.parentSnapshotId;
      else delete world.headSnapshotId;
      await this.records.upsert(world);
    }
    await this.records.upsert(account);
    await this.records.upsert(record);
    await this.records.upsert(trash);
    return trash;
  }

  public async restoreTrashedSnapshot(accountId: AccountId, snapshotId: SnapshotId): Promise<SnapshotSummary> {
    const trash = await this.records.get<TrashRecord>(accountId, trashRecordId(snapshotId));
    const record = await this.records.get<SnapshotRecord>(accountId, snapshotRecordId(snapshotId));
    if (!trash || !record || !record.trashedAt) throw new NotFoundError('Trashed snapshot not found');
    if (new Date(trash.purgeAfter).getTime() <= Date.now()) throw new ConflictError('Trash retention has expired');

    const manifest = await this.storage.readManifest(accountId, record.manifestBlobName);
    const account = await this.getOrCreateAccount(accountId);
    const objects: ObjectRecord[] = [];
    let restoredBytes = 0;
    for (const entry of uniqueManifestEntries(manifest)) {
      const object = await this.records.get<ObjectRecord>(accountId, objectRecordId(entry.hash));
      if (!object) throw new MissingObjectError(entry.hash);
      if (object.referenceCount === 0) restoredBytes += object.sizeBytes;
      objects.push(object);
    }
    if (account.quota.usedBytes + account.quota.reservedBytes + restoredBytes > account.quota.limitBytes) {
      throw new QuotaExceededError(account.quota, restoredBytes);
    }
    for (const object of objects) {
      if (object.referenceCount === 0) {
        account.quota.usedBytes += object.sizeBytes;
        account.quota.reclaimableBytes = Math.max(0, account.quota.reclaimableBytes - object.sizeBytes);
      }
      object.referenceCount += 1;
      await this.records.upsert(object);
    }

    delete record.trashedAt;
    delete record.purgeAfter;
    record.snapshot = { ...record.snapshot, state: 'cloud' };
    const world = await this.records.get<WorldRecord>(accountId, worldRecordId(record.snapshot.worldId));
    if (world) {
      world.headSnapshotId = snapshotId;
      await this.records.upsert(world);
    }
    await this.records.upsert(account);
    await this.records.upsert(record);
    await this.records.delete(accountId, trash.id);
    return record.snapshot;
  }

  public async cleanupExpiredTrash(accountId: AccountId, now = new Date()): Promise<number> {
    const trash = await this.records.query<TrashRecord>(accountId, 'trash');
    const account = await this.getOrCreateAccount(accountId);
    let removed = 0;
    for (const item of trash) {
      if (new Date(item.purgeAfter) > now) continue;
      const snapshot = await this.records.get<SnapshotRecord>(accountId, snapshotRecordId(item.snapshotId));
      if (snapshot) {
        const manifest = await this.storage.readManifest(accountId, snapshot.manifestBlobName);
        for (const entry of uniqueManifestEntries(manifest)) {
          const object = await this.records.get<ObjectRecord>(accountId, objectRecordId(entry.hash));
          if (object?.referenceCount === 0) {
            await this.storage.deleteObject(accountId, entry.hash);
            await this.records.delete(accountId, object.id);
            account.quota.reclaimableBytes = Math.max(0, account.quota.reclaimableBytes - object.sizeBytes);
          }
        }
        await this.storage.deleteManifest(accountId, snapshot.manifestBlobName);
        await this.records.delete(accountId, snapshot.id);
      }
      await this.records.delete(accountId, item.id);
      removed += 1;
    }
    if (removed > 0) await this.records.upsert(account);
    return removed;
  }

  public async cleanupAllExpiredTrash(now = new Date()): Promise<number> {
    const trash = await this.records.queryAll<TrashRecord>('trash');
    const accountIds = [...new Set(
      trash.filter((item) => new Date(item.purgeAfter) <= now).map((item) => item.accountId)
    )];
    let removed = 0;
    for (const accountId of accountIds) {
      removed += await this.cleanupExpiredTrash(accountId, now);
    }
    return removed;
  }

  private newSession(
    accountId: AccountId,
    input: CreateSyncSessionRequest,
    missingObjects: ObjectHash[],
    reservedBytes: number,
    state: SyncSessionRecord['state']
  ): SyncSessionRecord {
    const sessionId = randomUUID() as SyncSessionId;
    return {
      id: sessionRecordId(sessionId),
      accountId,
      recordType: 'sync-session',
      sessionId,
      worldId: input.worldId,
      deviceId: input.deviceId as DeviceId,
      manifest: input.manifest as WorldManifest,
      ...(input.baseSnapshotId ? { baseSnapshotId: input.baseSnapshotId } : {}),
      missingObjects,
      reservedBytes,
      state,
      createdAt: new Date().toISOString(),
      expiresAt: new Date(Date.now() + 30 * 60_000).toISOString()
    };
  }

  private async requireSession(accountId: AccountId, sessionId: SyncSessionId): Promise<SyncSessionRecord> {
    const session = await this.records.get<SyncSessionRecord>(accountId, sessionRecordId(sessionId));
    if (!session) throw new NotFoundError('Sync session not found');
    return session;
  }
}

function uniqueManifestEntries(manifest: WorldManifest) {
  return [...new Map(manifest.entries.map((entry) => [entry.hash, entry])).values()];
}

export class ServiceError extends Error {
  public constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly details?: Record<string, unknown>
  ) {
    super(message);
  }
}

export class QuotaExceededError extends ServiceError {
  public constructor(quota: QuotaUsage, requestedBytes: number) {
    super(409, 'quota_exceeded', 'The account does not have enough cloud storage', { quota, requestedBytes });
  }
}
export class ConflictError extends ServiceError {
  public constructor(message: string) { super(409, 'sync_conflict', message); }
}
export class MissingObjectError extends ServiceError {
  public constructor(hash: string) { super(409, 'missing_object', `Uploaded object is missing: ${hash}`); }
}
export class ForbiddenObjectError extends ServiceError {
  public constructor(hash: string) { super(403, 'object_not_allowed', `Object is not part of this operation: ${hash}`); }
}
export class NotFoundError extends ServiceError {
  public constructor(message: string) { super(404, 'not_found', message); }
}

function validateManifestPaths(input: CreateSyncSessionRequest): void {
  const folded = new Set<string>();
  for (const entry of input.manifest.entries) {
    if (entry.path.startsWith('/') || entry.path.includes('\\') || entry.path.split('/').includes('..')) {
      throw new ServiceError(400, 'invalid_manifest_path', `Unsafe manifest path: ${entry.path}`);
    }
    const key = entry.path.toLocaleLowerCase('en-US');
    if (folded.has(key)) throw new ServiceError(400, 'case_collision', `Path collision: ${entry.path}`);
    folded.add(key);
  }
}

const worldRecordId = (worldId: string): string => `world:${worldId}`;
const snapshotRecordId = (snapshotId: string): string => `snapshot:${snapshotId}`;
const objectRecordId = (hash: string): string => `object:${hash}`;
const sessionRecordId = (sessionId: string): string => `session:${sessionId}`;
const trashRecordId = (snapshotId: string): string => `trash:${snapshotId}`;
