import { shell } from 'electron';

import type {
  DiscoveredInstallation,
  DiscoveredWorld,
  InstallationId,
  InstallationRef,
  LauncherKind,
  WorldId,
  WorldMetadata
} from '@mc-cloudsave/domain-core';
import {
  CompositeInstallationProvider,
  duplicateWorldSafely,
  scanWorlds
} from '@mc-cloudsave/world-discovery';

import type { ConfigStore } from './config-store.js';
import type { LocalStateStore } from './local-state-store.js';

export class WorldCatalog {
  private readonly installations = new Map<InstallationId, DiscoveredInstallation>();
  private readonly worlds = new Map<WorldId, DiscoveredWorld>();

  public constructor(
    private readonly configStore: ConfigStore,
    private readonly localState: LocalStateStore
  ) {}

  public async listInstallations(): Promise<InstallationRef[]> {
    await this.refreshInstallations();
    return [...this.installations.values()].map(stripInstallationPath);
  }

  public async listWorlds(installationId: InstallationId): Promise<WorldMetadata[]> {
    const installation = await this.requireInstallation(installationId);
    const discovered = await scanWorlds(installation);
    const hydrated = await Promise.all(discovered.map(async (world) => ({
      ...world,
      syncEnabled: await this.localState.isSyncEnabled(world.id)
    })));
    for (const world of hydrated) this.worlds.set(world.id, world);
    return hydrated.map(stripWorldPath);
  }

  public async listAllWorldsInternal(): Promise<DiscoveredWorld[]> {
    await this.refreshInstallations();
    const worlds: DiscoveredWorld[] = [];
    for (const installation of this.installations.values()) {
      for (const world of await scanWorlds(installation)) {
        const hydrated = {
          ...world,
          syncEnabled: await this.localState.isSyncEnabled(world.id)
        };
        this.worlds.set(hydrated.id, hydrated);
        worlds.push(hydrated);
      }
    }
    return worlds;
  }

  public async requireWorld(worldId: WorldId): Promise<DiscoveredWorld> {
    const known = this.worlds.get(worldId);
    if (known) return known;
    await this.refreshInstallations();
    for (const installation of this.installations.values()) {
      for (const world of await scanWorlds(installation)) {
        this.worlds.set(world.id, {
          ...world,
          syncEnabled: await this.localState.isSyncEnabled(world.id)
        });
      }
    }
    const world = this.worlds.get(worldId);
    if (!world) throw new Error(`World not found: ${worldId}`);
    return world;
  }

  public async duplicate(worldId: WorldId, targetName: string): Promise<WorldMetadata> {
    const world = await this.requireWorld(worldId);
    const installation = await this.requireInstallation(world.installationId);
    const duplicated = await duplicateWorldSafely(world.path, targetName, installation);
    this.worlds.set(duplicated.id, duplicated);
    return stripWorldPath(duplicated);
  }

  public async openLocation(worldId: WorldId): Promise<boolean> {
    const world = await this.requireWorld(worldId);
    shell.showItemInFolder(world.path);
    return true;
  }

  public async setSyncEnabled(worldId: WorldId, enabled: boolean): Promise<boolean> {
    const world = await this.requireWorld(worldId);
    await this.localState.setSyncEnabled(worldId, enabled);
    this.worlds.set(worldId, { ...world, syncEnabled: enabled });
    return enabled;
  }

  public async addCustomRoot(launcher: LauncherKind, rootPath: string): Promise<void> {
    const config = await this.configStore.getConfig();
    const key = launcher === 'vanilla' ? 'customVanillaRoots' : 'customCurseForgeRoots';
    const roots = [...new Set([...config[key], rootPath])];
    await this.configStore.updateConfig({ ...config, [key]: roots });
    await this.refreshInstallations();
  }

  public async installationForWorld(worldId: WorldId): Promise<DiscoveredInstallation> {
    const world = await this.requireWorld(worldId);
    return await this.requireInstallation(world.installationId);
  }

  public rememberWorld(world: DiscoveredWorld): void {
    this.worlds.set(world.id, world);
  }

  public listKnownWorlds(): DiscoveredWorld[] {
    return [...this.worlds.values()];
  }

  private async refreshInstallations(): Promise<void> {
    const config = await this.configStore.getConfig();
    const provider = new CompositeInstallationProvider({
      customVanillaRoots: config.customVanillaRoots,
      customCurseForgeRoots: config.customCurseForgeRoots
    });
    const discovered = await provider.scanInstallations();
    this.installations.clear();
    for (const installation of discovered) this.installations.set(installation.id, installation);
  }

  private async requireInstallation(id: InstallationId): Promise<DiscoveredInstallation> {
    let installation = this.installations.get(id);
    if (!installation) {
      await this.refreshInstallations();
      installation = this.installations.get(id);
    }
    if (!installation) throw new Error(`Installation not found: ${id}`);
    return installation;
  }
}

function stripInstallationPath(value: DiscoveredInstallation): InstallationRef {
  return {
    id: value.id,
    name: value.name,
    launcher: value.launcher,
    ...(value.modpack ? { modpack: value.modpack } : {})
  };
}

export function stripWorldPath(value: DiscoveredWorld): WorldMetadata {
  const { path: _path, ...safe } = value;
  return safe;
}
