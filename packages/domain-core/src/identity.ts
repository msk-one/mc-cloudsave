import { v5 as uuidv5 } from 'uuid';

import type { InstallationId, WorldId } from './types.js';

const INSTALLATION_NAMESPACE = '58ed9754-e9e1-4f4c-99ea-3bcbe7e8d7ae';
const WORLD_NAMESPACE = 'f6f44f61-9146-4ed8-b4c2-b79ea392fa27';

export function installationIdForPath(pathValue: string): InstallationId {
  return uuidv5(pathValue, INSTALLATION_NAMESPACE) as InstallationId;
}

export function unmanagedWorldIdForPath(pathValue: string): WorldId {
  return uuidv5(pathValue, WORLD_NAMESPACE) as WorldId;
}
