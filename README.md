# Aster Agent

[![CI](https://github.com/nancunda/aster-agent/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/nancunda/aster-agent/actions/workflows/ci.yml)
[![License: Apache-2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Android 26+](https://img.shields.io/badge/Android-26%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)

Android 智能体应用：**App 内逻辑微服务 + 六边形架构**，手机端运行，LLM 通过云端 API 接入。

快速入口：[模块结构](#2-模块) · [构建与门禁](#4-构建与门禁) · [测试](#6-实机测试) ·
[贡献指南](CONTRIBUTING.md) · [安全策略](SECURITY.md) · [行为准则](CODE_OF_CONDUCT.md) ·
[仓库配置](docs/github/repository-setup.md) · [许可证](#11-许可证)

当前已跑通：真实 LLM 多轮流式调用、标准 tool loop（审批 → 执行 → tool result 回传 → 继续生成）、多会话与三级导航、Room 持久化与迁移、发布硬化（R8/签名条件配置/AAB）、隐私同意与 AI 回复举报、精致 Compose UI、架构门禁、实机 instrumentation。

## 1. 当前能力

- `:feature:chat:ui`：Compose 界面（会话列表、Chat、Settings、Privacy、About、Reports 多级导航；首页搜索、48dp 触控目标、720dp/840dp 响应式内容宽度、edge-to-edge、主题、空状态、气泡、流式光标、审批卡片、消息复制/举报、清空会话、隐私同意、举报历史、滚动 FAB、深色模式、中文资源）。
- `:feature:chat:api`：`ChatFeature`/`ChatUiState`、`ConversationListFeature`、`ChatFeatureProvider`，作为导航和 UI 的契约边界。
- `:feature:chat:fake`：上层 fake（`FakeChatFeature`/`FakeChatFeatureProvider`/`FakeConversationListFeature`），让 `AgentApp` 完全脱离 Room/网络做导航与交互测试。
- `:feature:chat:impl`：`ChatController` + `ConversationListController`；前者管理会话级流式任务、工具审批队列、最大 4 步工具循环、会话恢复与错误状态，后者观察会话列表并处理删除。
- `:core:application`：`SendMessageUseCase`、`ExecuteToolUseCase`、`ConversationTitle`、`LlmGateway`/`ConversationRepository`/`ToolRegistryPort`。
- `:adapter:llm-http`：OpenAI-compatible HTTP/SSE，支持多轮 messages、tools、流式 tool_calls 聚合、错误状态映射。
- `:adapter:storage-room`：Room 2.8.5 会话/消息持久化，schema v3；v1 → v2（tool 元数据）、v2 → v3（`title`/`updatedAt`/`preview`）迁移。
- `:feature:tools:impl`：`DefaultToolRegistry` + 8 个工具——`get_current_time`、`search_web`（Bing HTML）、`fetch_url`（HTTPS/SSRF 防护）、`list_files`、`read_file`、`write_file`、`edit_file`、`run_command`（命令白名单、无 shell、10s/16KB 限制）；全部走审批与参数上限。
- `:app`：唯一组合根；`AgentApp` 管理 Level 0 会话列表、Level 1 Chat/Settings、Level 2 Privacy/About/Reports 与 Model service；控制器与 adapter 只在 `AgentViewModel` 装配，`ControllerChatFeatureProvider` 按会话缓存 `ChatFeature`。debug 可读本地 Key；release 不含任何 Key，使用用户自带的加密 BYOK 配置。
- 发布工程：adaptive icon、DayNight 主题、R8/shrink、条件签名、`bundleRelease`、备份/明文/网络安全策略。
- 架构门禁：模块图、Konsist、ArchUnit、BCV、detekt、ktlint、dependency-analysis、本地 CI。

## 2. 模块

```text
:app
:core:domain
:core:contract
:core:application
:observability:api
:observability:impl-noop
:feature:chat:api
:feature:chat:impl
:feature:chat:fake
:feature:chat:ui
:feature:tools:api
:feature:tools:impl
:adapter:llm-fake
:adapter:llm-http
:adapter:storage-memory
:adapter:storage-room
:architecture-tests
```

`:feature:chat:api` 承载 `ChatFeature`/`ConversationListFeature`/`ChatFeatureProvider` 契约；UI 只依赖 api/domain，`:app` 是唯一组合根。依赖规则见 `docs/architecture/module-map.md`，多级导航见 `docs/architecture/navigation.md`。

## 3. 本地配置（不提交）

`local.properties` 已被 `.gitignore` 忽略：

```properties
sdk.dir=D\:\\Android\\Sdk
llm.baseUrl=https://api.siliconflow.cn/v1
llm.apiKey=<local key>
llm.model=XingChenAGI/Xing4.1-Preview
```

- Debug：`llm.baseUrl` 为空时回退 `FakeLlmGateway`；有 Key 时直连 provider。
- Release：`BuildConfig.LLM_API_KEY` 恒为空，不包含任何真实 Key，也不读取 `local.properties` 的 Key。默认 Base URL 为空；首次使用在 **Settings → Model service** 填写 OpenAI 兼容端点、模型和 API Key。用户 Key 使用 Android Keystore AES/GCM 加密保存在本机，只会发送到该端点。
- 未配置模型时，Chat 会显示配置引导并禁用发送，不会产生 `LLM is not configured` 的延迟错误。
- 仓库不包含真实 Key；`keystore.properties`、`*.jks`、`*.keystore` 已忽略。发布签名材料在仓库外备份。

## 4. 构建与门禁

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME='D:\Android\Sdk'

.\gradlew.bat :app:assembleDebug
.\gradlew.bat check
.\gradlew.bat buildHealth
.\gradlew.bat :core:contract:apiCheck
.\gradlew.bat :app:assertModuleGraph
```

本地 CI：

```powershell
.\tools\dev\ci-check.ps1 -RepoRoot (Get-Location).Path -MaxWorkers 2
```

报告：`build/gate-reports/summary.md`。

### 提交钩子（推荐）

```powershell
# Windows PowerShell
.\tools\dev\install-hooks.ps1
```

```bash
# Linux / macOS / Git Bash
./tools/dev/install-hooks.sh
```

安装后设置 `core.hooksPath=.githooks`：

- `pre-commit`：拒绝暂存 `local.properties`、`keystore.properties`、`*.jks`、
  `*.keystore`、`*.p12`、`.env`，并扫描暂存 diff 中的 GitHub token、长 `sk-` Key、
  AWS `AKIA`、私钥块等。
- `commit-msg`：强制 Conventional Commits；允许 `merge:`、`fixup!`、`squash!`。
- `pre-push`：运行 `check`、`buildHealth`、`:core:contract:apiCheck`、
  `:app:assertModuleGraph`；可用 `SKIP_GRADLE_HOOK=1 git push` 临时跳过。

详见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 5. Release 构建

```powershell
# unsigned（无 keystore.properties 时）
.\gradlew.bat :app:assembleRelease :app:bundleRelease

# v0.1.0 签名构建
.\gradlew.bat :app:assembleRelease :app:bundleRelease -PversionCode=1 -PversionName=0.1.0
```

- 产物：`app/build/outputs/apk/release/`、`app/build/outputs/bundle/release/`。
- 签名：存在根目录 `keystore.properties`（或 `AGENT_KEYSTORE_*` 环境变量）时启用 v2/v3；缺失时产出 unsigned 包，字段不完整会直接失败。
- 详细步骤：`docs/release/signing.md`、`docs/release/checklist.md`、`docs/release/security.md`。
- v0.1.0：`applicationId = io.github.nancunda.asteragent`，`versionCode=1`，`versionName=0.1.0`，品牌名 `Aster Agent`。
- 公开 release 不内置 API Key；首次启动后在 **Settings → Model service** 配置 OpenAI 兼容的 HTTPS endpoint、model 和 API key。Key 使用 Android Keystore 加密保存在本机。
- 隐私政策：`docs/privacy.md`（应用内链接到 GitHub 托管页面）。

### 5.1 安装 v0.1.0

- 下载：<https://github.com/nancunda/aster-agent/releases/tag/v0.1.0> 中的 `aster-agent-v0.1.0.apk`。
- 支持 Android 8.0（API 26）及以上；首次安装需允许浏览器/文件管理器“安装未知应用”。
- 打开后同意隐私提示 → **Settings → Model service** → 填写 HTTPS Base URL、Model、API Key → Save。
- 公开 APK 不含开发者 Key；Key 只保存在本机，不进入 APK/AAB 或 GitHub Release。
- v0.1.0 为 BYOK 首版，未提供开发者托管的后端；请使用你信任的 OpenAI 兼容服务。


## 6. 实机测试

```powershell
$env:ANDROID_SERIAL='<device serial>'

# Compose UI（43 个）
.\gradlew.bat :feature:chat:ui:connectedDebugAndroidTest

# Room + 迁移（11 个：2 个迁移 + 9 个仓储）
.\gradlew.bat :adapter:storage-room:connectedDebugAndroidTest

# app instrumentation（26 个：1 个 smoke + 5 个多级导航 + 6 个 fake 驱动 + 4 个 BYOK 加密存储 + 6 个真实用户旅程 + 1 个真实多步可视化 + 2 个真实 API + 1 个 ViewModel 保留；9 个真实用例默认跳过）
.\gradlew.bat :app:connectedDebugAndroidTest

# 工具单测（36 个）
.\gradlew.bat :feature:tools:impl:test

# 只跑真实 API / 完整 tool loop
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealChatInstrumentedTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"

# 真实用户旅程（搜索 / 文件 / 命令 / 拒绝 / 中文 / 旋转中断恢复）
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealAgentJourneyTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"

# 真实多步可视化（搜索 → 抓取 → 写文件 → 读回，截图到 Pictures/aster-evidence）
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealAgentVisualJourneyTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"
```

真实 API 测试覆盖：

- 从会话列表新建会话 → 普通消息 → 流式回复 → Room 持久化。
- “What time is it? Use get_current_time.” → 审批 → 工具执行 → tool result 回传 → 第二次生成最终回答。
- 搜索、文件写读、命令执行、拒绝审批、中文对话，以及流式生成中 Activity 重建后继续完成。
- 多步任务（search_web + fetch_url + write_file + read_file）与真实截图。
- 模型服务 503/超时等瞬时失败的首块前重试，以及失败后不重复用户消息的一键重试。
- 首次启动隐私同意。

多级导航 instrumentation（`AppNavigationInstrumentedTest`）覆盖：

- 首页入口与隐私同意；
- Settings → Privacy → 托管政策（拦截 ACTION_VIEW）→ About → 返回；
- New conversation → Chat → 返回首页；
- 从测试自有 Room 连接写入会话后，列表显示、删除确认、条目消失；
- 清空全部会话后 Home 空状态。

`AgentAppFakeTest` 用 `:feature:chat:fake` 直接渲染 `AgentApp`，不启动 `MainActivity`、不碰 Room/网络，覆盖首页/会话/搜索入口、Settings/Privacy/About/Reports、清空与隐私同意。

证据：`docs/spikes/real-device.md`、`docs/spikes/tool-calling.md`。

## 7. 架构与文档

- `docs/adr/0001-architecture.md`：模块化单体 + 六边形。
- `docs/adr/0002-build-baseline.md`：AGP 8.13 基线；AGP 9 迁移候选。
- `docs/adr/0003-initial-tech-choices.md`：初始技术选择。
- `docs/adr/0004-real-llm-and-storage.md`：真实 LLM/Room/Compose 集成。
- `docs/adr/0005-multi-turn-and-tools.md`：多轮/工具调用/审批。
- `docs/architecture/tool-approval-flow.md`：标准 tool loop、审批队列、步数限制。
- `docs/architecture/navigation.md`：多级导航、路由/回退栈、依赖倒置、缓存与 Room v3 状态模型。
- `docs/architecture/ai-safety.md`：隐私同意、AI 举报、数据删除。
- `docs/architecture/gate-spec.md`：门禁规范。
- `docs/architecture/module-map.md`：模块与依赖方向。
- `docs/architecture/worktree-playbook.md`：并行开发手册。
- `docs/architecture/integration-plan.md`：集成计划。
- `docs/design/ui-ux-resources.md`：62 条 Material 3 / Android / Compose / 工具 / 灵感资源。
- `docs/design/ui-audit-and-roadmap.md`：当前 UI/UX 审计与 P0/P1/P2 路线图。

## 8. 当前边界

- 单 Activity + 自维护回退栈；无 Navigation Compose/ViewModel，Activity 重建或进程死亡后控制器重建。已落库消息可恢复，进行中的流式回复会丢失。
- 审批队列只在内存；进程被杀后下次启动把未完成调用记为 denied（不会恢复审批弹窗）。
- 删除会话时 `ChatFeatureProvider.release` 调用 `ChatFeature.discard()` 停止后台 job、清空缓存后再删除 Room 数据；清空全部时先 discard 再 `clearAll()`。
- 会话列表无搜索、分页、手动重命名；标题取首条用户消息前 60 字符，预览取最近一条可见消息前 96 字符。
- 工具执行无超时/幂等键；工具参数只做 JSON 对象形状校验，未做完整 JSON Schema。
- 上下文按最近 40 条消息裁剪，未做 token 级预算/摘要。
- 无自动重试/限流/成本核算；错误只映射为安全文案。
- 举报队列仅写本地 `filesDir/ai_content_reports.jsonl`，尚未上报后端。
- 隐私政策 URL 是占位符，发布前必须替换为托管 HTTPS 地址。
- 无 Crashlytics/Sentry；目前依赖 Play Vitals。`NoopTelemetry` 不采集线上数据。
- `reasoning_content` 被忽略，只显示最终 content。
- OkHttp `5.4.0`（`5.5.1` 要求 compileSdk 37）。
- Compose BOM `2026.06.01`（UI 1.11.4）；更高版本要求 compileSdk 37/AGP 9.1。
- Debug APK 含本地 Key，禁止分发；release 不含 Key。
- 应用图标/主题/备份/网络策略已完成，但商店素材、Data Safety、内容分级、测试轨道仍需外部准备。

## 9. 下一步

1. 引入 ViewModel/`SavedStateHandle`，补齐配置变更和进程恢复。
2. 会话列表增强：搜索、手动重命名、分页/置顶。
3. 接入后端代理/短期令牌，替换 release 占位 URL；轮换已暴露的本地 Key。
4. 托管隐私政策与 ToS，替换应用内占位 URL；完成 Data Safety/AI 申报。
5. 举报队列上报后端，并补管理/保留期。
6. 接入崩溃/ANR 观测（Sentry/Firebase 或 Play Vitals 流程）。
7. 工具超时/幂等/完整 JSON Schema；token 预算。
8. 生成签名 AAB、Play 内部测试、预发布报告、staged rollout。

## 10. 贡献与社区

- 环境准备、门禁、分支/worktree、Conventional Commits 与 PR 流程：
  [CONTRIBUTING.md](CONTRIBUTING.md)。
- 漏洞报告：不要开公开 Issue，使用 GitHub Security Advisories，见 [SECURITY.md](SECURITY.md)。
- 社区行为准则：[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。
- Issue/PR 模板、CODEOWNERS、Dependabot 与仓库规则：
  [`.github/`](.github/) 和 [docs/github/repository-setup.md](docs/github/repository-setup.md)。
- 变更记录：[CHANGELOG.md](CHANGELOG.md)（当前 `0.1.0` 未发布）。

## 11. 许可证

本项目使用 [Apache License 2.0](LICENSE)，版权行 `Copyright 2026 Aster Agent contributors`。
分发时请保留 [NOTICE](NOTICE)；第三方依赖及许可证摘要见
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)（实际以依赖 POM/上游许可证为准）。
Android、Google Play、Kotlin、Gradle、OkHttp 等商标归各自所有者，详见 `NOTICE`。
