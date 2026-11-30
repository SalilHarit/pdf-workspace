# Operations, automation and release
## Initial automation
`scripts/doctor.sh` and `.ps1` inventory prerequisites. `scripts/check.sh` and `.ps1` build the app, run JVM unit tests in every module, and run Android lint in every module. `scripts/test-device.sh` and `.ps1` require an online device and execute database, PDF, and workspace instrumentation suites.

`.github/workflows/android-ci.yml` provides push, pull-request, and manual CI with separate all-module static/unit and API 35 emulator instrumentation jobs. It uploads APK/test/lint reports, uses read-only repository permissions, applies timeouts, and pins external actions to reviewed commit SHAs. Review action updates and wrapper integrity when changing toolchains. Physical benchmark results remain a separately recorded release gate; emulator timing is not performance evidence. Never run destructive cleanup against user storage.

Configure repository branch protection to require both `static-and-unit` and `instrumentation`; workflow YAML cannot enforce branch protection itself. A passing API 35 emulator job is not a substitute for supported-version matrix coverage or physical-device performance evidence.

## Local diagnostics
Use bounded event buffers and aggregated latency histograms; local opt-in detailed traces. Sample PSS/CPU at low frequency in dev mode, track jank via platform APIs. Retain aggregate metrics 30 days and detailed diagnostics 7 days by default (configurable). Usage history retained until user clears or sets retention. Report open counts, active duration, pages visited, frequent folders, transfer bytes and failures. Track task duration and repeated inspections as proxies, not proof of frustration. Export sanitized JSON/CSV with explicit user action; no document text, paths or identifiers by default. Clear metrics/history/index separately; private mode disables new usage recording within selected scope.

## Release checklist
Verify signed release APK on physical device; signing keys outside repository with secure backup; no debug permissions or remote analytics; check merged manifest, backup rules (exclude private DB/drafts unless explicitly approved), dependencies/SBOM/licenses, native ABIs, app startup, install/update and migration, offline operation, integrity tests and benchmark report. Document limitations and supported Android versions. Sideload first; app store distribution is separate scope and broad storage permission requires policy review. Use semantic versioning and monotonically increasing versionCode. No automatic release publication.
