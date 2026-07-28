import { contextBridge, ipcRenderer } from 'electron';

import {
  ipcSchemas,
  syncProgressSchema,
  type AppConfig,
  type LauncherKind
} from '@mc-cloudsave/domain-core/ipc';

const invoke = async <TRequest, TResponse>(
  channel: string,
  schemas: {
    request: { parse: (input: unknown) => TRequest };
    response: { parse: (input: unknown) => TResponse };
  },
  payload: unknown
): Promise<TResponse> => {
  const request = schemas.request.parse(payload);
  return schemas.response.parse(await ipcRenderer.invoke(channel, request));
};

const api = {
  installations: {
    list: async () => await invoke('installations.list', ipcSchemas.installations.list, {}),
    addCustomRoot: async (launcher: LauncherKind) => await invoke(
      'installations.addCustomRoot',
      ipcSchemas.installations.addCustomRoot,
      { launcher }
    )
  },
  worlds: {
    list: async (installationId: string) => await invoke(
      'worlds.list',
      ipcSchemas.worlds.list,
      { installationId }
    ),
    duplicate: async (worldId: string, targetName: string) => await invoke(
      'worlds.duplicate',
      ipcSchemas.worlds.duplicate,
      { worldId, targetName }
    ),
    openLocation: async (worldId: string) => await invoke(
      'worlds.openLocation',
      ipcSchemas.worlds.openLocation,
      { worldId }
    ),
    setSyncEnabled: async (worldId: string, enabled: boolean) => await invoke(
      'worlds.setSyncEnabled',
      ipcSchemas.worlds.setSyncEnabled,
      { worldId, enabled }
    )
  },
  snapshots: {
    list: async (worldId: string) => await invoke('snapshots.list', ipcSchemas.snapshots.list, { worldId }),
    create: async (worldId: string, label?: string) => await invoke(
      'snapshots.create',
      ipcSchemas.snapshots.create,
      { worldId, ...(label ? { label } : {}) }
    ),
    pin: async (snapshotId: string, pinned: boolean) => await invoke(
      'snapshots.pin',
      ipcSchemas.snapshots.pin,
      { snapshotId, pinned }
    ),
    restoreAsCopy: async (snapshotId: string, targetName: string) => await invoke(
      'snapshots.restoreAsCopy',
      ipcSchemas.snapshots.restoreAsCopy,
      { snapshotId, targetName }
    ),
    delete: async (snapshotId: string) => await invoke(
      'snapshots.delete',
      ipcSchemas.snapshots.delete,
      { snapshotId }
    ),
    usage: async () => await invoke('snapshots.usage', ipcSchemas.snapshots.usage, {})
  },
  sync: {
    status: async (worldId?: string) => await invoke(
      'sync.status',
      ipcSchemas.sync.status,
      worldId ? { worldId } : {}
    ),
    runNow: async (worldId: string) => await invoke('sync.runNow', ipcSchemas.sync.runNow, { worldId }),
    cancel: async (operationId: string) => await invoke('sync.cancel', ipcSchemas.sync.cancel, { operationId }),
    onProgress: (callback: (progress: unknown) => void): (() => void) => {
      const listener = (_event: unknown, value: unknown) => callback(syncProgressSchema.parse(value));
      ipcRenderer.on('sync.progress', listener);
      return () => {
        ipcRenderer.off('sync.progress', listener);
      };
    }
  },
  account: {
    get: async () => await invoke('account.get', ipcSchemas.account.get, {}),
    beginSignIn: async () => await invoke('account.beginSignIn', ipcSchemas.account.beginSignIn, {}),
    signOut: async () => await invoke('account.signOut', ipcSchemas.account.signOut, {})
  },
  devices: {
    list: async () => await invoke('devices.list', ipcSchemas.devices.list, {})
  },
  settings: {
    get: async () => await invoke('settings.get', ipcSchemas.settings.get, {}),
    update: async (config: Pick<AppConfig, 'cloudApiBaseUrl' | 'externalIdAuthority' | 'externalIdClientId' | 'externalIdApiScope' | 'cloudSyncEnabled' | 'autoStart' | 'localSnapshotCapBytes' | 'cloudPollIntervalMinutes'>) => await invoke(
      'settings.update',
      ipcSchemas.settings.update,
      config
    ),
    selectSnapshotLocation: async () => await invoke(
      'settings.selectSnapshotLocation',
      ipcSchemas.settings.selectSnapshotLocation,
      {}
    )
  },
  system: {
    onLog: (callback: (message: string) => void): (() => void) => {
      const listener = (_event: unknown, message: unknown) => {
        if (typeof message === 'string') callback(message);
      };
      ipcRenderer.on('system.log', listener);
      return () => ipcRenderer.off('system.log', listener);
    }
  }
};

contextBridge.exposeInMainWorld('mcCloudSave', api);
