# Architecture

## Trust boundaries

The renderer is untrusted. It has no Node integration and receives only
installation, world, snapshot, account, and operation IDs. Directory selection,
path resolution, scanning, restore, shell access, credentials, and network
transfers stay in the main process. Preload and main independently validate
every request and response with shared Zod schemas.

The cloud API trusts only Microsoft Entra External ID claims supplied through
App Service Authentication. It partitions every record by product-owned
`accountId`. Provider subjects are identities attached through External ID;
email equality is never an account-linking signal.

## Desktop services

- `InstallationProvider`: Vanilla and CurseForge defaults/custom roots
- `WorldCatalog`: renderer-safe IDs mapped to main-process paths
- `GameSessionMonitor`: Windows GEP plus Java `--gameDir` portable fallback
- `LocalStateStore`: atomic world preferences and last-known cloud heads
- `LocalSnapshotRepository`: immutable manifests and SHA-256 objects
- `CredentialStore`: Electron `safeStorage`, session fallback with warning
- `CloudSyncClient`: Entra-protected API plus direct scoped Blob transfers
- `SyncCoordinator`: stability gate, snapshot, base-aware push, progress/cancel

World scanning excludes lock/temporary/OS/app-transfer files and rejects
symlinks, traversal, special files, and cross-platform case collisions. Restore
is staged, hash-backed, validates `level.dat`, writes a fresh stable marker, and
atomically renames into place.

## Cloud data

Cosmos DB is serverless and partitioned by `/accountId`. Records include
accounts, auth identities, devices, worlds, snapshots, object reference counts,
sync sessions, conflicts, entitlements, quota, and trash. No device filesystem
path is sent to or stored by the service.

Blob names are:

- `accounts/{accountId}/objects/{sha256}`
- `accounts/{accountId}/manifests/{snapshotId}.json`

The container is non-public, account Shared Key is disabled, and Functions use
managed identity. Clients receive five-minute HTTPS-only user-delegation SAS
grants for one object and one method. Unique active objects count against the
2 GiB beta quota. Trash leaves quota immediately, lasts seven days, and Azure
soft delete adds a 14-day operator recovery layer.

## Sync state

```mermaid
flowchart LR
  A["Closed + stable world"] --> B["Deterministic local manifest"]
  B --> C["Create session with known base"]
  C -->|same head| D["Reserve quota + missing hashes"]
  C -->|divergent head| X["Visible conflict; preserve both"]
  D --> E["Paged single-object SAS uploads"]
  E --> F["Verify objects, size, manifest, base"]
  F --> G["Activate immutable snapshot and head"]
```

No automatic operation may scan, snapshot, or replace an active/unstable world.
Historical and cloud restores are copies by default.
