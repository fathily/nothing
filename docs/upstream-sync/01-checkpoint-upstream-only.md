# Checkpoint 1: upstream-only foundation

Baseline branch: `feature/upstream-sync-v1.1.6`.
Upstream reference: `3ac2328e923a1292f23aa575e6e83df1d45b8f6a`.

This checkpoint intentionally adds only low-conflict foundation code:

- Physical mouse detection.
- JSON localization engine.
- Android 28+ display-cutout theme.
- Local-only examples for backend and AI configuration.

The language dictionaries and UI-wide `tr()` migration are handled as a separate checkpoint because they touch hundreds of strings. Screen recording, AI UI, announcements, and offline Yggdrasil are also staged separately because they require manifest, model, navigation, or launch-path integration.

Preservation checks:

- No native libraries changed; ARM64, ARM32, x86, and x86_64 remain present.
- No workflow changed.
- No entitlement or Guest behavior changed.
- No update endpoint changed.
- No main-branch file changed.
