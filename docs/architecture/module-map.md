# Module Map（生产骨架）

- 日期：2026-11-28
- 架构：App 内逻辑微服务 + 六边形
- 状态：可构建骨架，不是最终功能全集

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
:feature:tools:api           Kotlin JVM，ToolRegistry
:feature:tools:impl          Android library，EmptyToolRegistry
:adapter:llm-fake            Kotlin JVM，FakeLlmGateway
:adapter:storage-memory      Kotlin JVM，InMemoryConversationRepository
:architecture-tests          Kotlin JVM，Konsist + ArchUnit
```

## 2. 依赖方向

```text
:app
 ├── :feature:chat:impl
 ├── :feature:tools:impl
 ├── :adapter:llm-fake
 ├── :adapter:storage-memory
 ├── :observability:impl-noop
 ├── :observability:api
 ├── :core:application
 └── :core:domain

:feature:chat:impl
 ├── :feature:chat:api
 ├── :core:application
 ├── :core:domain
 └── :observability:api

:core:application
 ├── :core:domain
 └── :observability:api

:adapter:llm-fake       -> :core:application
:adapter:storage-memory -> :core:application, :core:domain
:feature:tools:impl     -> :feature:tools:api
:observability:impl-noop-> :observability:api
```

## 3. 规则

1. `core:*`、`feature:*:api`、`observability:api`、`adapter:*` 为 Kotlin JVM，不引用 Android。
2. 其他 feature 只能依赖 `feature:*:api`，不得依赖 `feature:*:impl`。
3. `:app` 是唯一组合根；feature 不自行创建 adapter。
4. 契约模块启用 `explicitApi()` + BCV；公共 API 变更走 `apiDump` + 评审。
5. 领域/应用层不出现 Retrofit/Room/DataStore/Android 类型。
6. `architecture-tests` 只作为测试依赖，不进入 APK。

## 4. 门禁映射

| 规则 | 工具 | 任务 |
|---|---|---|
| 模块图 | modules-graph-assert | `:app:assertModuleGraph` |
| 层方向 | Konsist | `:architecture-tests:test` |
| Android 纯净度 | ArchUnit | `:architecture-tests:test` |
| API 契约 | BCV | `:core:contract:apiCheck` |
| 依赖卫生 | dependency-analysis | `buildHealth` |
| 代码规范 | ktlint/detekt/Lint | `check` |

## 5. 待补

- 真实 HTTP LLM adapter（云端 API/SSE）。
- Room 3 持久化 adapter + 迁移。
- Compose UI + Chat feature 真实界面。
- `ToolArgumentValidator` + JSON Schema。
- `TelemetryPort` 的 OTel adapter（等 compileSdk 37 / 版本支持）。
- `eval` 模块与 golden task。
- Hilt/Koin 评估。
