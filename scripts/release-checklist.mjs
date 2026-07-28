import { access } from 'node:fs/promises';
import path from 'node:path';

const requiredFiles = [
  'apps/overwolf-app/package.json',
  'docs/OVERWOLF_QA_CHECKLIST.md',
  'docs/OPERATIONS_RUNBOOK.md',
  'docs/API_PROTOCOL.md',
  'docs/THREAT_MODEL.md',
  'docs/MILESTONE_ZERO.md',
  'infra/main.bicep',
  'services/cloud-api/src/index.ts',
  'apps/overwolf-app/ow-builder.config.mjs',
  '.github/workflows/ci.yml'
];

const missing = [];

for (const file of requiredFiles) {
  try {
    await access(path.resolve(process.cwd(), file));
  } catch {
    missing.push(file);
  }
}

if (missing.length > 0) {
  console.error('Release checklist failed. Missing required files:');
  for (const file of missing) {
    console.error(`- ${file}`);
  }
  process.exit(1);
}

console.log('Release checklist passed. Required development and release artifacts are present.');
