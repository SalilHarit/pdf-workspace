# Phase 0 — environment and automation
## Developer workstation
Windows 10/11 or Linux/macOS; Android Studio stable, Android SDK, platform-tools (adb), Git, JDK supported by selected AGP (prefer Android Studio bundled JDK), emulator or physical Android device. Windows: enable virtualization and use PowerShell; Git Bash optional. Install NDK/CMake only once a native backend spike requires them. Avoid global Gradle; use committed Gradle wrapper.

## Bootstrap sequence
1. Inventory `git --version`, `java -version`, `adb version`, SDK path and `adb devices -l`; run scripts/doctor.ps1 or doctor.sh. Record OS, JDK, Gradle, AGP, Kotlin, Compose compiler/BOM, Room/KSP and SDK versions in docs/STATUS.md.
2. Verify compatible versions against developer.android.com/build/releases/gradle-plugin, developer.android.com/jetpack/androidx/releases/compose-kotlin and official Kotlin/KSP documentation. Do not assume a future version exists. Choose compile/target SDK supported by toolchain; proposed minSdk 26 subject to device need. Gate API 35+ PDF capabilities at runtime.
3. Create an Android Studio Empty Activity Compose project, namespace `org.codeforgelabs.pdfworkspace` (provisional). Kotlin DSL, version catalog, Gradle wrapper. Commit wrapper scripts, properties and JAR; configure distribution SHA-256 after verification. Keep SDK paths local. Add `.gitignore` for local.properties, .gradle, build, IDE local state, keystores.
4. Start with :app, :core:model, :core:database, :core:filesystem, :core:pdf, :core:jobs, :core:observability and :feature:workspace; split further only when a real boundary emerges. Establish unit tests and lint; integrate ktlint/detekt with compatible pinned versions and extend check scripts/CI accordingly.
5. Build debug APK; install on emulator/device; confirm cold launch and offline mode. Add a minimal test for navigation and a Room migration test harness. Make baseline fixtures synthetically generated, not user files.
6. Set up CI, verify it on an actual runner. Add device/instrumentation and benchmark lanes separately from fast PR checks. Document reproducible commands. Create first ADR for engine choice after a spike, not before.

## Required initial spike
Compare framework PdfRenderer on minimum and modern API devices with a PDFium-backed candidate. Test page render, zoom clipping, text extraction, annotations, save support, encrypted documents, malformed inputs, memory and licensing. Record capability matrix; use one primary backend for MVP. If write support absent, ship viewer first; do not fake editing. MuPDF AGPL/commercial licensing requires deliberate decision before redistribution. Confirm all native dependencies, ABIs and 16 KB page-size compatibility where applicable.

## Commands
`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` (Windows: `gradlew.bat`). `./gradlew :app:connectedDebugAndroidTest` with device. `adb install -r app/build/outputs/apk/debug/app-debug.apk` after verifying actual output path. Do not enable broad file permission by default.

## Exit gate
Clean clone builds, unit tests and lint run, emulator launch verified, CI configured, versions recorded, no feature work started without engine/storage decisions. Device-dependent checks may be blocked but must be reported as such.
