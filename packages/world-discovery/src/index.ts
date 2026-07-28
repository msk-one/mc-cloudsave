import { randomUUID } from 'node:crypto';
import { promises as fs } from 'node:fs';
import os from 'node:os';
import path from 'node:path';

import {
  WORLD_MARKER_FILE,
  installationIdForPath,
  type DiscoveredInstallation,
  type DiscoveredWorld,
  type LauncherKind,
  type ModpackIdentity,
  type WorldId,
  unmanagedWorldIdForPath
} from '@mc-cloudsave/domain-core';
import { parse, simplify } from 'prismarine-nbt';

export interface InstallationProvider {
  scanInstallations(): Promise<DiscoveredInstallation[]>;
}

export interface DiscoveryOptions {
  platform?: NodeJS.Platform;
  homeDir?: string;
  appDataDir?: string;
  customVanillaRoots?: string[];
  customCurseForgeRoots?: string[];
}

export class CompositeInstallationProvider implements InstallationProvider {
  private readonly providers: InstallationProvider[];

  public constructor(options: DiscoveryOptions = {}) {
    this.providers = [
      new VanillaInstallationProvider(options),
      new CurseForgeInstallationProvider(options)
    ];
  }

  public async scanInstallations(): Promise<DiscoveredInstallation[]> {
    const results = await Promise.all(this.providers.map(async (provider) => await provider.scanInstallations()));
    return results.flat().sort((a, b) => a.name.localeCompare(b.name));
  }
}

export class VanillaInstallationProvider implements InstallationProvider {
  public constructor(private readonly options: DiscoveryOptions = {}) {}

  public async scanInstallations(): Promise<DiscoveredInstallation[]> {
    const roots = uniquePaths([
      resolveVanillaRoot(this.options),
      ...(this.options.customVanillaRoots ?? [])
    ]);
    const installations: DiscoveredInstallation[] = [];

    for (const root of roots) {
      const savesPath = path.join(root, 'saves');
      if (!(await isDirectory(savesPath))) {
        continue;
      }
      installations.push({
        id: installationIdForPath(root),
        name: 'Minecraft Java',
        launcher: 'vanilla',
        instancePath: root,
        savesPath
      });
    }
    return installations;
  }
}

export class CurseForgeInstallationProvider implements InstallationProvider {
  public constructor(private readonly options: DiscoveryOptions = {}) {}

  public async scanInstallations(): Promise<DiscoveredInstallation[]> {
    const roots = uniquePaths([
      resolveCurseForgeRoot(this.options),
      ...(this.options.customCurseForgeRoots ?? [])
    ]);
    const installations: DiscoveredInstallation[] = [];

    for (const root of roots) {
      const instancesPath = path.basename(root).toLowerCase() === 'instances'
        ? root
        : path.join(root, 'Instances');
      if (!(await isDirectory(instancesPath))) {
        continue;
      }

      const entries = await fs.readdir(instancesPath, { withFileTypes: true });
      for (const entry of entries) {
        if (!entry.isDirectory()) {
          continue;
        }
        const instancePath = path.join(instancesPath, entry.name);
        const savesPath = path.join(instancePath, 'saves');
        if (!(await isDirectory(savesPath))) {
          continue;
        }
        const modpack = await readCurseForgeIdentity(instancePath, entry.name);
        installations.push({
          id: installationIdForPath(instancePath),
          name: modpack.name,
          launcher: 'curseforge',
          instancePath,
          savesPath,
          modpack
        });
      }
    }

    return installations;
  }
}

export async function scanWorlds(installation: DiscoveredInstallation): Promise<DiscoveredWorld[]> {
  if (!(await isDirectory(installation.savesPath))) {
    return [];
  }

  const entries = await fs.readdir(installation.savesPath, { withFileTypes: true });
  const worlds: DiscoveredWorld[] = [];
  for (const entry of entries) {
    if (!entry.isDirectory()) {
      continue;
    }
    const worldPath = path.join(installation.savesPath, entry.name);
    try {
      worlds.push(await inspectWorldPath(worldPath, installation));
    } catch {
      // Minecraft launchers can leave incomplete directories behind.
    }
  }
  return worlds.sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
}

