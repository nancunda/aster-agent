# Aster Agent

Android 智能体应用：**App 内逻辑微服务 + 六边形架构**，手机端运行，LLM 通过云端 API 接入。

当前已跑通：真实 LLM 多轮流式调用、标准 tool loop（审批 → 执行 → tool result 回传 → 继续生成）、Room 持久化与迁移、发布硬化（R8/签名条件配置/AAB）、隐私同意与 AI 回复举报、精致 Compose UI、架构门禁、实机 instrumentation。

## 1. 当前能力

- `:feature:chat:ui`：Compose 界面（主题、空状态、气泡、流式光标、审批卡片、消息复制/举报、清空会话、隐私同意、滚动 FAB、深色模式、中文资源）。
- `:feature:chat:impl`：`ChatController`，管理流式任务、工具审批队列、最大 4 步工具循环、会话恢复与错误状态。
- `:core:application`：`SendMessageUseCase`、`ExecuteToolUseCase`、`LlmGateway`/`ConversationRepository`/`ToolRegistryPort`。
- `:adapter:llm-http`：OpenAI-compatible HTTP/SSE，支持多轮 messages、tools、流式 tool_calls 聚合、错误状态映射。
- `:adapter:storage-room`：Room 2.8.5 会话/消息持久化，v1 → v2 迁移（tool 元数据）。
- `:feature:tools:impl`：`DefaultToolRegistry` + `get_current_time` 工具，含参数形状校验。
- `:app`：组合根；debug 可读本地 Key，release 不含 Key 且不回退假实现。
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
:feature:chat:ui
:feature:tools:api
:feature:tools:impl
:adapter:llm-fake
:adapter:llm-http
:adapter:storage-memory
:adapter:storage-room
:architecture-tests
```

依赖规则见 `docs/architecture/module-map.md`。

## 3. 本地配置（不提交）

`local.properties` 已被 `.gitignore` 忽略：

```properties
sdk.dir=D\:\\Android\\Sdk
llm.baseUrl=https://api.siliconflow.cn/v1
llm.apiKey=<local key>
llm.model=XingChenAGI/Xing4.1-Preview
```

- Debug：`llm.baseUrl` 为空时回退 `FakeLlmGateway`；有 Key 时直连 provider。
- Release：`BuildConfig.LLM_API_KEY` 恒为空，不包含任何真实 Key；`LLM_BASE_URL` 来自 `llm.releaseBaseUrl` / `LLM_RELEASE_BASE_URL`。未配置时使用 `https://llm.invalid/v1` 占位，App 会显示网络错误而不是假回复。
- 生产必须使用后端代理/短期令牌；不要恢复客户端长期 Key。
- 仓库不包含真实 Key；`keystore.properties`、`*.jks`、`*.keystore` 已忽略。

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

## 5. Release 构建

```powershell
# unsigned（无 keystore.properties 时）
.\gradlew.bat :app:assembleRelease :app:bundleRelease

# 带版本覆盖
.\gradlew.bat :app:bundleRelease -PversionCode=2 -PversionName=0.2.0
```

- 产物：`app/build/outputs/apk/release/`、`app/build/outputs/bundle/release/`。
- 签名：存在 `app/keystore.properties`（或 `AGENT_KEYSTORE_*` 环境变量）时启用 v2/v3；缺失时产出 unsigned 包，字段不完整会直接失败。
- 详细步骤：`docs/release/signing.md`、`docs/release/checklist.md`、`docs/release/security.md`。
- 当前 `applicationId = com.example.agent.app`、品牌名 `Aster Agent` 是占位，首次上传 Play 前必须定稿。

## 6. 实机测试

```powershell
$env:ANDROID_SERIAL='<device serial>'

# Compose UI（9 个）
.\gradlew.bat :feature:chat:ui:connectedDebugAndroidTest

# Room + 迁移（7 个）
.\gradlew.bat :adapter:storage-room:connectedDebugAndroidTest

# 真实 API / 完整 tool loop（默认跳过）
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealChatInstrumentedTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"
```

真实 API 测试覆盖：

- 普通消息 → 流式回复 → Room 持久化。
- “What time is it? Use get_current_time.” → 审批 → 工具执行 → tool result 回传 → 第二次生成最终回答。
- 首次启动隐私同意。

证据：`docs/spikes/real-device.md`、`docs/spikes/tool-calling.md`。

## 7. 架构与文档

- `docs/adr/0001-architecture.md`：模块化单体 + 六边形。
- `docs/adr/0002-build-baseline.md`：AGP 8.13 基线；AGP 9 迁移候选。
- `docs/adr/0003-initial-tech-choices.md`：初始技术选择。
- `docs/adr/0004-real-llm-and-storage.md`：真实 LLM/Room/Compose 集成。
- `docs/adr/0005-multi-turn-and-tools.md`：多轮/工具调用/审批。
- `docs/architecture/tool-approval-flow.md`：标准 tool loop、审批队列、步数限制。
- `docs/architecture/ai-safety.md`：隐私同意、AI 举报、数据删除。
- `docs/architecture/gate-spec.md`：门禁规范。
- `docs/architecture/module-map.md`：模块与依赖方向。
- `docs/architecture/worktree-playbook.md`：并行开发手册。
- `docs/architecture/integration-plan.md`：集成计划。

## 8. 当前边界

- 审批队列只在内存；进程被杀后下次启动把未完成调用记为 denied（不会恢复审批弹窗）。
- 工具执行无超时/幂等键；工具参数只做 JSON 对象形状校验，未做完整 JSON Schema。
- 上下文按最近 40 条消息裁剪，未做 token 级预算/摘要。
- 单会话（`ConversationId("default")`），无会话列表/新建/搜索。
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

1. 接入后端代理/短期令牌，替换 release 占位 URL；轮换已暴露的本地 Key。
2. 托管隐私政策与 ToS，替换应用内占位 URL；完成 Data Safety/AI 申报。
3. 举报队列上报后端，并补管理/保留期。
4. 接入崩溃/ANR 观测（Sentry/Firebase 或 Play Vitals 流程）。
5. 会话列表/新建/删除 + ViewModel 状态保持。
6. 工具超时/幂等/完整 JSON Schema；token 预算。
7. 生成签名 AAB、Play 内部测试、预发布报告、staged rollout。
