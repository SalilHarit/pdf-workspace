# AI use in PDF Workspace

PDF Workspace is built with AI-assisted development. OpenAI Codex helped draft and revise Kotlin and Compose code, write synthetic PDF fixtures and regression tests, investigate failures, and document design decisions. Examples include reader zoom and tile rendering, plus tab restoration after Android process death.

## How changes are checked

- [AGENTS.md](../AGENTS.md) records the project constraints for coding assistants and contributors. The [engineering charter](../GEMINI.md) describes the design and operational expectations.
- The [quality review procedure](09-quality-review.md) calls for reviewing changes, testing failure paths, and recording the evidence. The [QA tracker](QA.md) distinguishes local and emulator checks from release and physical-device measurements.
- Contributors are responsible for the code they submit. Verify generated code, dependency licenses, and test claims. Describe substantial AI assistance in a pull request when it helps reviewers understand or reproduce the change.

## What runs on the device

The Android app uses the platform PDF renderer, local storage, and Room. The shipped code uses no language model, AI API, or inference service. The app reads PDFs from the locations a user authorizes and keeps its workspace state on the device.

Development examples and test fixtures use synthetic documents. Keep personal PDFs, extracted text, credentials, and private logs out of issues, pull requests, and AI development tools.
