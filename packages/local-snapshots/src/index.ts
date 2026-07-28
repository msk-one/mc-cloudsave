import { constants as fsConstants, promises as fs } from 'node:fs';
import path from 'node:path';
import { randomUUID } from 'node:crypto';

import {
  hashManifestEntries,
  resolveWithin,
  scanWorldFiles,
  snapshotSummarySchema,
  worldManifestSchema,
  type DiscoveredWorld,
  type ObjectHash,
  type SnapshotId,
  type SnapshotSummary,
  type WorldId,
  type WorldManifest
} from '@mc-cloudsave/domain-core';

interface SnapshotIndex {
  version: 1;
  snapshots: SnapshotSummary[];
}

export interface SnapshotRepositoryOptions {
  rootPath: string;
  capBytes: number;
}

export interface SnapshotRestoreResult {
  targetPath: string;
  worldId: WorldId;
}

export class LocalSnapshotRepository {
  private objectsPath: string;
  private manifestsPath: string;
  private indexPath: string;

  public constructor(private options: SnapshotRepositoryOptions) {
    this.objectsPath = path.join(options.rootPath, 'objects');
    this.manifestsPath = path.join(options.rootPath, 'manifests');
    this.indexPath = path.join(options.rootPath, 'index.json');
  }

  public async initialize(): Promise<void> {
    await fs.mkdir(this.objectsPath, { recursive: true });
    await fs.mkdir(this.manifestsPath, { recursive: true });
    if (!(await exists(this.indexPath))) {
      await atomicWriteJson(this.indexPath, { version: 1, snapshots: [] } satisfies SnapshotIndex);
    }
  }

  public updateOptions(options: SnapshotRepositoryOptions): void {
    if (path.resolve(options.rootPath) !== path.resolve(this.options.rootPath)) {
      this.objectsPath = path.join(options.rootPath, 'objects');
      this.manifestsPath = path.join(options.rootPath, 'manifests');
      this.indexPath = path.join(options.rootPath, 'index.json');
    }
    this.options = options;
  }

  public async createSnapshot(world: DiscoveredWorld, label?: string): Promise<SnapshotSummary> {
    await this.initialize();
    const scanned = await scanWorldFiles(world.path);
    const snapshotId = randomUUID() as SnapshotId;
    const createdAt = new Date().toISOString();
    const entries = scanned.map(({ sourcePath: _sourcePath, ...entry }) => entry);
    const manifest: WorldManifest = {
      schemaVersion: 1,
      worldId: world.id,
      snapshotId,
      createdAt,
      entries,
      totalBytes: entries.reduce((sum, entry) => sum + entry.sizeBytes, 0),
      manifestHash: hashManifestEntries(entries)
    };

    const missing = [];
    let additionalBytes = 0;
    for (const entry of scanned) {
      const target = this.objectPath(entry.hash);
      if (!(await exists(target))) {
        missing.push({ entry, target });
        additionalBytes += entry.sizeBytes;
      }
    }

    const usage = await this.getUsage();
    if (usage.usedBytes + additionalBytes > this.options.capBytes) {
      throw new Error(`Local snapshot cap exceeded: ${usage.usedBytes + additionalBytes} > ${this.options.capBytes}`);
    }

    for (const { entry, target } of missing) {
      await fs.mkdir(path.dirname(target), { recursive: true });
      try {
        await fs.copyFile(entry.sourcePath, target, fsConstants.COPYFILE_EXCL);
      } catch (error) {
        if (!isAlreadyExists(error)) throw error;
      }
      await fs.chmod(target, 0o600);
    }

    await atomicWriteJson(this.manifestPath(snapshotId), manifest);
    const index = await this.readIndex();
    const parent = index.snapshots.find((snapshot) => snapshot.worldId === world.id && snapshot.state !== 'trashed');
    const summary: SnapshotSummary = {
      id: snapshotId,
      worldId: world.id,
      ...(parent ? { parentSnapshotId: parent.id } : {}),
      createdAt,
      ...(label ? { label } : {}),
      pinned: false,
      totalBytes: manifest.totalBytes,
      objectCount: entries.length,
      state: 'local'
    };
    index.snapshots.unshift(summary);
    await this.writeIndex(index);
    return summary;
  }

  public async listSnapshots(worldId: WorldId): Promise<SnapshotSummary[]> {
    const index = await this.readIndex();
    return index.snapshots
      .filter((snapshot) => snapshot.worldId === worldId && snapshot.state !== 'trashed')
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  }

  public async getSnapshot(snapshotId: SnapshotId): Promise<SnapshotSummary> {
    const snapshot = (await this.readIndex()).snapshots.find((item) => item.id === snapshotId);
    if (!snapshot) throw new Error(`Snapshot not found: ${snapshotId}`);
    return snapshot;
  }

  public async readManifest(snapshotId: SnapshotId): Promise<WorldManifest> {
    const raw = JSON.parse(await fs.readFile(this.manifestPath(snapshotId), 'utf8'));
    return worldManifestSchema.parse(raw) as WorldManifest;
  }

  public async setPinned(snapshotId: SnapshotId, pinned: boolean): Promise<SnapshotSummary> {
    const index = await this.readIndex();
    const position = index.snapshots.findIndex((snapshot) => snapshot.id === snapshotId);
    if (position < 0) throw new Error(`Snapshot not found: ${snapshotId}`);
    const current = index.snapshots[position]!;
    const next = { ...current, pinned };
    index.snapshots[position] = next;
    await this.writeIndex(index);
    return next;
  }

