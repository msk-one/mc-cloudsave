import { execFile } from 'node:child_process';
import { promises as fs } from 'node:fs';
import path from 'node:path';
import { promisify } from 'node:util';

import type { OverwolfIntegration } from './overwolf-integration.js';

const execFileAsync = promisify(execFile);

export interface GameSessionMonitor {
  isWorldActive(worldPath: string): Promise<boolean>;
  assertStable(worldPath: string): Promise<void>;
}

export class GuardedGameSessionMonitor implements GameSessionMonitor {
  public constructor(private readonly overwolf: OverwolfIntegration) {}

  public async isWorldActive(worldPath: string): Promise<boolean> {
    const normalizedWorld = normalize(worldPath);
    const gepDirectory = this.overwolf.getActiveGameDirectory();
    if (gepDirectory && isWithin(normalize(gepDirectory), normalizedWorld)) return true;

    const commandLines = await javaCommandLines();
    return commandLines.some((commandLine) => {
      const gameDirectory = gameDirectoryFromCommandLine(commandLine);
      return gameDirectory ? isWithin(normalize(gameDirectory), normalizedWorld) : false;
    });
  }

  public async assertStable(worldPath: string): Promise<void> {
    if (await this.isWorldActive(worldPath)) {
      throw new Error('Minecraft is using this world. Sync and restore are blocked until the game exits.');
    }
    const before = await worldFingerprint(worldPath);
    await new Promise((resolve) => setTimeout(resolve, 1200));
    if (await this.isWorldActive(worldPath)) {
      throw new Error('Minecraft started while the world was being checked.');
    }
    const after = await worldFingerprint(worldPath);
    if (before !== after) throw new Error('World files are still changing. Try again after Minecraft has closed.');
  }
}

export function gameDirectoryFromCommandLine(commandLine: string): string | null {
  const match = /(?:^|\s)--gameDir(?:=|\s+)(?:"([^"]+)"|'([^']+)'|(\S+))/i.exec(commandLine);
  return match?.[1] ?? match?.[2] ?? match?.[3] ?? null;
}

async function javaCommandLines(): Promise<string[]> {
  try {
    if (process.platform === 'win32') {
      const { stdout } = await execFileAsync('powershell.exe', [
        '-NoProfile',
        '-NonInteractive',
        '-Command',
        "Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe'\" | Select-Object -ExpandProperty CommandLine"
      ], { timeout: 4000, windowsHide: true });
      return stdout.split(/\r?\n/).filter(Boolean);
    }
    const { stdout } = await execFileAsync('ps', ['-axo', 'command='], { timeout: 4000 });
    return stdout.split(/\r?\n/).filter((line) => /(?:^|\/)java(?:\s|$)/i.test(line));
  } catch {
    return [];
  }
}

async function worldFingerprint(root: string): Promise<string> {
  const parts: string[] = [];
  const queue = [root];
  while (queue.length > 0) {
    const current = queue.pop();
    if (!current) continue;
    for (const entry of await fs.readdir(current, { withFileTypes: true })) {
      const full = path.join(current, entry.name);
      if (entry.isDirectory()) queue.push(full);
      else if (entry.isFile()) {
        const stat = await fs.stat(full);
        parts.push(`${path.relative(root, full)}:${stat.size}:${stat.mtimeMs}`);
      }
    }
  }
  return parts.sort().join('|');
}

function normalize(value: string): string {
  return path.resolve(value).toLocaleLowerCase();
}

function isWithin(parent: string, child: string): boolean {
  const relative = path.relative(parent, child);
  return relative === '' || (!relative.startsWith('..') && !path.isAbsolute(relative));
}
