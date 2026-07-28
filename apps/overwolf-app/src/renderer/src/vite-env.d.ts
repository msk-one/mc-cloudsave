/// <reference types="vite/client" />

import type {
  AccountProfile,
  AppConfig,
  DeviceRef,
  InstallationRef,
  LauncherKind,
  SnapshotSummary,
  SyncProgress,
  SyncState,
  WorldMetadata
} from '@mc-cloudsave/domain-core';

declare global {
  interface Window {
    mcCloudSave: {
      installations: {
        list: () => Promise<InstallationRef[]>;
        addCustomRoot: (launcher: LauncherKind) => Promise<{ added: boolean }>;
      };
      worlds: {
        list: (installationId: string) => Promise<WorldMetadata[]>;
        duplicate: (worldId: string, targetName: string) => Promise<WorldMetadata>;
        openLocation: (worldId: string) => Promise<{ opened: boolean }>;
        setSyncEnabled: (worldId: string, enabled: boolean) => Promise<{ enabled: boolean }>;
      };
      snapshots: {
        list: (worldId: string) => Promise<SnapshotSummary[]>;
        create: (worldId: string, label?: string) => Promise<SnapshotSummary>;
        pin: (snapshotId: string, pinned: boolean) => Promise<SnapshotSummary>;
        restoreAsCopy: (snapshotId: string, targetName: string) => Promise<WorldMetadata>;
        delete: (snapshotId: string) => Promise<{ deleted: boolean }>;
        usage: () => Promise<{ usedBytes: number; limitBytes: number }>;
      };
      sync: {
        status: (worldId?: string) => Promise<{ configured: boolean; state: SyncState }>;
        runNow: (worldId: string) => Promise<{ accepted: boolean; operationId?: string }>;
        cancel: (operationId: string) => Promise<{ cancelled: boolean }>;
        onProgress: (callback: (progress: SyncProgress) => void) => () => void;
      };
      account: {
        get: () => Promise<AccountProfile | null>;
        beginSignIn: () => Promise<{ authenticated: boolean }>;
        signOut: () => Promise<{ signedOut: boolean }>;
      };
      devices: {
        list: () => Promise<DeviceRef[]>;
      };
      settings: {
        get: () => Promise<AppConfig>;
        update: (config: Pick<AppConfig, 'cloudApiBaseUrl' | 'externalIdAuthority' | 'externalIdClientId' | 'externalIdApiScope' | 'cloudSyncEnabled' | 'autoStart' | 'localSnapshotCapBytes' | 'cloudPollIntervalMinutes'>) => Promise<AppConfig>;
        selectSnapshotLocation: () => Promise<AppConfig | null>;
      };
      system: {
        onLog: (callback: (message: string) => void) => () => void;
      };
    };
  }
}

export {};
