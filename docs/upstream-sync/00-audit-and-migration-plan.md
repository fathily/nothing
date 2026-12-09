# NUX Launcher upstream sync audit and migration plan

## Scope

- Target baseline: `fathily/nothing` `main` at `3e508a86631a14223db02254b3509632865e9686`.
- Upstream reference: `IsraaDeveloper/nuxlabs` `main` at `3ac2328e923a1292f23aa575e6e83df1d45b8f6a` (`v1.1.6`; tag `v1.1.7` points to the same commit).
- Working branch: `feature/upstream-sync-v1.1.6`.
- This is a feature merge. The fork remains the baseline.

## Audit findings

The fork already includes upstream through the v1.1.4 line plus independent work. Upstream adds a large v1.1.5 change (`7cf4463`) and the v1.1.6 follow-up (`3ac2328`). The relevant upstream delta includes:

- JSON-backed `NuxLanguageManager` and `en-US`/`id-ID` assets.
- Announcement manager/dialog.
- Screen recording manager, configuration, service, and related resources/permissions.
- Offline Yggdrasil fixes, account/auth hardening, social/presence changes, mouse/device handling, and cursor centering.
- Broad UI migration to translated strings and in-game settings improvements.
- Settings migration and Java runtime permission fixes.

## Fork customizations that must remain

- Local `Guest` profile and its existing local feature entitlement behavior. It does not contact or bypass a third-party license server.
- Creator notice and fork attribution UI.
- Custom game resolution fields and launch path.
- Low-end auto-optimization values in `GameActivity`.
- Fork update fallback and fork release metadata.
- Environment-driven version/ABI build configuration.
- ARM64, ARM32, x86, and x86_64 native libraries and workflows.
- Off-main-thread serialized settings writes.
- Existing workflow set and release controls.

## Conflict policy

1. Never replace the target tree wholesale.
2. Compare the common ancestor, fork, and upstream implementations.
3. Keep unioned data-model fields with backward-compatible defaults.
4. Keep fork behavior where upstream would regress it, while adding upstream fixes around it.
5. Preserve account, instance, runtime, renderer, controls, and settings data.
6. Do not add secrets or dead private endpoints.
7. Do not create a public release from this branch.

## High-risk conflicts

- `GameActivity.kt`: fork in-game settings and low-end tuning versus upstream recording, cursor, exit, and presence changes.
- `MainActivity.kt`: fork Guest/notice versus upstream language, physical mouse, voice initialization.
- `LauncherSettings.kt`: fork resolution fields versus upstream physical mouse, VSync, recording, and newer AI defaults.
- `MobileGluesConfigManager.kt`: incompatible `customGLVersion` type and materially different performance defaults.
- `SettingsManager.kt`: async fork writes versus upstream one-time migrations.
- `NuxConfig.kt` / `UpdateManager.kt`: fork public fallback versus upstream optional API-key headers.
- `app/build.gradle.kts`: fork ABI/version environment variables versus upstream secret-backed BuildConfig fields.

## Migration checkpoints

1. **Checkpoint 0:** this audit and immutable branch baseline.
2. **Checkpoint 1:** import upstream-only source/resources and merge build/manifest scaffolding.
3. **Checkpoint 2:** merge models, settings, application/activity initialization, and network configuration.
4. **Checkpoint 3:** merge core account/auth/runtime/renderer/social/game changes.
5. **Checkpoint 4:** merge UI/i18n/recording changes and preserve fork screens/custom UI.
6. **Checkpoint 5:** run structural validation and `assembleDebug`; fix compile/resource regressions.
7. **Checkpoint 6:** run release builds for configured ABI targets and inspect APK signatures/content.
8. **Checkpoint 7:** report untestable device/backend scenarios honestly and open a review PR.

## Service revival constraints

- Server base URL, API key, AI keys, announcement URL, LiveKit URL, and token endpoint must be configurable and empty-safe.
- Public GitHub release checking remains a fallback.
- Unconfigured social, voice, announcement, upload, and entitlement services must fail closed without crashing local launcher features.
- Development entitlements, if retained, must remain local-build behavior and must not forge or bypass remote subscriptions.
- Microsoft and Ely.by authorization flows must use their supported endpoints and token rules.

## Build and test gates

- Verify source/resource presence and no unresolved merge markers.
- Run Gradle debug compilation before claiming implementation complete.
- Build release variants only after debug passes.
- Confirm APK files exist and can be inspected before reporting success.
- Device-only launch, game, renderer, controller, and upgrade tests are marked not run unless a compatible Android test environment is actually available.
