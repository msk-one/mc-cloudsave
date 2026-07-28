import { app, dialog, ipcMain } from 'electron';

import {
  appConfigSchema,
  ipcSchemas,
  type DiscoveredWorld
} from '@mc-cloudsave/domain-core';
import { inspectWorldPath } from '@mc-cloudsave/world-discovery';

import type { LocalSnapshotRepository } from '@mc-cloudsave/local-snapshots';
import type { AuthService } from '../services/auth-service.js';
import type { ConfigStore } from '../services/config-store.js';
import type { GameSessionMonitor } from '../services/session-monitor.js';
import type { SyncCoordinator } from '../services/sync-coordinator.js';
import type { WorldCatalog } from '../services/world-catalog.js';
import { stripWorldPath } from '../services/world-catalog.js';
import type { WindowManager } from '../services/windows.js';

export function registerIpcHandlers(params: {
  configStore: ConfigStore;
  authService: AuthService;
  worldCatalog: WorldCatalog;
  snapshots: LocalSnapshotRepository;
  sessionMonitor: GameSessionMonitor;
  syncCoordinator: SyncCoordinator;
  windowManager: WindowManager;
}): void {
  registerHandler('installations.list', ipcSchemas.installations.list, async () => {
    return await params.worldCatalog.listInstallations();
  });
  registerHandler('installations.addCustomRoot', ipcSchemas.installations.addCustomRoot, async (payload) => {
    const result = await dialog.showOpenDialog({ properties: ['openDirectory'] });
    const selected = result.filePaths[0];
    if (result.canceled || !selected) return { added: false };
    await params.worldCatalog.addCustomRoot(payload.launcher, selected);
    return { added: true };
  });

  registerHandler('worlds.list', ipcSchemas.worlds.list, async (payload) => {
    return await params.worldCatalog.listWorlds(payload.installationId);
  });
  registerHandler('worlds.duplicate', ipcSchemas.worlds.duplicate, async (payload) => {
    const world = await params.worldCatalog.requireWorld(payload.worldId);
    await params.sessionMonitor.assertStable(world.path);
    return await params.worldCatalog.duplicate(payload.worldId, payload.targetName);
  });
  registerHandler('worlds.openLocation', ipcSchemas.worlds.openLocation, async (payload) => ({
    opened: await params.worldCatalog.openLocation(payload.worldId)
  }));
  registerHandler('worlds.setSyncEnabled', ipcSchemas.worlds.setSyncEnabled, async (payload) => ({
    enabled: await params.worldCatalog.setSyncEnabled(payload.worldId, payload.enabled)
  }));

  registerHandler('snapshots.list', ipcSchemas.snapshots.list, async (payload) => {
    return await params.snapshots.listSnapshots(payload.worldId);
  });
  registerHandler('snapshots.create', ipcSchemas.snapshots.create, async (payload) => {
    const world = await params.worldCatalog.requireWorld(payload.worldId);
    await params.sessionMonitor.assertStable(world.path);
    return await params.snapshots.createSnapshot(world, payload.label);
  });
  registerHandler('snapshots.pin', ipcSchemas.snapshots.pin, async (payload) => {
    return await params.snapshots.setPinned(payload.snapshotId, payload.pinned);
  });
  registerHandler('snapshots.delete', ipcSchemas.snapshots.delete, async (payload) => ({
    deleted: await params.snapshots.deleteSnapshot(payload.snapshotId)
  }));
  registerHandler('snapshots.usage', ipcSchemas.snapshots.usage, async () => {
    return await params.snapshots.getUsage();
  });
  registerHandler('snapshots.restoreAsCopy', ipcSchemas.snapshots.restoreAsCopy, async (payload) => {
    const summary = await params.snapshots.getSnapshot(payload.snapshotId);
    const source = await params.worldCatalog.requireWorld(summary.worldId);
    await params.sessionMonitor.assertStable(source.path);
    const installation = await params.worldCatalog.installationForWorld(source.id);
    const restored = await params.snapshots.restoreAsCopy(payload.snapshotId, installation.savesPath, payload.targetName);
    const inspected: DiscoveredWorld = await inspectWorldPath(restored.targetPath, installation);
    params.worldCatalog.rememberWorld(inspected);
    return stripWorldPath(inspected);
  });

  registerHandler('sync.status', ipcSchemas.sync.status, async () => {
    const config = await params.configStore.getConfig();
    return {
      configured: config.cloudSyncEnabled && Boolean(config.cloudApiBaseUrl) && Boolean(await params.authService.getAccessToken()),
      state: params.syncCoordinator.getStatus()
    };
  });
  registerHandler('sync.runNow', ipcSchemas.sync.runNow, async (payload) => {
    return await params.syncCoordinator.runNow(payload.worldId);
  });
  registerHandler('sync.cancel', ipcSchemas.sync.cancel, async (payload) => ({
    cancelled: params.syncCoordinator.cancel(payload.operationId)
  }));

  registerHandler('account.get', ipcSchemas.account.get, async () => {
    return await params.authService.getAccount();
  });
  registerHandler('account.beginSignIn', ipcSchemas.account.beginSignIn, async () => ({
    authenticated: await params.authService.beginSignIn()
  }));
  registerHandler('account.signOut', ipcSchemas.account.signOut, async () => {
    await params.authService.signOut();
    return { signedOut: true };
  });
  registerHandler('devices.list', ipcSchemas.devices.list, async () => []);

  registerHandler('settings.get', ipcSchemas.settings.get, async () => {
    return await params.configStore.getConfig();
  });
  registerHandler('settings.update', ipcSchemas.settings.update, async (payload) => {
    const current = await params.configStore.getConfig();
    const parsed = appConfigSchema.parse({ ...current, ...payload });
    const updated = await params.configStore.updateConfig(parsed);
    app.setLoginItemSettings({ openAtLogin: updated.autoStart });
    params.windowManager.configureTray(updated.autoStart);
    params.snapshots.updateOptions({
      rootPath: updated.localSnapshotPath,
      capBytes: updated.localSnapshotCapBytes
    });
    return updated;
  });
  registerHandler('settings.selectSnapshotLocation', ipcSchemas.settings.selectSnapshotLocation, async () => {
    const result = await dialog.showOpenDialog({ properties: ['openDirectory', 'createDirectory'] });
    const selected = result.filePaths[0];
    if (result.canceled || !selected) return null;
    const current = await params.configStore.getConfig();
    const updated = await params.configStore.updateConfig({ ...current, localSnapshotPath: selected });
    params.snapshots.updateOptions({
      rootPath: updated.localSnapshotPath,
      capBytes: updated.localSnapshotCapBytes
    });
    await params.snapshots.initialize();
    return updated;
  });
}

function registerHandler<TInput, TOutput>(
  channel: string,
  schemas: {
    request: { parse: (input: unknown) => TInput };
    response: { parse: (output: unknown) => TOutput };
  },
  handler: (input: TInput) => Promise<TOutput>
): void {
  ipcMain.handle(channel, async (_event, payload) => {
    const parsedRequest = schemas.request.parse(payload ?? {});
    return schemas.response.parse(await handler(parsedRequest));
  });
}