export async function inspectWorldPath(
  worldPath: string,
  installation: DiscoveredInstallation
): Promise<DiscoveredWorld> {
  const levelDatPath = path.join(worldPath, 'level.dat');
  const levelStat = await fs.stat(levelDatPath);
  if (!levelStat.isFile()) {
    throw new Error('Invalid Minecraft world: level.dat is missing');
  }

  const markerId = await readWorldMarker(worldPath);
  const nbt = await readLevelData(levelDatPath);
  const sizeBytes = await calculateDirectorySize(worldPath);
  const directoryName = path.basename(worldPath);
  const lastPlayed = numberValue(nbt.LastPlayed);
  const hardcore = Boolean(nbt.hardcore);
  const gameType = numberValue(nbt.GameType);

  return {
    id: markerId ?? unmanagedWorldIdForPath(path.resolve(worldPath)),
    installationId: installation.id,
    name: stringValue(nbt.LevelName) ?? directoryName,
    directoryName,
    path: worldPath,
    sizeBytes,
    createdAt: levelStat.birthtime.toISOString(),
    updatedAt: levelStat.mtime.toISOString(),
    ...(lastPlayed ? { lastPlayedAt: new Date(lastPlayed).toISOString() } : {}),
    hasIcon: await fileExists(path.join(worldPath, 'icon.png')),
    gameMode: hardcore ? 'hardcore' : gameModeFromNumber(gameType),
    minecraftVersion: readMinecraftVersion(nbt),
    managed: markerId !== null,
    syncEnabled: false,
    ...(installation.modpack ? { modpack: installation.modpack } : {})
  };
}

export async function ensureManagedWorldId(worldPath: string): Promise<WorldId> {
  const existing = await readWorldMarker(worldPath);
  if (existing) {
    return existing;
  }
  const worldId = randomUUID() as WorldId;
  await atomicWriteJson(path.join(worldPath, WORLD_MARKER_FILE), {
    schemaVersion: 1,
    worldId
  });
  return worldId;
}

export async function duplicateWorldSafely(
  sourcePath: string,
  targetName: string,
  installation: DiscoveredInstallation
): Promise<DiscoveredWorld> {
  const safeName = sanitizeWorldDirectoryName(targetName);
  const targetPath = await nextAvailableDirectory(installation.savesPath, safeName);
  await fs.cp(sourcePath, targetPath, { recursive: true, errorOnExist: true });
  await fs.rm(path.join(targetPath, WORLD_MARKER_FILE), { force: true });
  await ensureManagedWorldId(targetPath);
  return await inspectWorldPath(targetPath, installation);
}

export function resolveVanillaRoot(options: DiscoveryOptions = {}): string {
  const platform = options.platform ?? process.platform;
  const home = options.homeDir ?? os.homedir();
  if (platform === 'win32') {
    return path.join(options.appDataDir ?? process.env.APPDATA ?? path.join(home, 'AppData', 'Roaming'), '.minecraft');
  }
  if (platform === 'darwin') {
    return path.join(home, 'Library', 'Application Support', 'minecraft');
  }
  return path.join(home, '.minecraft');
}

export function resolveCurseForgeRoot(options: DiscoveryOptions = {}): string {
  const platform = options.platform ?? process.platform;
  const home = options.homeDir ?? os.homedir();
  return platform === 'win32'
    ? path.join(home, 'curseforge', 'minecraft')
    : path.join(home, 'Documents', 'curseforge', 'minecraft');
}

async function readLevelData(filePath: string): Promise<Record<string, unknown>> {
  try {
    const buffer = await fs.readFile(filePath);
    const parsed = await parse(buffer);
    const simple = simplify(parsed.parsed);
    const root = asRecord(simple);
    return asRecord(root.Data ?? root.data ?? root);
  } catch {
    return {};
  }
}

