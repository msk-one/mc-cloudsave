# Cloud sync protocol

All `/v1` routes require External ID authentication. Mutations use an
idempotency key in the production client (the session/finalize pair is the
primary idempotency boundary). IDs and payloads are validated with the schemas
in `packages/sync-contracts`.

## Push

1. `POST /v1/sync/sessions` with device, world, last-known base, and manifest.
2. A stale base returns `conflict` before any upload grant.
3. The API reserves quota and returns unique missing hashes.
4. `POST /v1/sync/sessions/{id}/upload-grants`, at most 256 hashes per page.
5. Client PUTs directly to five-minute single-object user-delegation SAS URLs.
6. `POST /v1/sync/sessions/{id}/finalize`.
7. Finalize verifies blob presence/size and re-checks the world head before
   activating the immutable snapshot.

Object writes use create-only semantics. Every read/download is checked against
the authenticated snapshot manifest, and every downloaded byte must be hashed
before staging activation.

## History and trash

- `GET /v1/worlds/{worldId}/snapshots`
- `POST /v1/snapshots/{snapshotId}/download-grants`
- `DELETE /v1/snapshots/{snapshotId}`
- `POST /v1/trash/{snapshotId}/restore`

Deletion decrements active references immediately and schedules purge after
seven days. The daily timer deletes only zero-reference objects after expiry.

## Errors

Errors have `code`, `message`, `correlationId`, and optional non-secret details.
Important codes include `invalid_request`, `quota_exceeded`, `sync_conflict`,
`missing_object`, `object_not_allowed`, `not_found`, and `unauthorized`.
