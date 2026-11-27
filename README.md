# Android Agent

Android 智能体应用的生产骨架：**App 内逻辑微服务 + 六边形架构**，手机端运行，LLM 通过云端 API 接入。

当前已跑通：真实 LLM 流式调用、Room 持久化、Compose UI、架构门禁、实机 instrumentation。

## 1. 当前能力

- `:feature:chat:ui`：Compose 聊天界面（流式、取消、错误、自动滚动）。
- `:feature:chat:impl`：`ChatController`，管理 UI 状态与流式任务。
- `:core:application`：`SendMessageUseCase` + `LlmGateway`/`ConversationRepository` Port。
- `:adapter:llm-http`：OpenAI-compatible HTTP/SSE，默认硅基流动。
- `:adapter:llm-fake`：无 Key 时的本地 Echo 回退。
- `:adapter:storage-room`：Room 2.8.5 会话/消息持久化 + schema。
- `:app`：组合根，读取本地配置并装配真实/假 LLM、Room、Compose。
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

证据：`docs/spikes/real-device.md`。

## 7. 架构与决策

- `docs/adr/0001-architecture.md`：模块化单体 + 六边形。
- `docs/adr/0002-build-baseline.md`：AGP 8.13 基线；AGP 9 迁移候选。
- `docs/adr/0003-initial-tech-choices.md`：初始技术选择。
- `docs/adr/0004-real-llm-and-storage.md`：真实 LLM/Room/Compose 集成。
- `docs/architecture/module-map.md`：模块与依赖方向。
- `docs/architecture/gate-spec.md`：门禁规范。
- `docs/architecture/worktree-playbook.md`：并行开发手册。
- `docs/architecture/parallel-workstreams.md`：本轮并行工作流。
- `docs/architecture/integration-plan.md`：集成计划。

## 8. 当前边界

- 只支持单轮 user prompt；不发送历史/system prompt/tool calls。
- 无自动重试/限流/成本核算。
- 模型 `reasoning_content` 被忽略，只显示最终 content。
- OkHttp `5.4.0`（`5.5.1` 的 Android AAR 要求 compileSdk 37）。
- Compose BOM `2026.06.01`（UI 1.11.4），更高版本要求 compileSdk 37/AGP 9.1。
- Room schema 为 v1，无迁移。
- 无工具注册/JSON Schema/审批；`feature:tools` 仍是骨架。
- Debug Key 嵌入 APK，禁止分发。

## 9. 下一步

1. 多轮历史/system prompt/tool calls。
2. 工具注册 + JSON Schema 参数校验 + 人工审批。
3. 取消/重试/限流/成本核算。
4. 生产密钥方案（后端代理/短期令牌）。
5. Telemetry/评测模块与 golden task。
6. AGP 9 迁移与 compileSdk 37 评估。
