import { promises as fs } from 'node:fs';
import path from 'node:path';

import { app as electronApp } from 'electron';

import { appConfigSchema, type AppConfig } from '@mc-cloudsave/domain-core';

const DEFAULT_CONFIG: AppConfig = {
  cloudApiBaseUrl: '',
  externalIdAuthority: '',
  externalIdClientId: '',
  externalIdApiScope: '',
  cloudSyncEnabled: false,
  autoStart: false,
  localSnapshotPath: '',
  localSnapshotCapBytes: 5 * 1024 * 1024 * 1024,
  customVanillaRoots: [],
  customCurseForgeRoots: [],
  cloudPollIntervalMinutes: 15
};

export interface AppPaths {
  userDataPath: string;
  configPath: string;
  credentialPath: string;
  localStatePath: string;
  defaultSnapshotPath: string;
}

export class ConfigStore {
  private readonly paths: AppPaths;

  public constructor() {
    const userDataPath = electronApp.getPath('userData');
    const configPath = path.join(userDataPath, 'config', 'app-config.json');
    const credentialPath = path.join(userDataPath, 'secrets', 'cloud-credentials.bin');
    const localStatePath = path.join(userDataPath, 'state');
    const defaultSnapshotPath = path.join(userDataPath, 'snapshots');

    this.paths = {
      userDataPath,
      configPath,
      credentialPath,
      localStatePath,
      defaultSnapshotPath
    };
  }

  public getPaths(): AppPaths {
    return this.paths;
  }

  public async initialize(): Promise<void> {
    await fs.mkdir(path.dirname(this.paths.configPath), { recursive: true });
    await fs.mkdir(path.dirname(this.paths.credentialPath), { recursive: true });
    await fs.mkdir(this.paths.localStatePath, { recursive: true });

    if (!(await this.exists(this.paths.configPath))) {
      await this.writeConfig({
        ...DEFAULT_CONFIG,
        localSnapshotPath: this.paths.defaultSnapshotPath
      });
    }
  }

  public async getConfig(): Promise<AppConfig> {
    const raw = await fs.readFile(this.paths.configPath, 'utf8');
    const value: unknown = JSON.parse(raw);
    const parsed = appConfigSchema.safeParse(value);
    if (parsed.success) return parsed.data;
    const migrated = appConfigSchema.parse({
      ...DEFAULT_CONFIG,
      localSnapshotPath: this.paths.defaultSnapshotPath,
      ...(value && typeof value === 'object' ? value : {})
    });
    await this.writeConfig(migrated);
    return migrated;
  }

  public async updateConfig(nextConfig: AppConfig): Promise<AppConfig> {
    const parsed = appConfigSchema.parse(nextConfig);
    await this.writeConfig(parsed);
    return parsed;
  }

  private async writeConfig(config: AppConfig): Promise<void> {
    const temporary = `${this.paths.configPath}.tmp`;
    await fs.writeFile(temporary, JSON.stringify(config, null, 2), { encoding: 'utf8', mode: 0o600 });
    await fs.rename(temporary, this.paths.configPath);
  }

  private async exists(filePath: string): Promise<boolean> {
    try {
      await fs.access(filePath);
      return true;
    } catch {
      return false;
    }
  }
}
