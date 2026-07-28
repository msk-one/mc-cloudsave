import { z } from 'zod';
import type {
  AccountId,
  DeviceId,
  InstallationId,
  ObjectHash,
  SnapshotId,
  SyncSessionId,
  WorldId
} from './types.js';

const brandedId = z.string().uuid();
export const accountIdSchema = brandedId.transform((value) => value as AccountId);
export const deviceIdSchema = brandedId.transform((value) => value as DeviceId);
export const installationIdSchema = brandedId.transform((value) => value as InstallationId);
export const worldIdSchema = brandedId.transform((value) => value as WorldId);
export const snapshotIdSchema = brandedId.transform((value) => value as SnapshotId);
export const syncSessionIdSchema = brandedId.transform((value) => value as SyncSessionId);
export const objectHashSchema = z.string().regex(/^[a-f0-9]{64}$/).transform((value) => value as ObjectHash);

export const launcherKindSchema = z.enum(['vanilla', 'curseforge']);
export const modpackIdentitySchema = z.object({
  provider: z.literal('curseforge'),
  name: z.string().min(1),
  projectId: z.number().int().positive().optional(),
  fileId: z.number().int().positive().optional(),
  minecraftVersion: z.string().min(1).optional(),
  modloader: z.string().min(1).optional()
});

export const installationRefSchema = z.object({
  id: installationIdSchema,
  name: z.string().min(1),
  launcher: launcherKindSchema,
  modpack: modpackIdentitySchema.optional()
});

export const worldMetadataSchema = z.object({
  id: worldIdSchema,
  installationId: installationIdSchema,
  name: z.string().min(1),
  directoryName: z.string().min(1),
  sizeBytes: z.number().nonnegative(),
  createdAt: z.string().datetime(),
  updatedAt: z.string().datetime(),
  lastPlayedAt: z.string().datetime().optional(),
  hasIcon: z.boolean(),
  gameMode: z.enum(['survival', 'creative', 'adventure', 'spectator', 'hardcore', 'unknown']),
  minecraftVersion: z.string().min(1),
  managed: z.boolean(),
  syncEnabled: z.boolean(),
  modpack: modpackIdentitySchema.optional()
});

export const manifestEntrySchema = z.object({
  path: z.string().min(1).refine(
    (value) => !value.startsWith('/') && !value.startsWith('../') && !value.includes('/../') && !value.includes('\\'),
    'Manifest paths must be normalized relative paths'
  ),
  hash: objectHashSchema,
  sizeBytes: z.number().int().nonnegative(),
  modifiedAt: z.string().datetime(),
  mode: z.number().int().nonnegative().optional()
});

export const worldManifestSchema = z.object({
  schemaVersion: z.literal(1),
  worldId: worldIdSchema,
  snapshotId: snapshotIdSchema,
  createdAt: z.string().datetime(),
  entries: z.array(manifestEntrySchema),
  totalBytes: z.number().int().nonnegative(),
  manifestHash: objectHashSchema
});

export const snapshotSummarySchema = z.object({
  id: snapshotIdSchema,
  worldId: worldIdSchema,
  parentSnapshotId: snapshotIdSchema.optional(),
  createdAt: z.string().datetime(),
  sourceDeviceId: deviceIdSchema.optional(),
  label: z.string().max(120).optional(),
  pinned: z.boolean(),
  totalBytes: z.number().int().nonnegative(),
  objectCount: z.number().int().nonnegative(),
  state: z.enum(['local', 'cloud', 'conflict', 'trashed'])
});

export const syncStateSchema = z.enum([
  'idle',
  'scanning',
  'waiting-for-game-exit',
  'uploading',
  'downloading',
  'verifying',
  'conflict',
  'quota-exceeded',
  'offline',
  'error'
]);

export const syncProgressSchema = z.object({
  operationId: z.string().min(1),
  worldId: worldIdSchema,
  state: syncStateSchema,
  completedBytes: z.number().nonnegative(),
  totalBytes: z.number().nonnegative(),
  message: z.string().optional()
});

export const conflictRecordSchema = z.object({
  id: z.string().uuid(),
  worldId: worldIdSchema,
  cloudSnapshotId: snapshotIdSchema,
  localSnapshotId: snapshotIdSchema,
  createdAt: z.string().datetime(),
  status: z.enum(['open', 'resolved']),
  resolution: z.enum(['use-cloud', 'use-device', 'keep-both']).optional()
});

export const quotaUsageSchema = z.object({
  usedBytes: z.number().int().nonnegative(),
  reservedBytes: z.number().int().nonnegative(),
  limitBytes: z.number().int().positive(),
  reclaimableBytes: z.number().int().nonnegative()
});

