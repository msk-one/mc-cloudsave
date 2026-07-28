import path from 'node:path';

import { app as electronApp } from 'electron';

import { StructuredLogger } from '@mc-cloudsave/domain-core';
import { LocalSnapshotRepository } from '@mc-cloudsave/local-snapshots';

import { registerIpcHandlers } from './ipc/register-ipc.js';
import { ConfigStore } from './services/config-store.js';
import { AuthService } from './services/auth-service.js';
import { AutomationScheduler } from './services/automation-scheduler.js';
import { CredentialStore } from './services/credential-store.js';
import { DeviceIdentity } from './services/device-identity.js';
import { OverwolfIntegration, type GepSessionEvent } from './services/overwolf-integration.js';
import { GuardedGameSessionMonitor } from './services/session-monitor.js';
import { LocalStateStore } from './services/local-state-store.js';
import { SyncCoordinator } from './services/sync-coordinator.js';
import { WindowManager } from './services/windows.js';
import { WorldCatalog } from './services/world-catalog.js';

const loggerContext = StructuredLogger.createContext('Main');

const boot = async (): Promise<void> => {
  const configStore = new ConfigStore();
  await configStore.initialize();
  const config = await configStore.getConfig();
  const paths = configStore.getPaths();

  const snapshots = new LocalSnapshotRepository({
    rootPath: config.localSnapshotPath,
    capBytes: config.localSnapshotCapBytes
  });
  await snapshots.initialize();

  const windowManager = new WindowManager();
  const desktopWindow = windowManager.createDesktopWindow(process.env.NODE_ENV !== 'production');
  const overwolfIntegration = new OverwolfIntegration();
  overwolfIntegration.initialize(desktopWindow);

  const credentialStore = new CredentialStore(paths.credentialPath);
  const authService = new AuthService(configStore, credentialStore);
  const localState = new LocalStateStore(`${paths.localStatePath}/state.json`);
  await localState.initialize();
  const worldCatalog = new WorldCatalog(configStore, localState);
  const sessionMonitor = new GuardedGameSessionMonitor(overwolfIntegration);
  const syncCoordinator = new SyncCoordinator(
    desktopWindow,
    configStore,
    authService,
    new DeviceIdentity(paths.localStatePath),
    localState,
    worldCatalog,
    sessionMonitor,
    snapshots
  );
  new AutomationScheduler(worldCatalog, sessionMonitor, syncCoordinator).start();
  overwolfIntegration.on('session', (event: GepSessionEvent) => {
    if (event.type !== 'ended') return;
    void worldCatalog.listAllWorldsInternal().then(async (worlds) => {
      for (const world of worlds) {
        if (!world.syncEnabled) continue;
        if (event.gameDirectory && !isWithin(event.gameDirectory, world.path)) continue;
        await syncCoordinator.runNow(world.id);
      }
    }).catch((error: unknown) => {
      StructuredLogger.log('error', loggerContext, 'Post-exit reconciliation failed', {
        error: error instanceof Error ? error.message : String(error)
      });
    });
  });

  registerIpcHandlers({
    configStore,
    authService,
    worldCatalog,
    snapshots,
    sessionMonitor,
    syncCoordinator,
    windowManager
  });

  electronApp.setLoginItemSettings({ openAtLogin: config.autoStart });
  windowManager.configureTray(config.autoStart);
  StructuredLogger.log('info', loggerContext, 'Application boot completed', {
    credentialPersistence: credentialStore.getStatus().persistent,
    cloudConfigured: config.cloudSyncEnabled && Boolean(config.cloudApiBaseUrl)
  });
};

electronApp.whenReady().then(() => void boot());

electronApp.on('window-all-closed', () => {
  electronApp.quit();
});

function isWithin(parent: string, child: string): boolean {
  const relative = path.relative(path.resolve(parent), path.resolve(child));
  return relative === '' || (!relative.startsWith('..') && !path.isAbsolute(relative));
}
