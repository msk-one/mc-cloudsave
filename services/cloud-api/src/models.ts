import type {
  AccountId,
  DeviceId,
  Entitlement,
  ObjectHash,
  QuotaUsage,
  SnapshotId,
  SnapshotSummary,
  SyncSessionId,
  WorldId,
  WorldManifest
} from '@mc-cloudsave/domain-core';

export interface BaseRecord {
  id: string;
  accountId: AccountId;
  recordType: string;
}

export interface AccountRecord extends BaseRecord {
  recordType: 'account';
  email?: string;
  displayName?: string;
  linkedProviders: Array<'email' | 'overwolf'>;
  entitlement: Entitlement;
  quota: QuotaUsage;
}

export interface WorldRecord extends BaseRecord {
  recordType: 'world';
  worldId: WorldId;
  name: string;
  headSnapshotId?: SnapshotId;
  trashedAt?: string;
  purgeAfter?: string;
}

export interface SnapshotRecord extends BaseRecord {
  recordType: 'snapshot';
  snapshot: SnapshotSummary;
  manifestBlobName: string;
  trashedAt?: string;
  purgeAfter?: string;
}

export interface ObjectRecord extends BaseRecord {
  recordType: 'object';
  hash: ObjectHash;
  sizeBytes: number;
  referenceCount: number;
}

export interface SyncSessionRecord extends BaseRecord {
  recordType: 'sync-session';
  sessionId: SyncSessionId;
  worldId: WorldId;
  deviceId: DeviceId;
  manifest: WorldManifest;
  baseSnapshotId?: SnapshotId;
  missingObjects: ObjectHash[];
  reservedBytes: number;
  state: 'pending' | 'conflict' | 'complete' | 'expired';
  createdAt: string;
  expiresAt: string;
}

export interface DeviceRecord extends BaseRecord {
  recordType: 'device';
  deviceId: DeviceId;
  name: string;
  platform: 'windows' | 'macos' | 'linux';
  appVersion: string;
  lastSeenAt: string;
}

export interface AuthIdentityRecord extends BaseRecord {
  recordType: 'auth-identity';
  provider: 'email' | 'overwolf';
  providerSubjectHash: string;
  linkedAt: string;
}

export interface ConflictCloudRecord extends BaseRecord {
  recordType: 'conflict';
  conflictId: string;
  worldId: WorldId;
  cloudSnapshotId: SnapshotId;
  localSnapshotId: SnapshotId;
  createdAt: string;
  status: 'open' | 'resolved';
  resolution?: 'use-cloud' | 'use-device' | 'keep-both';
}

export interface TrashRecord extends BaseRecord {
  recordType: 'trash';
  trashId: string;
  snapshotId: SnapshotId;
  trashedAt: string;
  purgeAfter: string;
}

export type CloudRecord =
  | AccountRecord
  | WorldRecord
  | SnapshotRecord
  | ObjectRecord
  | SyncSessionRecord
  | DeviceRecord
  | AuthIdentityRecord
  | ConflictCloudRecord
  | TrashRecord;
