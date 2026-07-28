import { promises as fs } from 'node:fs';
import os from 'node:os';
import path from 'node:path';

import { describe, expect, it } from 'vitest';

import type { DiscoveredWorld } from '@mc-cloudsave/domain-core';

import { LocalSnapshotRepository } from './index.js';

describe('LocalSnapshotRepository', () => {
  it('deduplicates unchanged objects and restores as a copy', async () => {
    const root = await fs.mkdtemp(path.join(os.tmpdir(), 'snapshots-'));
    const saves = path.join(root, 'saves');
    const worldPath = path.join(saves, 'World');
    await fs.mkdir(path.join(worldPath, 'region'), { recursive: true });
    await fs.writeFile(path.join(worldPath, 'level.dat'), 'level');
    await fs.writeFile(path.join(worldPath, 'region', 'r.0.0.mca'), 'region');

    const repository = new LocalSnapshotRepository({
      rootPath: path.join(root, 'repository'),
      capBytes: 1024 * 1024
    });
    const world = {
      id: 'a2cc2e55-e2f0-45f0-9f0f-a5e635218133',
      installationId: '91b273d8-7736-4abf-a87f-d65c575ca7ac',
      name: 'World',
      directoryName: 'World',
      path: worldPath,
      sizeBytes: 11,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
      hasIcon: false,
      gameMode: 'survival',
      minecraftVersion: '1.21.1',
      managed: true,
      syncEnabled: false
    } as DiscoveredWorld;

    const first = await repository.createSnapshot(world);
    const usageAfterFirst = await repository.getUsage();
    await repository.createSnapshot(world);
    const usageAfterSecond = await repository.getUsage();
    expect(usageAfterSecond.usedBytes).toBe(usageAfterFirst.usedBytes);

    const restored = await repository.restoreAsCopy(first.id, saves, 'Restored');
    expect(await fs.readFile(path.join(restored.targetPath, 'level.dat'), 'utf8')).toBe('level');
    expect(restored.worldId).not.toBe(world.id);
  });

  it('blocks snapshots above the configured cap', async () => {
    const root = await fs.mkdtemp(path.join(os.tmpdir(), 'snapshot-cap-'));
    const worldPath = path.join(root, 'World');
    await fs.mkdir(worldPath);
    await fs.writeFile(path.join(worldPath, 'level.dat'), 'too-large');
    const repository = new LocalSnapshotRepository({ rootPath: path.join(root, 'repo'), capBytes: 2 });
    const world = {
      id: '24079d32-d0cf-4d82-a2c8-abf14e891c68',
      installationId: 'dc182d8b-bb07-4424-b7fb-9ad04942fb1a',
      name: 'World',
      directoryName: 'World',
      path: worldPath,
      sizeBytes: 9,
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
      hasIcon: false,
      gameMode: 'unknown',
      minecraftVersion: 'unknown',
      managed: true,
      syncEnabled: false
    } as DiscoveredWorld;
    await expect(repository.createSnapshot(world)).rejects.toThrow('cap exceeded');
  });
});
