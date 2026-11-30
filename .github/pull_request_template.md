## Change and acceptance

- What user-visible behavior or invariant changes?
- Acceptance criteria:

## Code and test audit

- [ ] Read `docs/09-quality-review.md`; reviewed changed production and test code in context.
- [ ] Added or updated tests that would fail if the required behavior regressed.
- [ ] Covered relevant failure, retry/idempotency, data-integrity, concurrency, cancellation, migration, permission, and cleanup cases (or explained why not applicable).
- [ ] Tests use synthetic data, deterministic setup/cleanup, and meaningful assertions.
- [ ] Updated docs/schema/QA evidence where behavior or contracts changed.

## Verification evidence

- [ ] `.\scripts\check.ps1 --console=plain` (or `bash ./scripts/check.sh`) passed.
- [ ] `.\scripts\test-device.ps1 --console=plain` passed when Android/provider/Room/PDF/UI behavior changed.
- [ ] Release/physical-device gates run when applicable, or the remaining gap is recorded.

Commands, device/API/build variant, results, and unrun checks:

## Production and privacy

- [ ] No user documents, extracted text, private paths, credentials, or telemetry were added to fixtures/logs.
- [ ] Failure states preserve user data; no destructive fallback or unverified production-readiness claim.
- [ ] Known risks, release gates, and next actions are stated below.

Risks and follow-up:
