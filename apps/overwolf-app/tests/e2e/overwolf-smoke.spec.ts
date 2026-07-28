import { mkdtemp, mkdir, writeFile } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';

import { _electron as electron, expect, test } from '@playwright/test';

test('guest manager boots with hardened renderer and discovers a vanilla world', async () => {
  const root = await mkdtemp(path.join(os.tmpdir(), 'mccs-e2e-'));
  const home = path.join(root, 'home');
  const appData = path.join(home, 'AppData', 'Roaming');
  const minecraftRoot = process.platform === 'darwin'
    ? path.join(home, 'Library', 'Application Support', 'minecraft')
    : process.platform === 'win32'
      ? path.join(appData, '.minecraft')
      : path.join(home, '.minecraft');
  const world = path.join(minecraftRoot, 'saves', 'Integration World');
  await mkdir(world, { recursive: true });
  await writeFile(path.join(world, 'level.dat'), Buffer.from('test-level-data'));

  const application = await electron.launch({
    args: [path.resolve('.'), `--user-data-dir=${path.join(root, 'profile')}`],
    cwd: path.resolve('.'),
    env: {
      ...process.env,
      HOME: home,
      APPDATA: appData,
      NODE_ENV: 'production'
    }
  });

  try {
    const window = await application.firstWindow();
    await expect(window.getByRole('heading', { name: 'MC Cloud Save' })).toBeVisible();
    await expect(window.getByText('Guest mode', { exact: true })).toBeVisible();
    await expect(window.getByRole('button', { name: /Integration World/ })).toBeVisible();
    expect(await window.evaluate(() => typeof (window as unknown as { require?: unknown }).require)).toBe('undefined');
    expect(await window.evaluate(() => typeof (window as unknown as { process?: unknown }).process)).toBe('undefined');
  } finally {
    await application.close();
  }
});