async function readCurseForgeIdentity(instancePath: string, fallbackName: string): Promise<ModpackIdentity> {
  const candidates = ['minecraftinstance.json', 'manifest.json'];
  for (const candidate of candidates) {
    try {
      const parsed = asRecord(JSON.parse(await fs.readFile(path.join(instancePath, candidate), 'utf8')));
      const base = asRecord(parsed.baseModLoader);
      const projectId = numberValue(parsed.projectID ?? parsed.projectId);
      const fileId = numberValue(parsed.fileID ?? parsed.fileId);
      const minecraftVersion = stringValue(parsed.gameVersion);
      const modloader = stringValue(base.name ?? parsed.modLoader);
      return {
        provider: 'curseforge',
        name: stringValue(parsed.name) ?? fallbackName,
        ...(projectId ? { projectId } : {}),
        ...(fileId ? { fileId } : {}),
        ...(minecraftVersion ? { minecraftVersion } : {}),
        ...(modloader ? { modloader } : {})
      };
    } catch {
      // Try the next known metadata filename.
    }
  }
  return { provider: 'curseforge', name: fallbackName };
}

async function readWorldMarker(worldPath: string): Promise<WorldId | null> {
  try {
    const parsed = asRecord(JSON.parse(await fs.readFile(path.join(worldPath, WORLD_MARKER_FILE), 'utf8')));
    const value = stringValue(parsed.worldId);
    return value && /^[0-9a-f-]{36}$/i.test(value) ? value as WorldId : null;
  } catch {
    return null;
  }
}

async function atomicWriteJson(filePath: string, value: unknown): Promise<void> {
  const temporary = `${filePath}.${randomUUID()}.tmp`;
  await fs.writeFile(temporary, JSON.stringify(value, null, 2), { encoding: 'utf8', mode: 0o600 });
  await fs.rename(temporary, filePath);
}

async function calculateDirectorySize(root: string): Promise<number> {
  let total = 0;
  const queue = [root];
  while (queue.length > 0) {
    const current = queue.pop();
    if (!current) continue;
    for (const entry of await fs.readdir(current, { withFileTypes: true })) {
      const fullPath = path.join(current, entry.name);
      if (entry.isDirectory()) queue.push(fullPath);
      else if (entry.isFile()) total += (await fs.stat(fullPath)).size;
    }
  }
  return total;
}

function gameModeFromNumber(value: number | undefined): DiscoveredWorld['gameMode'] {
  if (value === 0) return 'survival';
  if (value === 1) return 'creative';
  if (value === 2) return 'adventure';
  if (value === 3) return 'spectator';
  return 'unknown';
}

function readMinecraftVersion(nbt: Record<string, unknown>): string {
  const version = asRecord(nbt.Version);
  return stringValue(version.Name) ?? stringValue(nbt.version) ?? 'unknown';
}

function sanitizeWorldDirectoryName(value: string): string {
  const result = value.replace(/[<>:"/\\|?*\u0000-\u001f]/g, '_').trim().replace(/[. ]+$/g, '');
  if (!result) throw new Error('World name is empty after sanitization');
  return result;
}

async function nextAvailableDirectory(parent: string, base: string): Promise<string> {
  let index = 0;
  while (true) {
    const candidate = path.join(parent, index === 0 ? base : `${base} (${index})`);
    if (!(await fileExists(candidate))) return candidate;
    index += 1;
  }
}

function uniquePaths(values: string[]): string[] {
  return [...new Set(values.filter(Boolean).map((value) => path.resolve(value)))];
}

async function isDirectory(value: string): Promise<boolean> {
  try {
    return (await fs.stat(value)).isDirectory();
  } catch {
    return false;
  }
}

async function fileExists(value: string): Promise<boolean> {
  try {
    await fs.access(value);
    return true;
  } catch {
    return false;
  }
}

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' && !Array.isArray(value)
    ? value as Record<string, unknown>
    : {};
}

function stringValue(value: unknown): string | undefined {
  return typeof value === 'string' && value.length > 0 ? value : undefined;
}

function numberValue(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined;
}
