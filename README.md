# Android Agent

Android 智能体应用的生产骨架：**App 内逻辑微服务 + 六边形架构**，手机端运行，LLM 通过云端 API 接入。

当前是可构建的最小垂直切片，不是完整产品。

## 1. 当前能力

- `:feature:chat`：发送消息、流式增量、取消、UI 状态。
- `:core:application`：`SendMessageUseCase` + `LlmGateway`/`ConversationRepository` Port。
- `:adapter:llm-fake`：本地 Echo LLM，用于验证流式契约。
- `:adapter:storage-memory`：内存会话存储。
- `:app`：原生 Activity 聊天界面（骨架，生产目标 Compose）。
- `:observability:api` + `:observability:impl-noop`：Telemetry Port。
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
:feature:tools:api
:feature:tools:impl
:adapter:llm-fake
:adapter:storage-memory
:architecture-tests
```

依赖规则见 `docs/architecture/module-map.md`。

## 3. 构建

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME='D:\Android\Sdk'

.\gradlew.bat :app:assembleDebug
.\gradlew.bat check
.\gradlew.bat buildHealth
.\gradlew.bat :core:contract:apiCheck
.\gradlew.bat :app:assertModuleGraph
```

## 4. 本地 CI

```powershell
.\tools\dev\ci-check.ps1 -RepoRoot (Get-Location).Path -MaxWorkers 2
```

报告：`build/gate-reports/summary.md`。

## 5. 架构与决策

- `docs/adr/0001-architecture.md`：模块化单体 + 六边形。
- `docs/adr/0002-build-baseline.md`：AGP 8.13 基线；AGP 9 迁移候选。
- `docs/adr/0003-initial-tech-choices.md`：状态/存储/FSM/网络/DI 初始选择。
- `docs/architecture/module-map.md`：模块与依赖方向。
- `docs/architecture/gate-spec.md`：门禁规范。
- `docs/architecture/worktree-playbook.md`：并行开发手册。

## 6. 当前边界

- LLM 是 fake，不发起网络请求。
- 存储是内存，没有持久化/迁移。
- UI 是 Activity 骨架，未上 Compose。
- 没有真实工具调用/审批/JSON Schema。
- 没有 OTel Android 接入（compileSdk 36；OTel Android 1.9 要求 37）。
- AGP 9 未合入；见 ADR-0002。

## 7. 下一步

1. 加真实 HTTP LLM adapter（云端 API/SSE）+ 配置/密钥管理。
2. 加 Room 3 会话/工具/审批持久化 + 迁移测试。
3. 切 Compose UI + 状态恢复。
4. 工具注册/参数校验/人工审批。
5. Telemetry/评测模块与 golden task。
