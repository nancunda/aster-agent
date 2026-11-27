# Module Map（生产骨架）

- 日期：2026-11-28
- 架构：App 内逻辑微服务 + 六边形
- 状态：真实 LLM/Room/Compose 垂直切片已跑通

## 1. 模块

```text
:app                         Android application，组合根
:core:domain                 Kotlin JVM，实体/值对象/AgentRunState
:core:contract               Kotlin JVM，跨模块 DTO/错误码 + BCV
:core:application            Kotlin JVM，用例 + Port
:observability:api           Kotlin JVM，TelemetryPort/事件
:observability:impl-noop     Kotlin JVM，NoopTelemetry
:feature:chat:api            Kotlin JVM，ChatFeature/ChatUiState
:feature:chat:impl           Android library，ChatController
:feature:chat:ui             Android library，Compose ChatScreen
:feature:tools:api           Kotlin JVM，ToolRegistry
:feature:tools:impl          Android library，DefaultToolRegistry（get_current_time）
:adapter:llm-fake            Kotlin JVM，FakeLlmGateway
:adapter:llm-http            Kotlin JVM，OpenAI-compatible HTTP/SSE
:adapter:storage-memory      Kotlin JVM，内存会话存储
:adapter:storage-room        Android library，Room 2.8.5 持久化
:architecture-tests          Kotlin JVM，Konsist + ArchUnit
```

## 2. 依赖方向

```text
:app
 ├── :feature:chat:ui
 ├── :feature:chat:impl
 ├── :feature:chat:api
 ├── :adapter:llm-http
 ├── :adapter:llm-fake
 ├── :adapter:storage-room
 ├── :observability:impl-noop
 ├── :observability:api
 ├── :core:application
 └── :core:domain

:feature:chat:ui
 ├── :feature:chat:api
 └── :core:domain

:feature:chat:impl
 ├── :feature:chat:api
 ├── :core:application
 ├── :core:domain
 └── :observability:api

:adapter:llm-http       -> :core:application
:adapter:llm-fake       -> :core:application
:adapter:storage-room   -> :core:application, :core:domain
:adapter:storage-memory -> :core:application, :core:domain
:feature:tools:impl     -> :core:application, :core:domain
:observability:impl-noop-> :observability:api

:core:application
 ├── :core:domain
 └── :observability:api
```

## 3. 规则

1. `core:*`、`feature:*:api`、`observability:api`、`adapter:llm-*`、`adapter:storage-memory` 为 Kotlin JVM，不引用 Android。
2. 其他 feature 只能依赖 `feature:*:api`，不得依赖 `feature:*:impl`。
3. `:app` 是唯一组合根；feature/UI 不自行创建 adapter。
4. 契约模块启用 `explicitApi()` + BCV；公共 API 变更走 `apiDump` + 评审。
5. 领域/应用层不出现 Retrofit/Room/DataStore/Android 类型。
6. UI 不依赖 adapter/impl；UI 只接收 `ChatUiState` 并回调。
7. `architecture-tests` 只作为测试依赖，不进入 APK。

## 4. 门禁映射

| 规则 | 工具 | 任务 |
|---|---|---|
| 模块图 | modules-graph-assert | `:app:assertModuleGraph` |
| 层方向 | Konsist | `:architecture-tests:test` |
| Android 纯净度 | ArchUnit | `:architecture-tests:test` |
| API 契约 | BCV | `:core:contract:apiCheck` |
| 依赖卫生 | dependency-analysis | `buildHealth` |
| 代码规范 | ktlint/detekt/Lint | `check` |

## 5. 当前边界

- LLM 只发单轮 user prompt；不发送历史/system/tool calls。
- 只解析 `delta.content`，忽略 `reasoning_content`。
- Room schema v1，无迁移。
- `feature:tools:api` 仍是旧骨架，当前 App 使用 `core:application.ToolRegistryPort` + `feature:tools:impl.DefaultToolRegistry`。
- 无 Telemetry/评测实现。
