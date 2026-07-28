# Threat model

## Protected assets

Minecraft worlds, account/history metadata, identity links, refresh/access
tokens, SAS URLs, Azure data-plane authority, and local filesystem integrity.

## Primary threats and controls

| Threat | Control |
|---|---|
| Compromised renderer | sandbox, context isolation, no Node, opaque-ID IPC, dual Zod validation |
| Path traversal or malicious manifest | normalized relative paths, trusted root resolution, case-collision and symlink/special-file rejection |
| Active-world corruption | GEP/process activity gate plus two-sample filesystem stability check |
| Cross-account data access | `/accountId` partition, account-prefixed blobs, manifest membership checks, single-object SAS |
| Credential theft | system-browser PKCE, state/nonce, `safeStorage`, session-only fallback, no token logging |
| SAS replay/scope expansion | HTTPS-only, five-minute expiry, one blob, one method, user delegation, no account/container SAS |
| Concurrent overwrite | last-known base and optimistic head check; conflicts preserve both branches |
| Quota abuse | unique-byte reservation before grants, paged limits, request validation, telemetry/alerts |
| Destructive cleanup | seven-day logical trash, reference counts, zero-reference-only GC, 14-day Blob soft delete |
| Identity takeover | immutable provider subject, product account ID, authenticated explicit linking, never email auto-merge |

Residual risks requiring release work include native process inspection variance,
Overwolf API changes, signing/update-chain compromise, External ID policy
misconfiguration, abuse-rate tuning, and full Cosmos transactional/idempotency
validation under injected failures.
