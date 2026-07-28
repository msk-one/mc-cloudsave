# MC Cloud Save

Cross-platform Minecraft Java world history and cloud synchronization built on
Overwolf Electron and Azure.

The repository currently provides the development foundation: an offline guest
manager, Vanilla/CurseForge discovery, NBT metadata, immutable content-addressed
local snapshots, guarded sync, opaque-ID/Zod IPC, a user-delegation-SAS cloud
protocol, Azure Functions service, and Bicep infrastructure. Overwolf approval,
GEP/OIDC whitelisting, production identity configuration, signing credentials,
and clean-machine release QA remain external milestone-zero/release gates.

## Workspace

- `apps/overwolf-app` — Electron main, sandboxed preload, React renderer
- `packages/domain-core` — branded domain types, schemas, manifest/path safety
- `packages/world-discovery` — Vanilla and CurseForge discovery plus NBT parsing
- `packages/local-snapshots` — SHA-256 object store and immutable manifests
- `packages/cloud-client` — authenticated API and scoped Blob transfers
- `packages/sync-contracts` — shared HTTP protocol schemas
- `services/cloud-api` — TypeScript Azure Functions and Cosmos/Blob adapters
- `infra` — dev/staging/prod West US 2 Bicep

## Development

```sh
pnpm install
pnpm lint
pnpm typecheck
pnpm test:unit
pnpm build
pnpm --filter @mc-cloudsave/overwolf-app test:e2e
```

`pnpm dev` starts the renderer/main compilers. Run `pnpm start` in
`apps/overwolf-app` to use the pinned OW Electron 39.6.0 runtime.

## Packaging

```sh
pnpm --filter @mc-cloudsave/overwolf-app build:ow:win
pnpm --filter @mc-cloudsave/overwolf-app build:ow:mac
pnpm --filter @mc-cloudsave/overwolf-app build:ow:linux
```

Only the Windows package declares `gep`; macOS and Linux have no gaming or
overlay package. Builder and Electron are pinned to 26.9.0 and 39.6.0.

See [architecture](docs/ARCHITECTURE.md),
[protocol](docs/API_PROTOCOL.md), [threat model](docs/THREAT_MODEL.md), and
[milestone zero](docs/MILESTONE_ZERO.md).
