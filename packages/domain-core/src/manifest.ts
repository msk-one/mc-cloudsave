import { createHash } from 'node:crypto';
import { createReadStream } from 'node:fs';
import { promises as fs } from 'node:fs';
import path from 'node:path';

import type { ManifestEntry, ObjectHash } from './types.js';

export const WORLD_MARKER_FILE = '.mc-cloudsave.json';
export const DEFAULT_WORLD_EXCLUDES = new Set([
  'session.lock',
  WORLD_MARKER_FILE,
  '.DS_Store',
  'Thumbs.db'
]);

export async function sha256FileContent(filePath: string): Promise<ObjectHash> {
  return await new Promise<ObjectHash>((resolve, reject) => {
    const hash = createHash('sha256');
    const input = createReadStream(filePath);
    input.on('data', (chunk) => hash.update(chunk));
    input.on('error', reject);
    input.on('end', () => resolve(hash.digest('hex') as ObjectHash));
  });
}

export function hashManifestEntries(entries: ManifestEntry[]): ObjectHash {
  const canonical = entries
    .map((entry) => `${entry.path}\0${entry.hash}\0${entry.sizeBytes}`)
    .join('\n');
  return createHash('sha256').update(canonical).digest('hex') as ObjectHash;
}

export interface ScannedManifestEntry extends ManifestEntry {
  sourcePath: string;
}

export async function scanWorldFiles(worldPath: string): Promise<ScannedManifestEntry[]> {
  const root = path.resolve(worldPath);
  const queue = [root];
  const entries: ScannedManifestEntry[] = [];
  const caseFolded = new Set<string>();

  while (queue.length > 0) {
    const current = queue.pop();
    if (!current) {
      continue;
    }

    const children = await fs.readdir(current, { withFileTypes: true });
    children.sort((a, b) => a.name.localeCompare(b.name));

    for (const child of children) {
      const fullPath = path.join(current, child.name);
      const relativePath = path.relative(root, fullPath).split(path.sep).join('/');

      if (!relativePath || relativePath.startsWith('../') || path.isAbsolute(relativePath)) {
        throw new Error(`Unsafe world entry: ${relativePath}`);
      }

      if (DEFAULT_WORLD_EXCLUDES.has(child.name) || child.name.endsWith('.lock') || child.name.endsWith('.tmp')) {
        continue;
      }

      const folded = relativePath.toLocaleLowerCase('en-US');
      if (caseFolded.has(folded)) {
        throw new Error(`Cross-platform case collision: ${relativePath}`);
      }
      caseFolded.add(folded);

      if (child.isSymbolicLink()) {
        throw new Error(`Symbolic links are not supported in managed worlds: ${relativePath}`);
      }
      if (child.isDirectory()) {
        queue.push(fullPath);
        continue;
      }
      if (!child.isFile()) {
        throw new Error(`Unsupported filesystem entry: ${relativePath}`);
      }

      const statBefore = await fs.stat(fullPath);
      const hash = await sha256FileContent(fullPath);
      const statAfter = await fs.stat(fullPath);
      if (statBefore.size !== statAfter.size || statBefore.mtimeMs !== statAfter.mtimeMs) {
        throw new Error(`World changed while being scanned: ${relativePath}`);
      }

      entries.push({
        path: relativePath,
        sourcePath: fullPath,
        hash,
        sizeBytes: statAfter.size,
        modifiedAt: statAfter.mtime.toISOString(),
        mode: statAfter.mode
      });
    }
  }

  return entries.sort((a, b) => a.path.localeCompare(b.path));
}
