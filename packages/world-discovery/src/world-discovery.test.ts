import { promises as fs } from 'node:fs';
import os from 'node:os';
import path from 'node:path';

import { describe, expect, it } from 'vitest';

import {
  CompositeInstallationProvider,
  duplicateWorldSafely,
  ensureManagedWorldId,
  resolveCurseForgeRoot,
  resolveVanillaRoot,
  scanWorlds
} from './index.js';

describe('cross-platform installation discovery', () => {
  it('resolves vanilla and CurseForge defaults', () => {
    expect(resolveVanillaRoot({ platform: 'darwin', homeDir: '/Users/player' }))
      .toBe('/Users/player/Library/Application Support/minecraft');
    expect(resolveVanillaRoot({ platform: 'linux', homeDir: '/home/player' }))
      .toBe('/home/player/.minecraft');
    expect(resolveCurseForgeRoot({ platform: 'linux', homeDir: '/home/player' }))
      .toBe('/home/player/Documents/curseforge/minecraft');
  });

  it('discovers vanilla and CurseForge worlds with opaque stable IDs', async () => {
    const home = await fs.mkdtemp(path.join(os.tmpdir(), 'mc-discovery-'));
    const vanilla = path.join(home, '.minecraft');
    const curseForge = path.join(home, 'Documents', 'curseforge', 'minecraft');
    await createWorld(path.join(vanilla, 'saves'), 'VanillaWorld');
    const instance = path.join(curseForge, 'Instances', 'Sky Pack');
    await createWorld(path.join(instance, 'saves'), 'PackWorld');
    await fs.writeFile(path.join(instance, 'minecraftinstance.json'), JSON.stringify({
      name: 'Sky Pack',
      projectID: 42,
      fileID: 99,
      gameVersion: '1.21.1',
      baseModLoader: { name: 'neoforge-21' }
    }));

    const provider = new CompositeInstallationProvider({ platform: 'linux', homeDir: home });
    const installations = await provider.scanInstallations();
    expect(installations).toHaveLength(2);

    const pack = installations.find((item) => item.launcher === 'curseforge');
    expect(pack?.modpack?.projectId).toBe(42);
    const worlds = await scanWorlds(pack!);
    expect(worlds[0]?.name).toBe('PackWorld');
    expect(worlds[0]?.path).toContain('PackWorld');
  });

  it('manages and duplicates a world without reusing its identity', async () => {
    const root = await fs.mkdtemp(path.join(os.tmpdir(), 'mc-duplicate-'));
    const savesPath = path.join(root, 'saves');
    const source = await createWorld(savesPath, 'Original');
    const installation = {
      id: 'f4c337fa-e634-4a72-a31f-e9438d4bde70' as never,
      name: 'Minecraft Java',
      launcher: 'vanilla' as const,
      instancePath: root,
      savesPath
    };

    const originalId = await ensureManagedWorldId(source);
    const duplicate = await duplicateWorldSafely(source, 'Copy', installation);
    expect(duplicate.name).toBe('Copy');
    expect(duplicate.id).not.toBe(originalId);
    expect(duplicate.managed).toBe(true);
  });
});

async function createWorld(savesPath: string, name: string): Promise<string> {
  const worldPath = path.join(savesPath, name);
  await fs.mkdir(path.join(worldPath, 'region'), { recursive: true });
  await fs.writeFile(path.join(worldPath, 'level.dat'), Buffer.from('not-real-nbt'));
  await fs.writeFile(path.join(worldPath, 'region', 'r.0.0.mca'), Buffer.from('region'));
  return worldPath;
}