export const entitlementSchema = z.object({
  planId: z.enum(['beta-free', 'future-paid']),
  source: z.enum(['beta', 'overwolf-subscription']),
  active: z.boolean(),
  expiresAt: z.string().datetime().optional()
});

export const accountProfileSchema = z.object({
  accountId: accountIdSchema,
  email: z.string().email().optional(),
  displayName: z.string().optional(),
  linkedProviders: z.array(z.enum(['email', 'overwolf'])),
  entitlement: entitlementSchema,
  quota: quotaUsageSchema
});

export const deviceRefSchema = z.object({
  id: deviceIdSchema,
  name: z.string().min(1),
  platform: z.enum(['windows', 'macos', 'linux']),
  appVersion: z.string().min(1),
  lastSeenAt: z.string().datetime()
});

export const appConfigSchema = z.object({
  cloudApiBaseUrl: z.string().url().or(z.literal('')),
  externalIdAuthority: z.string().url().or(z.literal('')),
  externalIdClientId: z.string().uuid().or(z.literal('')),
  externalIdApiScope: z.string(),
  cloudSyncEnabled: z.boolean(),
  autoStart: z.boolean(),
  localSnapshotPath: z.string(),
  localSnapshotCapBytes: z.number().int().positive(),
  customVanillaRoots: z.array(z.string()),
  customCurseForgeRoots: z.array(z.string()),
  cloudPollIntervalMinutes: z.number().int().min(1).max(1440)
});

export const ipcSchemas = {
  installations: {
    list: { request: z.object({}), response: z.array(installationRefSchema) },
    addCustomRoot: {
      request: z.object({ launcher: launcherKindSchema }),
      response: z.object({ added: z.boolean() })
    }
  },
  worlds: {
    list: {
      request: z.object({ installationId: installationIdSchema }),
      response: z.array(worldMetadataSchema)
    },
    duplicate: {
      request: z.object({ worldId: worldIdSchema, targetName: z.string().min(1).max(128) }),
      response: worldMetadataSchema
    },
    openLocation: {
      request: z.object({ worldId: worldIdSchema }),
      response: z.object({ opened: z.boolean() })
    },
    setSyncEnabled: {
      request: z.object({ worldId: worldIdSchema, enabled: z.boolean() }),
      response: z.object({ enabled: z.boolean() })
    }
  },
  snapshots: {
    list: {
      request: z.object({ worldId: worldIdSchema }),
      response: z.array(snapshotSummarySchema)
    },
    create: {
      request: z.object({ worldId: worldIdSchema, label: z.string().max(120).optional() }),
      response: snapshotSummarySchema
    },
    pin: {
      request: z.object({ snapshotId: snapshotIdSchema, pinned: z.boolean() }),
      response: snapshotSummarySchema
    },
    restoreAsCopy: {
      request: z.object({ snapshotId: snapshotIdSchema, targetName: z.string().min(1).max(128) }),
      response: worldMetadataSchema
    },
    delete: {
      request: z.object({ snapshotId: snapshotIdSchema }),
      response: z.object({ deleted: z.boolean() })
    },
    usage: {
      request: z.object({}),
      response: z.object({ usedBytes: z.number().nonnegative(), limitBytes: z.number().positive() })
    }
  },
  sync: {
    status: {
      request: z.object({ worldId: worldIdSchema.optional() }),
      response: z.object({ configured: z.boolean(), state: syncStateSchema })
    },
    runNow: {
      request: z.object({ worldId: worldIdSchema }),
      response: z.object({ accepted: z.boolean(), operationId: z.string().optional() })
    },
    cancel: {
      request: z.object({ operationId: z.string().min(1) }),
      response: z.object({ cancelled: z.boolean() })
    }
  },
  account: {
    get: { request: z.object({}), response: accountProfileSchema.nullable() },
    beginSignIn: {
      request: z.object({}),
      response: z.object({ authenticated: z.boolean() })
    },
    signOut: { request: z.object({}), response: z.object({ signedOut: z.boolean() }) }
  },
  devices: {
    list: { request: z.object({}), response: z.array(deviceRefSchema) }
  },
  settings: {
    get: { request: z.object({}), response: appConfigSchema },
    update: {
      request: appConfigSchema.pick({
        cloudApiBaseUrl: true,
        externalIdAuthority: true,
        externalIdClientId: true,
        externalIdApiScope: true,
        cloudSyncEnabled: true,
        autoStart: true,
        localSnapshotCapBytes: true,
        cloudPollIntervalMinutes: true
      }),
      response: appConfigSchema
    },
    selectSnapshotLocation: {
      request: z.object({}),
      response: appConfigSchema.nullable()
    }
  }
} as const;
