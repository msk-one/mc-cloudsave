import { DefaultAzureCredential } from '@azure/identity';
import {
  BlobSASPermissions,
  BlobServiceClient,
  SASProtocol,
  generateBlobSASQueryParameters
} from '@azure/storage-blob';
import type { AccountId, ObjectHash, SnapshotId, WorldManifest } from '@mc-cloudsave/domain-core';
import type { ObjectGrant } from '@mc-cloudsave/sync-contracts';

export interface ObjectStorage {
  hasObject(accountId: AccountId, hash: ObjectHash, expectedSize?: number): Promise<boolean>;
  createObjectGrant(accountId: AccountId, hash: ObjectHash, method: 'PUT' | 'GET'): Promise<ObjectGrant>;
  writeManifest(accountId: AccountId, snapshotId: SnapshotId, manifest: WorldManifest): Promise<string>;
  readManifest(accountId: AccountId, blobName: string): Promise<WorldManifest>;
  deleteObject(accountId: AccountId, hash: ObjectHash): Promise<void>;
  deleteManifest(accountId: AccountId, blobName: string): Promise<void>;
}

export class AzureObjectStorage implements ObjectStorage {
  private readonly service: BlobServiceClient;
  private readonly containerName: string;
  private readonly accountName: string;

  public constructor() {
    const accountUrl = requiredEnv('STORAGE_ACCOUNT_URL');
    this.accountName = new URL(accountUrl).hostname.split('.')[0]!;
    this.containerName = process.env.STORAGE_CONTAINER ?? 'cloud-saves';
    this.service = new BlobServiceClient(accountUrl, new DefaultAzureCredential());
  }

  public async hasObject(accountId: AccountId, hash: ObjectHash, expectedSize?: number): Promise<boolean> {
    const blob = this.service.getContainerClient(this.containerName).getBlockBlobClient(objectName(accountId, hash));
    if (!(await blob.exists())) return false;
    if (expectedSize === undefined) return true;
    const properties = await blob.getProperties();
    return properties.contentLength === expectedSize;
  }

  public async createObjectGrant(
    accountId: AccountId,
    hash: ObjectHash,
    method: 'PUT' | 'GET'
  ): Promise<ObjectGrant> {
    const now = new Date();
    const startsOn = new Date(now.getTime() - 60_000);
    const expiresOn = new Date(now.getTime() + 5 * 60_000);
    const delegationKey = await this.service.getUserDelegationKey(startsOn, expiresOn);
    const name = objectName(accountId, hash);
    const sas = generateBlobSASQueryParameters({
      containerName: this.containerName,
      blobName: name,
      permissions: BlobSASPermissions.parse(method === 'PUT' ? 'cw' : 'r'),
      protocol: SASProtocol.Https,
      startsOn,
      expiresOn
    }, delegationKey, this.accountName);
    const blob = this.service.getContainerClient(this.containerName).getBlockBlobClient(name);
    return {
      hash,
      url: `${blob.url}?${sas.toString()}`,
      expiresAt: expiresOn.toISOString(),
      method
    };
  }

  public async writeManifest(
    accountId: AccountId,
    snapshotId: SnapshotId,
    manifest: WorldManifest
  ): Promise<string> {
    const name = `accounts/${accountId}/manifests/${snapshotId}.json`;
    const data = JSON.stringify(manifest);
    await this.service.getContainerClient(this.containerName).getBlockBlobClient(name).upload(
      data,
      Buffer.byteLength(data),
      {
        blobHTTPHeaders: { blobContentType: 'application/json' },
        conditions: { ifNoneMatch: '*' }
      }
    );
    return name;
  }

  public async readManifest(accountId: AccountId, blobName: string): Promise<WorldManifest> {
    if (!blobName.startsWith(`accounts/${accountId}/manifests/`)) {
      throw new Error('Manifest does not belong to the authenticated account');
    }
    const response = await this.service.getContainerClient(this.containerName)
      .getBlockBlobClient(blobName)
      .downloadToBuffer();
    return JSON.parse(response.toString('utf8')) as WorldManifest;
  }

  public async deleteObject(accountId: AccountId, hash: ObjectHash): Promise<void> {
    await this.service.getContainerClient(this.containerName)
      .deleteBlob(objectName(accountId, hash), { deleteSnapshots: 'include' });
  }

  public async deleteManifest(accountId: AccountId, blobName: string): Promise<void> {
    if (!blobName.startsWith(`accounts/${accountId}/manifests/`)) {
      throw new Error('Manifest does not belong to the authenticated account');
    }
    await this.service.getContainerClient(this.containerName)
      .deleteBlob(blobName, { deleteSnapshots: 'include' });
  }
}

export class MemoryObjectStorage implements ObjectStorage {
  public readonly objects = new Map<string, number>();
  public readonly manifests = new Map<string, WorldManifest>();

  public async hasObject(accountId: AccountId, hash: ObjectHash, expectedSize?: number): Promise<boolean> {
    const size = this.objects.get(`${accountId}:${hash}`);
    return size !== undefined && (expectedSize === undefined || size === expectedSize);
  }

  public async createObjectGrant(accountId: AccountId, hash: ObjectHash, method: 'PUT' | 'GET'): Promise<ObjectGrant> {
    return {
      hash,
      method,
      url: `https://storage.invalid/accounts/${accountId}/objects/${hash}?sig=test`,
      expiresAt: new Date(Date.now() + 300_000).toISOString()
    };
  }

  public async writeManifest(accountId: AccountId, snapshotId: SnapshotId, manifest: WorldManifest): Promise<string> {
    const name = `accounts/${accountId}/manifests/${snapshotId}.json`;
    this.manifests.set(name, structuredClone(manifest));
    return name;
  }

  public async readManifest(_accountId: AccountId, blobName: string): Promise<WorldManifest> {
    const manifest = this.manifests.get(blobName);
    if (!manifest) throw new Error('Manifest not found');
    return structuredClone(manifest);
  }

  public async deleteObject(accountId: AccountId, hash: ObjectHash): Promise<void> {
    this.objects.delete(`${accountId}:${hash}`);
  }

  public async deleteManifest(_accountId: AccountId, blobName: string): Promise<void> {
    this.manifests.delete(blobName);
  }
}

function objectName(accountId: AccountId, hash: ObjectHash): string {
  return `accounts/${accountId}/objects/${hash}`;
}

function requiredEnv(name: string): string {
  const value = process.env[name];
  if (!value) throw new Error(`${name} is required`);
  return value;
}
