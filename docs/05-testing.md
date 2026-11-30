# Verification and acceptance
All targets are proposed, not achieved. Establish baseline on a named physical midrange device, record OS, refresh rate, RAM, thermal state, corpus and build type. Use release-like benchmark builds; debug timing is not representative. Report sample count, p50/p95/p99 where meaningful, failures and cold/warm cache separately.

| Gate | Target / validation |
|---|---|
| Startup | Cold launch p95 <= 1 s for ordinary baseline; no synchronous library scan |
| Open | Local ordinary PDF first visible page p95 <= 500 ms; complex fixture <= 2 s aspirational |
| Scroll | At 60 Hz frame budget 16.67 ms; jank <1% aspirational; report actual frame distributions |
| Zoom | Immediate low-res transform; refinement p95 <=250 ms on ordinary pages |
| Memory | Adaptive bitmap cache 32–128 MiB starting range; bounded total PSS, no growth across repeated opens |
| Search | Indexed typical query p95 <=300 ms, exclude initial indexing |
| Annotation | Input feedback p95 <=50 ms; no lost committed edits |
| Restore | Explorer anchor, selections, review and tabs restored after process death; no silent state loss |
| Integrity | Zero lost source files or silent overwrites in fault injection suite; verify source and destination bytes/checksums on success, corruption, commit failure, concurrent source/destination mutation, simulated cross-filesystem fallback, and same-destination commit races |
| Idempotency | Repeating identical folder reconciliation preserves document UUID/content version and does not add duplicate locations; retrying a conflicting staged move preserves both files and returns the same conflict |
| Offline | Core flows work in airplane mode; no required network requests |
| UX | Open recent <=2 actions; open location <=2; return from jump <=1; bulk destination <=3 excluding conflicts |

## Test layers
Unit: frecency clock, ID semantics, candidate matching, cache eviction, state reducers, job transitions, retries, journal recovery, conflict naming, progress, cancellation. Room instrumentation: migrations, FTS, constraints and transactions. Provider integration: fake DocumentsProvider plus real SAF, revoked grants, unsupported move/rename/delete, nonseekable descriptors, external modification. Compose UI: back, tab switch, duplicate names, selection persistence, review state, screen rotation, accessibility. Device: process death, force-stop/relaunch, reboot, low disk, low RAM, background restrictions, external intents. Benchmark: startup, scroll, zoom, opening, search, multi-tab, transfer throughput and concurrent OCR/render. Native: malformed/encrypted PDFs, huge page sizes, CJK/Indic fonts, images, mixed orientation; fuzz engine boundary where practical.

## Fixture matrix
Synthetic text PDFs 1/100/10,000 pages; image-heavy 80/500 MB, optional 1 GB stress fixture; high-resolution drawings; two-column papers; scanned pages; forms, annotations, encryption; corrupt/truncated inputs; identical bytes under different names; same names different content; near-identical contracts differing in one amount; inserted pages, annotated revisions; 1k/10k file metadata datasets. Generate on demand, keep large binaries out of Git. Use licensed public fixtures only with attribution and explicit provenance.

## Critical end-to-end scenarios
T01 Open ten same-name PDFs across folders; preview from middle, review three, return and restart; order, current item and shortlist persist (R11–13).
T02 Select 500 across roots, create destination, resolve name collisions, interrupt at each journal phase, recover; verify bytes and no unintended deletion (R09–10,29).
T03 Start OCR/index, open external PDF, switch tabs, background, kill process; restore selection/draft and resume eligible checkpoints (R06–08,22).
T04 Open 50 logical tabs; ensure inactive handles released and memory bounded (R02–03,06).
T05 Force-close during save, full disk, revoke permission, external source change; original safe and draft recoverable (R19–20,29–30).
T06 Search across PDFs, open result, navigate link, return to original position and result anchor (R05,07,16).
T07 Private mode, clear history, inspect logs and network; no new tracked activity for opted-out scope (R28).
T08 Compare same-name unrelated/near-identical files; no automatic deletion; clear uncertainty (R11,14–15).

## CI gates
Use the mandatory [quality audit, test-design, and review procedure](./09-quality-review.md) before implementing or reviewing tests. It maps correctness, failure safety, reliability, idempotency, migration, and production-readiness risks to this test strategy and records current project gaps.

### Local gates

1. `.\scripts\doctor.ps1` verifies JDK, Android SDK/ADB, and the Gradle wrapper. On Linux/macOS, use `./scripts/doctor.sh`.
2. `.\scripts\check.ps1` runs the debug app build, JVM unit tests for all eight modules, and Android lint for every module. On Linux/macOS/CI, use `bash ./scripts/check.sh`. Extra arguments are passed through to Gradle.
3. Start one online emulator or device, then run `.\scripts\test-device.ps1`; on Linux/macOS/CI, run `bash ./scripts/test-device.sh`. This executes app, database, PDF renderer, and workspace instrumentation suites. The script fails clearly if no online device is available.
4. On Windows, run `.\scripts\test-provider-process-death.ps1` for the external-provider lifecycle case. It uses only the synthetic test PDF/provider, kills the app from the host while backgrounded, verifies page/zoom restoration from Recents, and cleans up fixture grants and UI dumps. It is intentionally separate from CI instrumentation because it requires host-driven system UI interaction.
5. Install the debug APK with `gradlew.bat :app:installDebug` on a dedicated test device, then run `python scripts/test-workspace-process-death.py` with Python 3.9 or later and ADB on PATH. The script starts a fresh task, opens 50 synthetic PDFs, closes two tabs, and confirms the original process exits before reopening the same task. It checks the resulting tab order and restores two independent page and zoom positions. The script removes its temporary PDFs and device UI dump.

### Pull request / push CI

`.github/workflows/android-ci.yml` runs two independent required jobs on pushes to `main`/`develop`, pull requests targeting either branch, and manual dispatch:

- **Static and unit:** JDK 21, app debug assembly, every module's JVM tests, and every module's Android lint. Uploads the debug APK plus test and lint reports.
- **Instrumentation:** boots a Google APIs x86_64 API 35 emulator and runs database, PDF renderer, and workspace connected tests. Uploads instrumentation reports even when the tests fail.

Third-party GitHub Actions are pinned to reviewed commit SHAs; workflow permissions are read-only and jobs have time limits. A green hosted emulator run does not replace physical-device performance measurements or provider-specific SAF verification.

### Release / physical-device gate

Before release or performance claims, run the critical T01–T08 flows that are implemented, verify migration and integrity behavior on supported Android versions, and capture release-like startup/open/scroll/zoom/PSS evidence on a named physical device. Record the device, OS, sample count, corpus, build type, thermal state, and p50/p95/p99 as applicable. Preserve reports as CI artifacts; failures block promotion. Do not substitute mocks or emulator timing for actual physical-device measurements.
