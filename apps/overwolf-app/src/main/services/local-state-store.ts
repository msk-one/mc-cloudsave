import { randomUUID } from 'node:crypto';
import { promises as fs } from 'node:fs';
import path from 'node:path';

import type { SnapshotId, WorldId } from '@mc-cloudsave/domain-core';

interface LocalState {
  version: 1;
  worlds: Record<string, {
    syncEnabled: boolean;
    cloudHeadSnapshotId?: SnapshotId;
  }>;
}

const EMPTY_STATE: LocalState = { version: 1, worlds: {} };

export class LocalStateStore {
  private writeQueue = Promise.resolve();

  public constructor(private readonly filePath: string) {}

  public async initialize(): Promise<void> {
    await fs.mkdir(path.dirname(this.filePath), { recursive: true });
    try {
      await fs.access(this.filePath);
    } catch {
      await this.write(EMPTY_STATE);
    }
  }

  public async isSyncEnabled(worldId: WorldId): Promise<boolean> {
    return (await this.read()).worlds[worldId]?.syncEnabled ?? false;
  }

  public async setSyncEnabled(worldId: WorldId, enabled: boolean): Promise<void> {
    await this.update((state) => {
      const previous = state.worlds[worldId];
      state.worlds[worldId] = {
        syncEnabled: enabled,
        ...(previous?.cloudHeadSnapshotId ? { cloudHeadSnapshotId: previous.cloudHeadSnapshotId } : {})
      };
    });
  }

  public async getCloudHead(worldId: WorldId): Promise<SnapshotId | undefined> {
    return (await this.read()).worlds[worldId]?.cloudHeadSnapshotId;
  }

  public async setCloudHead(worldId: WorldId, snapshotId: SnapshotId): Promise<void> {
    await this.update((state) => {
      const previous = state.worlds[worldId];
      state.worlds[worldId] = {
        syncEnabled: previous?.syncEnabled ?? false,
        cloudHeadSnapshotId: snapshotId
      };
    });
  }

  public async migrateWorldId(previousId: WorldId, managedId: WorldId): Promise<void> {
    if (previousId === managedId) return;
    await this.update((state) => {
      const previous = state.worlds[previousId];
      if (previous) {
        state.worlds[managedId] = previous;
        delete state.worlds[previousId];
      }
    });
  }

  private async update(mutator: (state: LocalState) => void): Promise<void> {
    const operation = this.writeQueue.then(async () => {
      const state = await this.read();
      mutator(state);
      await this.write(state);
    });
    this.writeQueue = operation.catch(() => undefined);
    await operation;
  }

  private async read(): Promise<LocalState> {
    await this.initialize();
    const value = JSON.parse(await fs.readFile(this.filePath, 'utf8')) as Partial<LocalState>;
    return {
      version: 1,
      worlds: value.worlds && typeof value.worlds === 'object' ? value.worlds : {}
    };
  }

  private async write(value: LocalState): Promise<void> {
    const temporary = `${this.filePath}.${randomUUID()}.tmp`;
    await fs.writeFile(temporary, JSON.stringify(value, null, 2), { encoding: 'utf8', mode: 0o600 });
    await fs.rename(temporary, this.filePath);
  }
}
