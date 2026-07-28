import { promises as fs } from 'node:fs';
import path from 'node:path';

import { safeStorage } from 'electron';

export interface CredentialStatus {
  persistent: boolean;
  available: boolean;
  warning?: string;
}

export class CredentialStore {
  private sessionValue: string | null = null;

  public constructor(private readonly credentialPath: string) {}

  public getStatus(): CredentialStatus {
    const persistent = safeStorage.isEncryptionAvailable();
    return persistent
      ? { persistent: true, available: true }
      : {
          persistent: false,
          available: this.sessionValue !== null,
          warning: 'Secure OS credential storage is unavailable. Cloud login lasts only for this session.'
        };
  }

  public async get(): Promise<string | null> {
    if (!safeStorage.isEncryptionAvailable()) return this.sessionValue;
    try {
      return safeStorage.decryptString(await fs.readFile(this.credentialPath));
    } catch {
      return null;
    }
  }

  public async set(value: string): Promise<void> {
    if (!safeStorage.isEncryptionAvailable()) {
      this.sessionValue = value;
      return;
    }
    await fs.mkdir(path.dirname(this.credentialPath), { recursive: true });
    const temporary = `${this.credentialPath}.tmp`;
    await fs.writeFile(temporary, safeStorage.encryptString(value), { mode: 0o600 });
    await fs.rename(temporary, this.credentialPath);
  }

  public async clear(): Promise<void> {
    this.sessionValue = null;
    await fs.rm(this.credentialPath, { force: true });
  }
}
