# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project intends to follow [Semantic Versioning](https://semver.org/).
Before `1.0.0`, minor versions may include breaking changes and patch versions
may include smaller behavior changes.

## [0.1.1] - 2026-11-28

### Changed

- Replaced the orbital avatar artwork with the flat Spark Cut mark
  (graphite disc, cream spark, rose dot).
- Replaced the adaptive app icon and monochrome icon with the same minimal mark.
- Simplified the first-run illustration; no orbit, sparkles or floating bubbles.
- Rewrote the README for users and contributors, with real screenshots and a
  concise install/BYOK guide.
- Pinned the Gradle wrapper checksum, CI runner and GitHub Action commits; added
  reproducible-build documentation.

## [0.1.0] - 2026-11-28

### Added

- Repository standards: Apache-2.0 license, NOTICE, third-party notices,
  contribution guide, code of conduct, security policy, issue/PR templates,
  CODEOWNERS, Dependabot, and repository setup documentation.
- GitHub Actions CI workflow running the Gradle quality gates, dependency
  analysis, API check, module-graph assertion, and debug build.
- Versioned Git hooks for secret/file checks, Conventional Commits, and
  pre-push Gradle gates, plus PowerShell and shell installers.
- EditorConfig and expanded Git attributes for consistent line endings.
- Tool suite: `search_web` (Bing HTML), `fetch_url` (HTTPS/SSRF guard),
  sandboxed `list_files`/`read_file`/`write_file`/`edit_file`, and
  allow-listed `run_command` with timeout/output limits.
- Tool risk labels in the approval card (network, workspace read/write,
  command execution).
- Expandable, copyable long tool results with 48dp actions.
- Dynamic system prompt with current date/timezone, user-language policy,
  tool-use guidance, and safety boundaries.
- Redrawn Agent avatar with orbit, visor, highlights, and size-aware detail.
- 36 tool unit tests and live device verification for Bing search and URL fetch.
- Search result reranking by domain/token, with an explicit warning when an "official"
  query has no exact brand domain.
- Real user journey tests for web search, file write/read, command execution,
  tool denial, and Chinese chat.
- One-tap retry of a failed reply without duplicating the user message.
- Session retention across configuration changes via `AgentViewModel`; active
  streaming and queued tool approvals survive rotation.
- Transient LLM stream retry (HTTP 408/429/5xx and network errors) before any
  chunk is emitted.
- Bounded prompt history (96k characters) with oversized tool payload clipping
  on the transport copy only.
- Real multi-step visual journey covering search, workspace write, read-back,
  and screenshot evidence.
- Compose UI test for the retry action and instrumentation coverage proving the
  same ViewModel/ChatController survive activity recreation.
- Assistant Markdown rendering for bold, italic, inline code, fenced code blocks,
  headings, and bullet lists.
- Real rotation-during-streaming journey coverage.
- Bring-your-own-model configuration: any OpenAI-compatible HTTPS endpoint,
  model, and API key can be entered in Settings; the key is encrypted with
  Android Keystore AES/GCM and never enters build artifacts.
- Unconfigured-model guidance in the chat empty state and composer.
- `v0.1.0` release identity: `io.github.nancunda.asteragent`, versionCode 1,
  versionName 0.1.0, in-app privacy policy and GitHub-hosted policy.
- Modular monolith with hexagonal boundaries; Room schema v3 with v1 → v2 → v3
  migrations.
- Architecture and quality gates: module graph assertion, Konsist, ArchUnit,
  binary compatibility validation, detekt, ktlint, dependency-analysis, Android
  Lint, and a local CI summary script.
- JVM unit tests, Compose UI instrumentation, Room/migration instrumentation,
  fake-driven app navigation tests, and opt-in real-API instrumentation.

### Changed

- README now links CI, license, contribution, security, and hook setup.
- UI: conversation search, 48dp touch targets, adaptive 720/840dp content
  width, edge-to-edge system bars, IME-safe chat composer, TalkBack live
  regions, and stronger small-text contrast.
- Sending or reaching a tool approval now dismisses the composer focus and hides
  the IME so the conversation and approval card get the full screen.
- The system prompt requires every requested tool step and forbids claiming a
  file was read/verified unless a `read_file` result exists.

### Fixed

- Reports page no longer renders a black lower half inside `AnimatedContent`.
- Chat composer no longer disappears behind the soft keyboard after search.
- Empty legacy conversations are filtered from the hub.
- Recent conversation timestamps show "Just now" instead of "0 minutes ago".

### Security

- Release builds force `LLM_API_KEY=""`; the APK/AAB contains no developer LLM
  key and does not read `local.properties`.
- User-entered BYOK keys are encrypted at rest with Android Keystore AES/GCM and
  sent only to the configured HTTPS endpoint.
- `local.properties`, `keystore.properties`, and signing material are excluded
  from version control; Android backup and cleartext traffic are disabled.
- R8/shrink, conditional signing, `bundleRelease`, and release lint run in CI.
