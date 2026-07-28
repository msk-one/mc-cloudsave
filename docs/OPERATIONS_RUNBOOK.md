# Operations runbook

## Local and cloud development

Use Node 22 and pnpm 9.15.4. Run the root lint, typecheck, unit test, build, and
release-checklist commands before packaging. The API can run with Azure
Functions Core Tools; copy `services/cloud-api/local.settings.example.json` to
`local.settings.json` and use development-only auth solely on an isolated
developer machine.

Provision Azure with `infra/{dev,staging,prod}.bicepparam`. Replace placeholder
External ID settings first and run both `az bicep build` and deployment
`what-if`. Production deploys must use OIDC federation, not stored Azure
credentials.

## Release path

1. Confirm Overwolf public proposal, Dev Mode, Minecraft GEP, package
   whitelisting, and OIDC registration.
2. Validate signed development builds on Windows x64, macOS Intel/Apple Silicon,
   and Linux x64.
3. Run the full QA checklist and two-device byte convergence tests.
4. Deploy API/infrastructure to staging and exercise cross-account denial,
   expired SAS/session, quota, trash, interrupted finalization, and cleanup.
5. Sign Windows, sign/notarize macOS, build Linux AppImage/deb, then promote
   from test to production channels.

## Incident priorities

- Suspected credential/SAS disclosure: revoke sessions, disable affected API
  route, preserve redacted audit telemetry, rotate app/provider configuration.
- Cross-account access: stop cloud transfers immediately and retain evidence.
- Restore/hash failure: never activate staging; retain current world and report
  the failing snapshot/object ID only.
- Elevated sync failures: pause automation but leave local guest management and
  snapshots available.
- Cleanup fault: disable the timer; product trash and Blob soft delete are
  intentionally conservative, so delayed cleanup is safer than broad deletion.

Logs must never include access/refresh tokens, SAS queries, absolute filesystem
paths, level data, or object content.
