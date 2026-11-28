<p align="center">
  <img src="docs/assets/aster-icon.png" width="88" alt="Aster Agent icon">
</p>

<h1 align="center">Aster Agent</h1>

<p align="center"><strong>A local-first Android AI agent with tools, approvals, and your own model.</strong></p>
<p align="center">本地优先的 Android AI Agent：工具调用需逐次审批，对话留在设备，模型由你配置。</p>

<p align="center">
  <a href="https://github.com/nancunda/aster-agent/releases/latest"><img src="https://img.shields.io/github/v/release/nancunda/aster-agent?display_name=tag&sort=semver" alt="Latest release"></a>
  <a href="https://github.com/nancunda/aster-agent/actions/workflows/ci.yml"><img src="https://github.com/nancunda/aster-agent/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache--2.0-blue" alt="Apache-2.0"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+">
</p>

Aster Agent is a native Android app built with Kotlin and Jetpack Compose. It connects
to any OpenAI-compatible endpoint, streams Markdown replies, and runs tools only after
you approve each call.

<p align="center">
  <img src="docs/assets/home.jpg" width="30%" alt="Conversation list">
  <img src="docs/assets/chat.jpg" width="30%" alt="New conversation">
  <img src="docs/assets/approval.jpg" width="30%" alt="Tool approval">
</p>
<p align="center"><sub>Home · New conversation · Tool approval</sub></p>

## Features

- **Bring your own model** — any HTTPS OpenAI-compatible endpoint, model and API key.
- **Approval-gated tools** — web search/fetch, workspace file tools, and an allow-listed
  command runner. Nothing runs before you tap Approve.
- **Local-first history** — conversations, tool results and reports live in a local Room
  database. Cloud backup and device transfer are disabled.
- **Streaming + Markdown** — live replies with bold, code blocks, headings and lists.
- **Built for real use** — rotation-safe streams, one-tap retry, readable long tool
  results, and a compact minimal UI.
- **No hidden key** — release builds contain no developer API key and no analytics.

## Install

1. Download the latest APK from [Releases](https://github.com/nancunda/aster-agent/releases/latest).
2. Install it on Android 8.0+ (allow installs from your browser/file manager if prompted).
3. Open **Settings → Model service**.
4. Enter an HTTPS Base URL, model name, and your API key, then save.

The key is encrypted with Android Keystore AES/GCM and sent only to the endpoint you
configure. Until a model is configured, chat shows a setup prompt and disables sending.
The AAB is provided for future Play uploads.

> v0.1.x is a BYOK release. There is no developer-hosted model backend.

## Tools

| Tool | Purpose |
|---|---|
| `search_web` | Web search via Bing HTML |
| `fetch_url` | Fetch a public HTTPS page as readable text |
| `get_current_time` | Device local time |
| `list_files` / `read_file` | Inspect files in the app workspace |
| `write_file` / `edit_file` | Create or edit workspace files |
| `run_command` | Allow-listed read-only commands, no shell |

File paths are confined to the app workspace. Every tool call is shown with its risk label
and arguments before approval.

## Build

Requirements: JDK 17, Android SDK platform 36, build-tools 36.0.0.

```bash
./gradlew check :app:assembleDebug
./gradlew :app:assembleRelease :app:bundleRelease
```

Dependency and toolchain versions are pinned in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml): Gradle 8.13 (wrapper SHA-256),
AGP 8.13.2, Kotlin 2.3.21, Compose BOM 2026.06.01. See
[reproducible builds](docs/reproducible-builds.md).

## Privacy and security

- Messages and the history needed for a reply are sent to the model endpoint **you**
  choose. Tool calls require explicit approval.
- Conversation data stays on the device; Android backup is disabled.
- No ads, analytics, or crash-reporting SDK.
- Read the [privacy policy](docs/privacy.md) and [security policy](SECURITY.md).

## Contributing

Issues and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) and
[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) first. Report vulnerabilities privately via
GitHub Security Advisories or the process in [SECURITY.md](SECURITY.md).

## License

[Apache License 2.0](LICENSE) · Copyright 2026 Aster Agent contributors
