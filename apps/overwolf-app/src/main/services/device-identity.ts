import { randomUUID } from 'node:crypto';
import { promises as fs } from 'node:fs';
import path from 'node:path';

import type { DeviceId } from '@mc-cloudsave/domain-core';

export class DeviceIdentity {
  private readonly filePath: string;

  public constructor(statePath: string) {
    this.filePath = path.join(statePath, 'device.json');
  }

  public async get(): Promise<DeviceId> {
    try {
      const value = JSON.parse(await fs.readFile(this.filePath, 'utf8')) as { deviceId?: unknown };
      if (typeof value.deviceId === 'string') return value.deviceId as DeviceId;
    } catch {
      // Create the product-owned device identity below.
    }
    const deviceId = randomUUID() as DeviceId;
    await fs.mkdir(path.dirname(this.filePath), { recursive: true });
    await fs.writeFile(this.filePath, JSON.stringify({ deviceId }, null, 2), { encoding: 'utf8', mode: 0o600 });
    return deviceId;
  }
}
