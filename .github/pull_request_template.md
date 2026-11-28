<!--
  Keep pull requests focused. Use "Closes #123" to link issues.
  Remove sections that do not apply, but do not delete the security checks.
-->

## Summary

<!-- What changed, why, and which user/developer problem it solves. -->

## Type of change

- [ ] Bug fix
- [ ] New feature
- [ ] Refactor / architecture
- [ ] Build / CI / release
- [ ] Documentation / repository standards
- [ ] Tests only

## Test plan and gates

<!-- Check what you ran and paste key output or a link to CI. -->

- [ ] `./gradlew check`
- [ ] `./gradlew buildHealth`
- [ ] `./gradlew :core:contract:apiCheck`
- [ ] `./gradlew :app:assertModuleGraph`
- [ ] `./gradlew :app:assembleDebug`
- [ ] Instrumentation tests (list modules/devices)
- [ ] Not run (explain why)

Commands/output:

```text

```

## UI evidence

<!-- Required for UI changes: light + dark screenshots, phone and tablet widths when relevant. -->

| Before | After |
|---|---|
|  |  |

## Security and secrets

- [ ] No `local.properties`, `keystore.properties`, signing files, or `.env` are included.
- [ ] No real API keys, GitHub tokens, AWS credentials, private keys, or user data are included.
- [ ] Logs, screenshots, and test fixtures are redacted.
- [ ] New/changed dependencies were checked for license compatibility and `THIRD_PARTY_NOTICES.md` was updated if needed.
- [ ] No secrets were added to GitHub Actions workflows.

## Release impact

<!-- Choose one and describe versioning, migration, rollout, or rollback notes. -->

- [ ] No user-visible or release impact
- [ ] User-visible change (update CHANGELOG `Unreleased`)
- [ ] API/contract change (`apiCheck` and migration notes)
- [ ] Release/signing/CI change (link `docs/github/repository-setup.md`)
- [ ] Breaking change (describe migration)

Notes:

## Related issues

<!-- e.g. Closes #123, Relates to #456 -->

## Reviewer checklist

- [ ] Scope is minimal and consistent with module boundaries.
- [ ] Tests cover the changed behavior and failure paths.
- [ ] CI is green and required checks are satisfied.
- [ ] Documentation and CHANGELOG are updated when needed.
