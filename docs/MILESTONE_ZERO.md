# Milestone zero: approvals and feasibility

These items cannot be completed by repository code:

- Submit and receive approval for a public Overwolf app proposal. A
  private/background-only app is not an approved release model.
- Obtain OW Electron Dev Mode and package whitelisting.
- Register Minecraft GEP access and validate `game_info` (`game_dir`,
  `world_id`) plus `game-exit`.
- Register Overwolf OIDC through DevRel, then configure it as an External ID
  provider with explicit authenticated account linking.
- Create the External ID tenant/app, passwordless email one-time-code flow,
  loopback redirect URIs, and product `accountId` claim mapping.
- Supply Windows code-signing and Apple Developer/notarization credentials.
- Prove signed development builds and secure credential behavior on clean
  Windows, macOS Intel/Apple Silicon, and Linux machines.

Approval evidence, package IDs, tenant IDs, signing identities, and operator
contacts should be recorded in the private release system, never committed.
