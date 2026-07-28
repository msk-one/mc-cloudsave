import { promises as fs } from 'node:fs';
import os from 'node:os';
import path from 'node:path';

import { describe, expect, it } from 'vitest';

import { hashManifestEntries, scanWorldFiles } from './manifest.js';

describe('world manifest scanner', () => {
  it('is deterministic and excludes transient files', async () => {
    const root = await fs.mkdtemp(path.join(os.tmpdir(), 'manifest-'));
    await fs.mkdir(path.join(root, 'region'));
    await fs.writeFile(path.join(root, 'region', 'r.0.0.mca'), 'region');
    await fs.writeFile(path.join(root, 'level.dat'), 'level');
    await fs.writeFile(path.join(root, 'session.lock'), 'lock');

    const first = await scanWorldFiles(root);
    const second = await scanWorldFiles(root);

    expect(first.map((entry) => entry.path)).toEqual(['level.dat', 'region/r.0.0.mca']);
    expect(hashManifestEntries(first)).toBe(hashManifestEntries(second));
  });

  it.skipIf(process.platform === 'darwin' || process.platform === 'win32')('rejects cross-platform case collisions', async () => {
    const root = await fs.mkdtemp(path.join(os.tmpdir(), 'manifest-case-'));
    await fs.writeFile(path.join(root, 'Data'), 'one');
    await fs.writeFile(path.join(root, 'data'), 'two');
    await expect(scanWorldFiles(root)).rejects.toThrow('case collision');
  });
});
