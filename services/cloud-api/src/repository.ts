import { CosmosClient, type Container } from '@azure/cosmos';
import { DefaultAzureCredential } from '@azure/identity';
import type { AccountId } from '@mc-cloudsave/domain-core';

import type { CloudRecord } from './models.js';

export interface RecordRepository {
  get<T extends CloudRecord>(accountId: AccountId, id: string): Promise<T | null>;
  upsert<T extends CloudRecord>(record: T): Promise<T>;
  delete(accountId: AccountId, id: string): Promise<void>;
  query<T extends CloudRecord>(accountId: AccountId, recordType: CloudRecord['recordType']): Promise<T[]>;
  queryAll<T extends CloudRecord>(recordType: CloudRecord['recordType']): Promise<T[]>;
}

export class CosmosRecordRepository implements RecordRepository {
  private readonly container: Container;

  public constructor() {
    const endpoint = requiredEnv('COSMOS_ENDPOINT');
    const database = process.env.COSMOS_DATABASE ?? 'mc-cloudsave';
    const container = process.env.COSMOS_CONTAINER ?? 'records';
    const client = new CosmosClient({
      endpoint,
      aadCredentials: new DefaultAzureCredential()
    });
    this.container = client.database(database).container(container);
  }

  public async get<T extends CloudRecord>(accountId: AccountId, id: string): Promise<T | null> {
    try {
      const response = await this.container.item(id, accountId).read<T>();
      return response.resource ?? null;
    } catch (error) {
      if (isStatus(error, 404)) return null;
      throw error;
    }
  }

  public async upsert<T extends CloudRecord>(record: T): Promise<T> {
    const response = await this.container.items.upsert<T>(record);
    if (!response.resource) throw new Error(`Cosmos DB did not return ${record.id}`);
    return response.resource;
  }

  public async delete(accountId: AccountId, id: string): Promise<void> {
    await this.container.item(id, accountId).delete();
  }

  public async query<T extends CloudRecord>(
    accountId: AccountId,
    recordType: CloudRecord['recordType']
  ): Promise<T[]> {
    const response = await this.container.items.query<T>({
      query: 'SELECT * FROM c WHERE c.accountId = @accountId AND c.recordType = @recordType',
      parameters: [
        { name: '@accountId', value: accountId },
        { name: '@recordType', value: recordType }
      ]
    }, { partitionKey: accountId }).fetchAll();
    return response.resources;
  }

  public async queryAll<T extends CloudRecord>(recordType: CloudRecord['recordType']): Promise<T[]> {
    const response = await this.container.items.query<T>({
      query: 'SELECT * FROM c WHERE c.recordType = @recordType',
      parameters: [{ name: '@recordType', value: recordType }]
    }).fetchAll();
    return response.resources;
  }
}

/** Used by contract tests and local service development without Azure dependencies. */
export class MemoryRecordRepository implements RecordRepository {
  private readonly records = new Map<string, CloudRecord>();

  public async get<T extends CloudRecord>(accountId: AccountId, id: string): Promise<T | null> {
    return (this.records.get(`${accountId}:${id}`) as T | undefined) ?? null;
  }

  public async upsert<T extends CloudRecord>(record: T): Promise<T> {
    this.records.set(`${record.accountId}:${record.id}`, structuredClone(record));
    return structuredClone(record);
  }

  public async delete(accountId: AccountId, id: string): Promise<void> {
    this.records.delete(`${accountId}:${id}`);
  }

  public async query<T extends CloudRecord>(
    accountId: AccountId,
    recordType: CloudRecord['recordType']
  ): Promise<T[]> {
    return [...this.records.values()]
      .filter((record) => record.accountId === accountId && record.recordType === recordType)
      .map((record) => structuredClone(record) as T);
  }

  public async queryAll<T extends CloudRecord>(recordType: CloudRecord['recordType']): Promise<T[]> {
    return [...this.records.values()]
      .filter((record) => record.recordType === recordType)
      .map((record) => structuredClone(record) as T);
  }
}

function requiredEnv(name: string): string {
  const value = process.env[name];
  if (!value) throw new Error(`${name} is required`);
  return value;
}

function isStatus(error: unknown, status: number): boolean {
  return error instanceof Error && 'code' in error && (error as { code?: unknown }).code === status;
}
