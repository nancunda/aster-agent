# Module Map（生产骨架）

- 日期：2026-11-28
- 架构：App 内逻辑微服务 + 六边形
- 状态：真实 LLM/Room/Compose 垂直切片与多级导航已跑通

## 1. 模块

```text
:app                         Android application，组合根
:core:domain                 Kotlin JVM，实体/值对象/AgentRunState
:core:contract               Kotlin JVM，跨模块 DTO/错误码 + BCV
:core:application            Kotlin JVM，用例 + Port
:observability:api           Kotlin JVM，TelemetryPort/事件
:observability:impl-noop     Kotlin JVM，NoopTelemetry
:feature:chat:api            Kotlin JVM，ChatFeature/ChatUiState/ConversationListFeature/ChatFeatureProvider
:feature:chat:impl           Android library，ChatController/ConversationListController
:feature:chat:fake           Kotlin JVM，上层 fakes（ChatFeature/Provider/ConversationListFeature）
:feature:chat:ui             Android library，Chat/ConversationList/Settings/Privacy/About/Reports Compose 屏幕
:feature:tools:api           Kotlin JVM，ToolRegistry
:feature:tools:impl          Android library，DefaultToolRegistry + 8 个工具（time/search/fetch/list/read/write/edit/command）
:adapter:llm-fake            Kotlin JVM，FakeLlmGateway
:adapter:llm-http            Kotlin JVM，OpenAI-compatible HTTP/SSE
:adapter:storage-memory      Kotlin JVM，内存会话存储
:adapter:storage-room        Android library，Room 2.8.5 持久化（schema v3）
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

### 2.1 导航与接口绑定

`feature:chat:api` 同时承载聊天和会话列表的契约：

| 契约 | 实现 | 装配点 |
|---|---|---|
| `ChatFeature` / `ChatFeatureProvider` | `feature:chat:impl.ChatController`；`:app.ControllerChatFeatureProvider` | `MainActivity` |
| `ConversationListFeature` | `feature:chat:impl.ConversationListController` | `MainActivity` |

```text
AgentApp
 ├── ConversationListFeature  (feature:chat:api)
 ├── ChatFeatureProvider -> ChatFeature (feature:chat:api)
 └── feature:chat:ui 屏幕 + 回调

MainActivity（唯一组合根）
 ├── RoomConversationRepository
 ├── SendMessageUseCase / ExecuteToolUseCase
 ├── ConversationListController
 └── ControllerChatFeatureProvider -> ChatController
```

- `AgentApp` 只 import `feature:chat:api`、`feature:chat:ui` 和 Android/Compose 类型，不 import `feature:chat:impl`、adapter、`core:application`。
- `ChatController`/`ConversationListController` 只由 `MainActivity` 创建；`ControllerChatFeatureProvider` 按 `conversationId` 缓存 `ChatFeature`，导航离开聊天页不会中断流式回复。
- 导航层级、回退栈、缓存生命周期和测试策略见 `docs/architecture/navigation.md`。

### 2.2 上层 fake

`:feature:chat:fake` 只依赖 `feature:chat:api` 与 `core:domain`，实现：

- `FakeConversationListFeature`
- `FakeChatFeature`
- `FakeChatFeatureProvider`

`:app` 仅在 `androidTestImplementation` 引入它。`AgentAppFakeTest` 直接渲染 `AgentApp`，不启动 `MainActivity`、不访问 Room/网络，用来验证“上层只依赖接口即可运行”。生产 APK 不包含该模块。

## 3. 规则

1. `core:*`、`feature:*:api`、`observability:api`、`adapter:llm-*`、`adapter:storage-memory` 为 Kotlin JVM，不引用 Android。
2. 其他 feature 只能依赖 `feature:*:api`，不得依赖 `feature:*:impl`。
3. `:app` 是唯一组合根；feature/UI 不自行创建 adapter。
4. 契约模块启用 `explicitApi()` + BCV；公共 API 变更走 `apiDump` + 评审。
5. 领域/应用层不出现 Retrofit/Room/DataStore/Android 类型。
6. UI 只依赖 `feature:*:api`/`core:domain`，不依赖 adapter/impl；屏幕接收 UI state 并回调。
7. `AgentApp` 只依赖 `feature:chat:api`、feature UI 和回调；具体控制器只在 `MainActivity` 装配。
8. `architecture-tests` 只作为测试依赖，不进入 APK。

## 4. 状态与持久化

- `:adapter:storage-room` 当前为 **Room v3**：`conversations` 增加 `title`、`updatedAt`、`preview`，`messages` 保留 v2 的 `toolCallId`/`toolCallsJson`。
- 迁移：`MIGRATION_1_2`（工具元数据）、`MIGRATION_2_3`（会话列表元数据）；schema 导出到 `adapter/storage-room/schemas/.../3.json`。
- 会话标题取首条用户消息（`ConversationTitle.from`，最多 60 字符），`ensureTitle` 只填空值，后续消息不重命名。
- 列表按 `updatedAt DESC, id ASC` 排序；`preview` 取最近一条 user/assistant 消息（最多 96 字符），tool/system 不覆盖。
- 当前无 ViewModel：`ChatController`/`ConversationListController` 由 Activity 持有，配置变更或进程死亡后重建；审批队列只在内存。

## 5. 门禁映射

| 规则 | 工具 | 任务 |
|---|---|---|
| 模块图 | modules-graph-assert | `:app:assertModuleGraph` |
| 层方向 | Konsist | `:architecture-tests:test` |
| Android 纯净度 | ArchUnit | `:architecture-tests:test` |
| API 契约 | BCV | `:core:contract:apiCheck` |
| 依赖卫生 | dependency-analysis | `buildHealth` |
| 代码规范 | ktlint/detekt/Lint | `check` |

## 6. 当前边界

- 单 Activity + 自维护回退栈，无 Navigation Compose、路由级 ViewModel 或进程恢复；回退栈用 `rememberSaveable`，控制器由 Activity 持有并在重建时重新创建。
- `ChatController`/`ConversationListController` 只在 `MainActivity` 装配；审批队列只在内存，进程死亡后未完成调用会在下次 hydrate 时记为 denied。
- 删除会话时 `ChatFeatureProvider.release` 先调用 `ChatFeature.discard()` 停止后台 job 并清空缓存，再删除 Room 数据；清空全部时先 discard 所有缓存再 `clearAll()`。
- 会话列表无搜索、分页、手动重命名；标题取首条用户消息前 60 字符，预览取最近一条可见消息前 96 字符。
- LLM 请求包含 system/history/tools，历史按最近 40 条消息裁剪；文本只解析 `delta.content`，忽略 `reasoning_content`。
- `feature:tools:impl` 已从 `get_current_time` 扩展为 8 个工具；`feature:tools:api` 仍是旧骨架。
- 工具参数统一校验 JSON 对象、字段白名单、类型和上限；文件/URL/命令另有路径、SSRF 和命令 allowlist。
- 联网搜索默认 Bing HTML，生产建议替换为搜索 API 或后端代理。
