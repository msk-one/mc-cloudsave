# Overwolf and cross-platform QA

## Runtime/package

- [ ] OW Electron 39.6.0 and builder 26.9.0 are the approved tested pins.
- [ ] Windows x64 artifact declares `gep` and no `overlay`.
- [ ] macOS universal and Linux x64 artifacts declare no gaming package.
- [ ] Windows signed installer, macOS signing/notarization, Linux AppImage/deb.
- [ ] Clean install, update, rollback channel, login start, and tray behavior.

## Discovery and sessions

- [ ] Vanilla defaults and user-selected roots on all platforms.
- [ ] CurseForge defaults/custom roots and project/file/modloader identity.
- [ ] NBT name, version, last played, game mode, and hardcore metadata.
- [ ] GEP available/unavailable/unsupported on Windows.
- [ ] Portable Java `--gameDir` detection on all platforms.
- [ ] Active or unstable worlds cannot snapshot, sync, duplicate, or restore.

## Local manager and security

- [ ] Guest mode works with network disabled.
- [ ] Duplicate, snapshot, pin, delete, cap, and restore-as-copy.
- [ ] Renderer has no Node, arbitrary path, shell, token, or network authority.
- [ ] CSP, navigation/window, and permission denial remain effective.
- [ ] Symlink, traversal, case collision, special file, and mutable-scan tests.

## Cloud acceptance

- [ ] First upload and second-device byte-for-byte download.
- [ ] Unchanged sync transfers zero objects; one region change transfers one.
- [ ] Interrupted/offline sessions resume without corrupt activation.
- [ ] Concurrent branches produce a visible preserve-both conflict.
- [ ] 2 GiB quota pauses uploads without pruning history.
- [ ] Seven-day trash restore/expiry and 14-day operator recovery.
- [ ] Cross-account object, manifest, snapshot, and grant requests return denial.
- [ ] No secrets, SAS queries, filesystem paths, or level data in logs.