  public async deleteSnapshot(snapshotId: SnapshotId): Promise<boolean> {
    const index = await this.readIndex();
    const snapshot = index.snapshots.find((item) => item.id === snapshotId);
    if (!snapshot) return false;
    if (snapshot.pinned) throw new Error('Pinned snapshots must be unpinned before deletion');
    index.snapshots = index.snapshots.filter((item) => item.id !== snapshotId);
    await this.writeIndex(index);
    await fs.rm(this.manifestPath(snapshotId), { force: true });
    await this.collectUnreferencedObjects(index);
    return true;
  }

  public async restoreAsCopy(
    snapshotId: SnapshotId,
    targetParent: string,
    targetName: string
  ): Promise<SnapshotRestoreResult> {
    const manifest = await this.readManifest(snapshotId);
    const safeName = sanitizeWorldName(targetName);
    const targetPath = await nextAvailableDirectory(targetParent, safeName);
    const stagingPath = path.join(targetParent, `.mc-cloudsave-restore-${randomUUID()}`);
    await fs.mkdir(stagingPath, { recursive: true });

    try {
      for (const entry of manifest.entries) {
        const output = resolveWithin(stagingPath, entry.path);
        await fs.mkdir(path.dirname(output), { recursive: true });
        const objectPath = this.objectPath(entry.hash);
        if (!(await exists(objectPath))) throw new Error(`Snapshot object is missing: ${entry.hash}`);
        await fs.copyFile(objectPath, output);
        if (entry.mode !== undefined) await fs.chmod(output, entry.mode);
      }
      if (!(await exists(path.join(stagingPath, 'level.dat')))) {
        throw new Error('Restored snapshot is not a valid Minecraft world');
      }
      const worldId = randomUUID() as WorldId;
      await atomicWriteJson(path.join(stagingPath, '.mc-cloudsave.json'), { schemaVersion: 1, worldId });
      await fs.rename(stagingPath, targetPath);
      return { targetPath, worldId };
    } catch (error) {
      await fs.rm(stagingPath, { recursive: true, force: true });
      throw error;
    }
  }

  public async getUsage(): Promise<{ usedBytes: number; limitBytes: number }> {
    await this.initialize();
    let usedBytes = 0;
    for (const prefix of await fs.readdir(this.objectsPath, { withFileTypes: true })) {
      if (!prefix.isDirectory()) continue;
      const prefixPath = path.join(this.objectsPath, prefix.name);
      for (const item of await fs.readdir(prefixPath, { withFileTypes: true })) {
        if (item.isFile()) usedBytes += (await fs.stat(path.join(prefixPath, item.name))).size;
      }
    }
    return { usedBytes, limitBytes: this.options.capBytes };
  }

  public getObjectPath(hash: ObjectHash): string {
    return this.objectPath(hash);
  }

  private objectPath(hash: ObjectHash): string {
    if (!/^[a-f0-9]{64}$/.test(hash)) throw new Error('Invalid content hash');
    return path.join(this.objectsPath, hash.slice(0, 2), hash);
  }

  private manifestPath(snapshotId: SnapshotId): string {
    return path.join(this.manifestsPath, `${snapshotId}.json`);
  }

  private async readIndex(): Promise<SnapshotIndex> {
    await this.initialize();
    const raw = JSON.parse(await fs.readFile(this.indexPath, 'utf8')) as { version?: unknown; snapshots?: unknown[] };
    return {
      version: 1,
      snapshots: Array.isArray(raw.snapshots)
        ? raw.snapshots.map((snapshot) => snapshotSummarySchema.parse(snapshot) as SnapshotSummary)
        : []
    };
  }

  private async writeIndex(index: SnapshotIndex): Promise<void> {
    await atomicWriteJson(this.indexPath, index);
  }

  private async collectUnreferencedObjects(index: SnapshotIndex): Promise<void> {
    const referenced = new Set<string>();
    for (const snapshot of index.snapshots) {
      try {
        const manifest = await this.readManifest(snapshot.id);
        manifest.entries.forEach((entry) => referenced.add(entry.hash));
      } catch {
        // A corrupt index must not cause broad deletion; skip collection entirely.
        return;
      }
    }

    for (const prefix of await fs.readdir(this.objectsPath, { withFileTypes: true })) {
      if (!prefix.isDirectory()) continue;
      const prefixPath = path.join(this.objectsPath, prefix.name);
      for (const item of await fs.readdir(prefixPath, { withFileTypes: true })) {
        if (item.isFile() && !referenced.has(item.name)) {
          await fs.rm(path.join(prefixPath, item.name), { force: true });
        }
      }
    }
  }
}

async function atomicWriteJson(filePath: string, value: unknown): Promise<void> {
  await fs.mkdir(path.dirname(filePath), { recursive: true });
  const temporary = `${filePath}.${randomUUID()}.tmp`;
  await fs.writeFile(temporary, JSON.stringify(value, null, 2), { encoding: 'utf8', mode: 0o600 });
  await fs.rename(temporary, filePath);
}

function sanitizeWorldName(value: string): string {
  const result = value.replace(/[<>:"/\\|?*\u0000-\u001f]/g, '_').trim().replace(/[. ]+$/g, '');
  if (!result) throw new Error('Invalid restore name');
  return result;
}

async function nextAvailableDirectory(parent: string, base: string): Promise<string> {
  let counter = 0;
  while (true) {
    const candidate = path.join(parent, counter === 0 ? base : `${base} (${counter})`);
    if (!(await exists(candidate))) return candidate;
    counter += 1;
  }
}

async function exists(filePath: string): Promise<boolean> {
  try {
    await fs.access(filePath);
    return true;
  } catch {
    return false;
  }
}

function isAlreadyExists(error: unknown): boolean {
  return error instanceof Error && 'code' in error && error.code === 'EEXIST';
}
