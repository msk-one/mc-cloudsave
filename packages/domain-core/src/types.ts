export type Brand<T, TBrand extends string> = T & { readonly __brand: TBrand };

export type AccountId = Brand<string, 'AccountId'>;
export type DeviceId = Brand<string, 'DeviceId'>;
export type InstallationId = Brand<string, 'InstallationId'>;
export type WorldId = Brand<string, 'WorldId'>;
export type SnapshotId = Brand<string, 'SnapshotId'>;
export type SyncSessionId = Brand<string, 'SyncSessionId'>;
export type ObjectHash = Brand<string, 'ObjectHash'>;

export type LauncherKind = 'vanilla' | 'curseforge';
export type PlatformKind = 'windows' | 'macos' | 'linux';

export interface ModpackIdentity {
  provider: 'curseforge';
  name: string;
  projectId?: number;
  fileId?: number;
  minecraftVersion?: string;
  modloader?: string;
}

/** Safe renderer-facing installation data. Filesystem paths stay in the main process. */
export interface InstallationRef {
  id: InstallationId;
  name: string;
  launcher: LauncherKind;
  modpack?: ModpackIdentity;
}

/** Internal discovery result. Never return this type through renderer IPC. */
export interface DiscoveredInstallation extends InstallationRef {
  savesPath: string;
  instancePath: string;
}

export interface WorldMetadata {
  id: WorldId;
  installationId: InstallationId;
  name: string;
  directoryName: string;
  sizeBytes: number;
  createdAt: string;
  updatedAt: string;
  lastPlayedAt?: string;
  hasIcon: boolean;
  gameMode: 'survival' | 'creative' | 'adventure' | 'spectator' | 'hardcore' | 'unknown';
  minecraftVersion: string;
  managed: boolean;
  syncEnabled: boolean;
  modpack?: ModpackIdentity;
}

/** Internal world data. Never return the path through renderer IPC. */
export interface DiscoveredWorld extends WorldMetadata {
  path: string;
}

export interface ManifestEntry {
  path: string;
  hash: ObjectHash;
  sizeBytes: number;
  modifiedAt: string;
  mode?: number;
}

export interface WorldManifest {
  schemaVersion: 1;
  worldId: WorldId;
  snapshotId: SnapshotId;
  createdAt: string;
  entries: ManifestEntry[];
  totalBytes: number;
  manifestHash: ObjectHash;
}

export interface SnapshotSummary {
  id: SnapshotId;
  worldId: WorldId;
  parentSnapshotId?: SnapshotId;
  createdAt: string;
  sourceDeviceId?: DeviceId;
  label?: string;
  pinned: boolean;
  totalBytes: number;
  objectCount: number;
  state: 'local' | 'cloud' | 'conflict' | 'trashed';
}

export type SyncState =
  | 'idle'
  | 'scanning'
  | 'waiting-for-game-exit'
  | 'uploading'
  | 'downloading'
  | 'verifying'
  | 'conflict'
  | 'quota-exceeded'
  | 'offline'
  | 'error';

export interface SyncProgress {
  operationId: string;
  worldId: WorldId;
  state: SyncState;
  completedBytes: number;
  totalBytes: number;
  message?: string;
}

export interface ConflictRecord {
  id: string;
  worldId: WorldId;
  cloudSnapshotId: SnapshotId;
  localSnapshotId: SnapshotId;
  createdAt: string;
  status: 'open' | 'resolved';
  resolution?: 'use-cloud' | 'use-device' | 'keep-both';
}

export interface QuotaUsage {
  usedBytes: number;
  reservedBytes: number;
  limitBytes: number;
  reclaimableBytes: number;
}

export interface Entitlement {
  planId: 'beta-free' | 'future-paid';
  source: 'beta' | 'overwolf-subscription';
  active: boolean;
  expiresAt?: string;
}

export interface AccountProfile {
  accountId: AccountId;
  email?: string;
  displayName?: string;
  linkedProviders: Array<'email' | 'overwolf'>;
  entitlement: Entitlement;
  quota: QuotaUsage;
}

export interface DeviceRef {
  id: DeviceId;
  name: string;
  platform: PlatformKind;
  appVersion: string;
  lastSeenAt: string;
}

export interface AppConfig {
  cloudApiBaseUrl: string;
  externalIdAuthority: string;
  externalIdClientId: string;
  externalIdApiScope: string;
  cloudSyncEnabled: boolean;
  autoStart: boolean;
  localSnapshotPath: string;
  localSnapshotCapBytes: number;
  customVanillaRoots: string[];
  customCurseForgeRoots: string[];
  cloudPollIntervalMinutes: number;
}
