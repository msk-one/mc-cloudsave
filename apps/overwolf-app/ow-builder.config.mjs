import { readFile } from 'node:fs/promises';

const packageJson = JSON.parse(await readFile(new URL('./package.json', import.meta.url), 'utf8'));
const target = process.env.OW_TARGET ?? process.platform;
const windowsTarget = target === 'win' || target === 'win32';

export default {
  ...packageJson.build,
  extraMetadata: {
    overwolf: {
      packages: windowsTarget ? ['gep'] : []
    }
  }
};
