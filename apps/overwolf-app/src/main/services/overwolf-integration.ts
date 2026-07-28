import { EventEmitter } from 'node:events';

import { app as electronApp } from 'electron';

import { StructuredLogger } from '@mc-cloudsave/domain-core';

import type { BrowserWindow } from 'electron';
import type { overwolf } from '@overwolf/ow-electron';

const loggerContext = StructuredLogger.createContext('OverwolfGep');
const MINECRAFT_GAME_ID = 10878;

export interface GepSessionEvent {
  type: 'started' | 'ended' | 'changed';
  gameDirectory?: string;
  worldId?: string;
}

export class OverwolfIntegration extends EventEmitter {
  private readonly owApp = electronApp as unknown as overwolf.OverwolfApp;
  private activeGameDirectory: string | null = null;
  private available = false;

  public initialize(mainWindow: BrowserWindow): void {
    if (process.platform !== 'win32') return;
    const packageManager = this.owApp.overwolf?.packages as any;
    if (!packageManager) {
      StructuredLogger.log('warn', loggerContext, 'GEP unavailable; portable monitoring will be used');
      return;
    }

    packageManager.on('ready', async (_event: unknown, packageName: string, version: string) => {
      if (packageName !== 'gep') return;
      StructuredLogger.log('info', loggerContext, 'GEP package ready', { packageName, version });
      try {
        await this.registerMinecraftGep();
        this.available = true;
        mainWindow.webContents.send('system.log', `[ow] Minecraft GEP ready (${version})`);
      } catch (error) {
        StructuredLogger.log('warn', loggerContext, 'GEP registration failed; using portable fallback', {
          error: error instanceof Error ? error.message : String(error)
        });
      }
    });

    packageManager.on('failed-to-initialize', (_event: unknown, packageName: string) => {
      if (packageName === 'gep') this.available = false;
    });
    packageManager.on('crashed', (_event: unknown, packageName: string) => {
      if (packageName === 'gep') this.available = false;
    });
  }

  public isAvailable(): boolean {
    return this.available;
  }

  public getActiveGameDirectory(): string | null {
    return this.activeGameDirectory;
  }

  private async registerMinecraftGep(): Promise<void> {
    const gep = (this.owApp.overwolf?.packages as any)?.gep;
    if (!gep) throw new Error('GEP API unavailable');
    gep.removeAllListeners();

    gep.on('game-detected', (event: any, gameId: number) => {
      if (gameId === MINECRAFT_GAME_ID) event.enable();
    });
    const handleGameInfo = (_event: unknown, gameId: number, payload: unknown) => {
      if (gameId !== MINECRAFT_GAME_ID) return;
      const fields = flattenPayload(payload);
      const gameDirectory = stringField(fields, 'game_dir');
      const worldId = stringField(fields, 'world_id');
      if (gameDirectory) this.activeGameDirectory = gameDirectory;
      this.emit('session', {
        type: 'changed',
        ...(gameDirectory ? { gameDirectory } : {}),
        ...(worldId ? { worldId } : {})
      } satisfies GepSessionEvent);
    };
    gep.on('new-info-update', handleGameInfo);
    gep.on('new-game-event', handleGameInfo);
    gep.on('game-exit', (_event: unknown, gameId: number) => {
      if (gameId !== MINECRAFT_GAME_ID) return;
      const gameDirectory = this.activeGameDirectory ?? undefined;
      this.activeGameDirectory = null;
      this.emit('session', {
        type: 'ended',
        ...(gameDirectory ? { gameDirectory } : {})
      } satisfies GepSessionEvent);
    });
    await gep.setRequiredFeatures(MINECRAFT_GAME_ID, ['game_info']);
  }
}

function flattenPayload(value: unknown, output: Record<string, unknown> = {}): Record<string, unknown> {
  if (!value || typeof value !== 'object') return output;
  for (const [key, child] of Object.entries(value as Record<string, unknown>)) {
    output[key] = child;
    if (child && typeof child === 'object') flattenPayload(child, output);
  }
  return output;
}

function stringField(fields: Record<string, unknown>, key: string): string | undefined {
  const value = fields[key];
  if (typeof value !== 'string' || value.length === 0) return undefined;
  return value.replace(/^"+|"+$/g, '');
}
