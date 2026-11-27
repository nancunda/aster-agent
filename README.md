# Android Agent

Android 智能体应用的生产骨架：**App 内逻辑微服务 + 六边形架构**，手机端运行，LLM 通过云端 API 接入。

当前已跑通：真实 LLM 多轮流式调用、tool calling + 人工审批、Room 持久化、精致 Compose UI、架构门禁、实机 instrumentation。

## 1. 当前能力

- `:feature:chat:ui`：精致 Compose 界面（主题、空状态、气泡、时间、流式光标、审批卡片、滚动 FAB、暗色模式）。
- `:feature:chat:impl`：`ChatController`，管理流式任务与工具审批/执行状态。
- `:core:application`：`SendMessageUseCase`、`ExecuteToolUseCase`、`LlmGateway`/`ConversationRepository`/`ToolRegistryPort`。
- `:adapter:llm-http`：OpenAI-compatible HTTP/SSE，支持多轮 messages、tools、流式 tool_calls 聚合。
- `:adapter:llm-fake`：无 Key 时的本地 Echo 回退。
- `:adapter:storage-room`：Room 2.8.5 会话/消息持久化 + schema。
- `:feature:tools:impl`：`DefaultToolRegistry` + `get_current_time` 工具。
- `:app`：组合根，读取本地配置并装配真实/假 LLM、Room、工具、Compose。
- 架构门禁：模块图、Konsist、ArchUnit、BCV、detekt、ktlint、dependency-analysis。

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

- 未配置 `llm.baseUrl`/`llm.apiKey` 时，App 自动回退 `FakeLlmGateway`。
- Debug APK 会把 Key 写入 `BuildConfig`，**不能分发**；生产应改为后端代理/短期令牌。
- 仓库不包含真实 Key。

## 4. 构建

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME='D:\Android\Sdk'

.\gradlew.bat :app:assembleDebug
.\gradlew.bat check
.\gradlew.bat buildHealth
.\gradlew.bat :core:contract:apiCheck
.\gradlew.bat :app:assertModuleGraph
```

## 5. 本地 CI

```powershell
.\tools\dev\ci-check.ps1 -RepoRoot (Get-Location).Path -MaxWorkers 2
```

报告：`build/gate-reports/summary.md`。

## 6. 实机测试

普通 instrumentation：

```powershell
$env:ANDROID_SERIAL='<device serial>'
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :adapter:storage-room:connectedDebugAndroidTest
```

真实 API 测试默认跳过；显式开启：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealChatInstrumentedTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"
```

该测试类包含：

- 普通多轮真实回复；
- “What time is it? Use get_current_time.” → 审批卡片 → Approve → 工具结果持久化。

证据：`docs/spikes/real-device.md`、`docs/spikes/tool-calling.md`。

## 7. 架构与决策

- `docs/adr/0001-architecture.md`：模块化单体 + 六边形。
- `docs/adr/0002-build-baseline.md`：AGP 8.13 基线；AGP 9 迁移候选。
- `docs/adr/0003-initial-tech-choices.md`：初始技术选择。
- `docs/adr/0004-real-llm-and-storage.md`：真实 LLM/Room/Compose 集成。
- `docs/adr/0005-multi-turn-and-tools.md`：多轮/工具调用/审批。
- `docs/architecture/module-map.md`：模块与依赖方向。
- `docs/architecture/gate-spec.md`：门禁规范。
- `docs/architecture/worktree-playbook.md`：并行开发手册。
- `docs/architecture/parallel-workstreams.md`：本轮并行工作流。
- `docs/architecture/tool-approval-flow.md`：工具审批流程与安全要求。
- `docs/architecture/integration-plan.md`：集成计划。

## 8. 当前边界

- 工具结果暂不自动回传 LLM 继续生成；用户可继续发下一条消息。
- 历史中的 tool 消息映射为 user 文本，未按 OpenAI `tool_call_id` 标准回传。
- 工具参数只透传 JSON Schema，未做服务端/客户端 schema 校验、权限 scope、沙箱、超时/幂等。
- 审批未持久化；进程被杀后不恢复。
- 无自动重试/限流/成本核算。
- 模型 `reasoning_content` 被忽略，只显示最终 content。
- OkHttp `5.4.0`（`5.5.1` 的 Android AAR 要求 compileSdk 37）。
- Compose BOM `2026.06.01`（UI 1.11.4），更高版本要求 compileSdk 37/AGP 9.1。
- Room schema 为 v1，无迁移。
- Debug Key 嵌入 APK，禁止分发。

## 9. 下一步

1. 工具结果自动回传 LLM，形成完整 tool loop。
2. JSON Schema 参数校验 + 权限 scope + 审批持久化。
3. 多工具/最大步数/成本预算。
4. 生产密钥方案（后端代理/短期令牌）。
5. Telemetry/评测模块与 golden task。
6. AGP 9 迁移与 compileSdk 37 评估。
