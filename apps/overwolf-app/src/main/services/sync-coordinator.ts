import { randomUUID } from 'node:crypto';

import type { BrowserWindow } from 'electron';

import { CloudSyncClient } from '@mc-cloudsave/cloud-client';
import {
  StructuredLogger,
  type SnapshotId,
  type SyncProgress,
  type SyncState,
  type WorldId
} from '@mc-cloudsave/domain-core';
import { LocalSnapshotRepository } from '@mc-cloudsave/local-snapshots';
import { ensureManagedWorldId } from '@mc-cloudsave/world-discovery';

import type { ConfigStore } from './config-store.js';
import type { AuthService } from './auth-service.js';
import type { DeviceIdentity } from './device-identity.js';
import type { GameSessionMonitor } from './session-monitor.js';
import type { LocalStateStore } from './local-state-store.js';
import type { WorldCatalog } from './world-catalog.js';

const loggerContext = StructuredLogger.createContext('SyncCoordinator');

export class SyncCoordinator {
  private state: SyncState = 'idle';
  private readonly operations = new Map<string, AbortController>();

  public constructor(
    private readonly window: BrowserWindow,
    private readonly configStore: ConfigStore,
    private readonly auth: AuthService,
    private readonly deviceIdentity: DeviceIdentity,
    private readonly localState: LocalStateStore,
    private readonly catalog: WorldCatalog,
    private readonly sessionMonitor: GameSessionMonitor,
    private readonly snapshots: LocalSnapshotRepository
  ) {}

  public getStatus(): SyncState {
    return this.state;
  }

  public async runNow(worldId: WorldId): Promise<{ accepted: boolean; operationId?: string }> {
    const world = await this.catalog.requireWorld(worldId);
    if (await this.sessionMonitor.isWorldActive(world.path)) {
      this.state = 'waiting-for-game-exit';
      return { accepted: false };
    }
    const operationId = randomUUID();
    const controller = new AbortController();
    this.operations.set(operationId, controller);
    void this.push(operationId, worldId, controller.signal).finally(() => this.operations.delete(operationId));
    return { accepted: true, operationId };
  }

  public cancel(operationId: string): boolean {
    const operation = this.operations.get(operationId);
    if (!operation) return false;
    operation.abort();
    return true;
  }

  private async push(operationId: string, requestedWorldId: WorldId, signal: AbortSignal): Promise<void> {
    try {
      let world = await this.catalog.requireWorld(requestedWorldId);
      this.progress(operationId, world.id, 'scanning', 0, world.sizeBytes, 'Checking world stability');
      await this.sessionMonitor.assertStable(world.path);
      signal.throwIfAborted();

      const managedId = await ensureManagedWorldId(world.path);
      if (managedId !== world.id) {
        await this.localState.migrateWorldId(world.id, managedId);
        world = { ...world, id: managedId, managed: true };
        this.catalog.rememberWorld(world);
      }
      const snapshot = await this.snapshots.createSnapshot(world, 'Manual sync');
      const config = await this.configStore.getConfig();
      const token = await this.auth.getAccessToken();
      if (!config.cloudSyncEnabled || !config.cloudApiBaseUrl || !token) {
        this.progress(operationId, world.id, 'idle', snapshot.totalBytes, snapshot.totalBytes, 'Local snapshot created');
        return;
      }

      const client = new CloudSyncClient({
        apiBaseUrl: config.cloudApiBaseUrl,
        getAccessToken: async () => await this.auth.getAccessToken()
      });
      const manifest = await this.snapshots.readManifest(snapshot.id);
      const baseSnapshotId = await this.localState.getCloudHead(world.id);
      const session = await client.createSession({
        worldId: world.id,
        ...(baseSnapshotId ? { baseSnapshotId } : {}),
        manifest,
        deviceId: await this.deviceIdentity.get()
      }, signal);
      if (session.disposition === 'conflict') {
        this.progress(operationId, world.id, 'conflict', 0, snapshot.totalBytes, 'Cloud and device histories diverged');
        return;
      }
      if (session.disposition === 'up-to-date') {
        if (session.cloudHeadSnapshotId) await this.localState.setCloudHead(world.id, session.cloudHeadSnapshotId);
        this.progress(operationId, world.id, 'idle', snapshot.totalBytes, snapshot.totalBytes, 'Already up to date');
        return;
      }

      let completedBytes = 0;
      this.progress(operationId, world.id, 'uploading', 0, snapshot.totalBytes, 'Uploading changed files');
      for (let index = 0; index < session.missingObjects.length; index += 100) {
        const hashes = session.missingObjects.slice(index, index + 100);
        const grants = await client.getUploadGrants(session.sessionId, { hashes }, signal);
        for (const grant of grants) {
          signal.throwIfAborted();
          const entry = manifest.entries.find((candidate) => candidate.hash === grant.hash);
          const base = completedBytes;
          await client.uploadObject(grant, this.snapshots.getObjectPath(grant.hash), {
            signal,
            onProgress: (loaded) => this.progress(
              operationId,
              world.id,
              'uploading',
              Math.min(snapshot.totalBytes, base + loaded),
              snapshot.totalBytes
            )
          });
          completedBytes += entry?.sizeBytes ?? 0;
        }
      }
      this.progress(operationId, world.id, 'verifying', completedBytes, snapshot.totalBytes, 'Finalizing snapshot');
      const finalized = await client.finalize(session.sessionId, signal);
      await this.localState.setCloudHead(world.id, finalized.snapshot.id);
      this.progress(operationId, world.id, 'idle', snapshot.totalBytes, snapshot.totalBytes, 'Cloud sync complete');
    } catch (error) {
      if (signal.aborted) {
        this.progress(operationId, requestedWorldId, 'idle', 0, 0, 'Sync cancelled');
        return;
      }
      this.state = error instanceof Error && /quota/i.test(error.message) ? 'quota-exceeded' : 'error';
      StructuredLogger.log('error', loggerContext, 'Sync failed', {
        error: error instanceof Error ? error.message : String(error)
      });
      this.window.webContents.send('sync.progress', {
        operationId,
        worldId: requestedWorldId,
        state: this.state,
        completedBytes: 0,
        totalBytes: 0,
        message: error instanceof Error ? error.message : 'Sync failed'
      } satisfies SyncProgress);
    }
  }

  private progress(
    operationId: string,
    worldId: WorldId,
    state: SyncState,
    completedBytes: number,
    totalBytes: number,
    message?: string
  ): void {
    this.state = state;
    this.window.webContents.send('sync.progress', {
      operationId,
      worldId,
      state,
      completedBytes,
      totalBytes,
      ...(message ? { message } : {})
    } satisfies SyncProgress);
  }
}
