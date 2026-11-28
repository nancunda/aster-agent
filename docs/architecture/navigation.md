# 多级导航与依赖倒置

- 日期：2026-11-28
- 状态：已实现（基线 `87e1393`）
- 关联：`app/.../AgentApp.kt`、`app/.../MainActivity.kt`、`app/.../ControllerChatFeatureProvider.kt`、`feature/chat/api`、`feature/chat/impl`、`feature/chat/ui`、`adapter/storage-room`
- 导航层级：Level 0 会话列表；Level 1 Chat / Settings；Level 2 Privacy / About / Reports

## 1. 目标与层级

本轮把原来的单屏 Chat 拆成三级页面，同时保持“接口在 `feature:chat:api`、实现在 `feature:chat:impl`、装配在 `:app`”的依赖方向。导航本身不引入 Navigation Compose，而是在 `AgentApp` 内维护一个显式回退栈，便于在没有 NavHost/ViewModel 的前提下先跑通多会话主流程。

| 层级 | 页面 | 入口 | 出口 |
|---|---|---|---|
| Level 0 | 会话列表 `home` | 应用启动 | 新建会话、打开会话、删除会话、打开 Settings |
| Level 1 | Chat `chat:{conversationId}` | 会话列表新建/打开 | 返回会话列表 |
| Level 1 | Settings `settings` | 会话列表右上角齿轮 | 返回会话列表、进入 Privacy/About、清空全部会话 |
| Level 2 | Privacy `privacy` | Settings、About | 返回上一页、用浏览器打开托管政策 |
| Level 2 | About `about` | Settings | 返回 Settings、进入 Privacy |
| Level 2 | Reports `reports` | Settings | 返回 Settings、查看本地 AI 举报历史 |

页面对应关系：

```text
home (Level 0)
 ├── chat:{conversationId} (Level 1)
 ├── settings (Level 1)
 │    ├── privacy (Level 2)
 │    ├── about (Level 2)
 │    │    └── privacy (Level 2)
 │    └── reports (Level 2)
 └── 新建会话 -> chat:{newUuid} (Level 1)
```

说明：

- 新建会话的 ID 由 `:app` 的 `IdGenerator.next()` 生成，经 `newConversationId` 回调传入 `AgentApp`；UI 不自行造 ID。
- Chat 页只提供返回列表；ChatScreen 菜单里的 Privacy/About 是本地入口/对话框，不属于本导航图的路由。
- 首次启动的隐私同意对话框挂在 `AgentApp` 根层，覆盖任意路由；同意状态由 `MainActivity` 读写 SharedPreferences。

## 2. 路由表

路由是简单字符串，不使用 URI、参数解析器或深链。

| 路由 | 参数 | `routeDepth` | 说明 |
|---|---|---|---|
| `home` | 无 | 0 | 会话列表，回退栈的根 |
| `chat:{conversationId}` | `conversationId`（UUID 字符串） | 1 | 每个会话一个路由；通过 `chat:` 前缀识别 |
| `settings` | 无 | 1 | 设置页 |
| `privacy` | 无 | 2 | 应用内隐私摘要 + 托管政策链接 |
| `about` | 无 | 2 | 版本、模型、工具数量和应用说明 |
| `reports` | 无 | 2 | 本地 AI 回复举报历史（只读） |

常量定义在 `AgentApp.kt`：

```kotlin
private const val ROUTE_HOME = "home"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_PRIVACY = "privacy"
private const val ROUTE_ABOUT = "about"
private const val ROUTE_REPORTS = "reports"
private const val ROUTE_CHAT_PREFIX = "chat:"
```

`when` 分派时先匹配固定路由，再用 `route.startsWith(ROUTE_CHAT_PREFIX)` 进入 Chat；会话 ID 通过 `removePrefix` 取得。当前没有未知路由兜底页面，因为所有 push 都来自 `AgentApp` 内部的固定入口。

## 3. 回退栈

`AgentApp` 使用 Compose 状态保存回退栈：

```kotlin
var backStack by rememberSaveable { mutableStateOf(arrayListOf(ROUTE_HOME)) }

fun push(route: String) {
    backStack = ArrayList(backStack).apply { add(route) }
}

fun pop() {
    if (backStack.size > 1) {
        backStack = ArrayList(backStack.dropLast(1))
    }
}
```

行为：

- 根路由固定为 `home`，不可通过 `pop()` 删除。
- `push` 复制旧列表后追加，触发 Compose 重组；`pop` 只在栈深大于 1 时移除栈顶。
- 当前页面始终是 `backStack.last()`。
- 页面内的返回按钮（`ChatScreen` header、`SecondaryHeader`）调用 `onBack = ::pop`。
- Android 系统返回由 `BackHandler(enabled = backStack.size > 1)` 接管：栈深大于 1 时 pop，根路由不拦截。
- 回退栈只保存路由字符串；不保存滚动位置、输入框草稿或页面局部状态。
- 回退栈使用 `rememberSaveable`，在系统提供 saved state 时可随配置变更/进程重建恢复；控制器缓存和流式任务不参与保存（见第 7、10 节）。

当前没有实现的能力：

- 没有 Navigation Compose/NavHost，也没有 `NavController`、深层链接、路由参数类型安全或 `SavedStateHandle`。
- 没有路由级 ViewModel；页面状态由 `ChatFeature`/`ConversationListFeature` 的 `StateFlow` 或局部 `remember` 提供。
- 没有“打开设置后清空全部再自动回首页”之类的路由结果协议；清空全部后仍停留在 Settings，用户自行返回。

## 4. 转场

页面切换使用 `AnimatedContent`，以当前路由为 `targetState`：

```kotlin
AnimatedContent(
    targetState = currentRoute,
    transitionSpec = {
        val forward = routeDepth(targetState) > routeDepth(initialState)
        val direction = if (forward) 1 else -1
        // enter: slideInHorizontally + fadeIn
        // exit:  slideOutHorizontally + fadeOut
    },
)
```

具体参数：

- 进入：水平方向偏移 `direction * width / 6`，`tween(260ms)`；同时 `fadeIn(220ms)`。
- 退出：水平方向偏移 `-direction * width / 8`，`tween(200ms)`；同时 `fadeOut(160ms)`。
- `forward` 只由 `routeDepth(targetState) > routeDepth(initialState)` 判断；同层路由（例如 `about -> privacy`）按后退方向处理。
- 没有共享元素转场，也没有把手势进度映射到转场动画。

## 5. BackHandler 与预测性返回

- `AndroidManifest.xml` 已设置 `android:enableOnBackInvokedCallback="true"`。
- `BackHandler` 通过 `OnBackPressedDispatcher` 注册；只有栈深大于 1 时才启用。
- 根路由（`home`）不注册启用的回调，返回由系统处理（退出 Activity/回桌面）。
- Level 1/2 的返回统一走 `pop()`，不区分按钮返回和系统返回。
- 当前**没有**使用 `PredictiveBackHandler`，预测性返回的手势进度不会驱动 `AnimatedContent`；系统返回触发后一次性播放自定义转场。Android 13+ 上根页面的系统退出动画由平台负责，自定义页面返回动画仍是普通 Compose 转场。

## 6. 依赖倒置与组合根

### 6.1 接口边界

`AgentApp` 是纯 Compose 导航壳，只依赖：

- `feature:chat:api` 的 `ConversationListFeature`、`ChatFeatureProvider`、`ChatFeature`、`ChatUiState`/`ConversationListUiState` 等契约；
- `feature:chat:ui` 的无状态页面（`ConversationListScreen`、`ChatScreen`、`SettingsScreen`、`PrivacyScreen`、`AboutScreen`、`ReportsScreen`、`PrivacyConsentDialog`）；
- Android/Compose 基础 API；
- 由 `:app` 传入的回调。

`AgentApp` **不** import `ChatController`、`ConversationListController`、Room、OkHttp 或任何 adapter。具体控制器只出现在 `MainActivity`。

```text
:app
  MainActivity（唯一组合根）
    ├── AgentDatabase / RoomConversationRepository
    ├── SendMessageUseCase / ExecuteToolUseCase
    ├── ConversationListController ──implements──> ConversationListFeature
    └── ControllerChatFeatureProvider ──implements──> ChatFeatureProvider
                                                          └── ChatController ──implements──> ChatFeature

  AgentApp（导航 + 页面组合）
    ├── ConversationListFeature（api）
    ├── ChatFeatureProvider -> ChatFeature（api）
    ├── feature:chat:ui 无状态屏幕
    └── 回调：newConversationId / onDeleteConversation / onClearAllConversations / onReportMessage
```

### 6.2 契约与实现

| 契约 | 定义位置 | 实现 | 绑定位置 |
|---|---|---|---|
| `ChatFeature` | `feature:chat:api` | `feature:chat:impl.ChatController` | `ControllerChatFeatureProvider` 的工厂 lambda |
| `ChatFeatureProvider` | `feature:chat:api` | `:app.ControllerChatFeatureProvider` | `MainActivity.chatFeatures` |
| `ConversationListFeature` | `feature:chat:api` | `feature:chat:impl.ConversationListController` | `MainActivity.conversationList` |

`MainActivity` 的装配顺序：

1. 创建 `AgentDatabase` 与 `RoomConversationRepository`；
2. 创建 `SendMessageUseCase`、`ExecuteToolUseCase`；
3. 创建 `ConversationListController(conversations, lifecycleScope)`；
4. 创建 `ControllerChatFeatureProvider { conversationId -> ChatController(...) }`；
5. 把接口实例和回调传给 `AgentApp`。

`AgentApp` 的 `ChatRoute` 只做：

```kotlin
val feature = remember(conversationId, chatFeatures) {
    chatFeatures.get(conversationId)
}
val state by feature.state.collectAsStateWithLifecycle()
ChatScreen(state = state, onSend = feature::send, ...)
```

因此：

- UI 只依赖 `api`/`domain`，不依赖 `impl`、adapter 或 `:app`；
- `:app` 是唯一组合根，负责创建 adapter、用例和控制器；
- 没有 Hilt/Koin/服务定位器；依赖通过构造函数和 Compose 参数显式传递；
- 接口化让导航、UI 和会话控制器可以独立演进/并行开发，feature UI 测试不需要启动真实数据库或网络。

### 6.3 回调面

| 回调 | `MainActivity` 中的实现 | 作用 |
|---|---|---|
| `newConversationId` | `ids::next` | 生成新会话 UUID |
| `onDeleteConversation` | `conversationList.delete(id)` + `chatFeatures.release(id)` | 删除单个会话并释放缓存 |
| `onClearAllConversations` | `lifecycleScope.launch { chatFeatures.clear(); conversations.clearAll() }` | 先丢弃后台工作，再删除全部会话 |
| `onReportMessage` | `LocalContentReportStore.record(...)` | 本地举报队列，不上传 |
| `onLoadReports` | `LocalContentReportStore.read()` 映射为 `ContentReportUi` | Reports 页只读快照 |
| `onAcceptConsent` | 写 SharedPreferences + 更新状态 | 关闭根层隐私同意对话框 |

当前参数列表已经把版本、模型名、工具数量、同意状态和多个业务回调传给 `AgentApp`。这换来的是导航壳完全无 Android 依赖注入框架；代价是 `AgentApp` 的签名较长，后续可考虑收束成只读环境对象和 UI action 集合。

## 7. Controller 缓存策略

`ControllerChatFeatureProvider` 是 `ChatFeatureProvider` 的实现，内部只有一个 `MutableMap<String, ChatFeature>`：

```kotlin
override fun get(conversationId: String): ChatFeature =
    features.getOrPut(conversationId) { create(conversationId) }

override fun release(conversationId: String) {
    features.remove(conversationId)?.discard()
}

fun clear() {
    features.values.forEach(ChatFeature::discard)
    features.clear()
}
```

### 7.1 导航离开后流式回复继续

- `ChatController` 的协程使用 `MainActivity.lifecycleScope`，不是 `ChatRoute` 的 composition scope。
- 从 Chat 返回列表只会让 `ChatRoute` 离开组合；`ChatFeature` 仍被 provider 缓存引用，`send`/工具审批/继续生成的 job 不会因为离开页面而取消。
- 再次打开同一会话时，`chatFeatures.get(id)` 返回同一个控制器，`ChatUiState` 中的流式文本和待审批状态仍在。
- 列表通过 `ConversationListController` 持续观察 Room；用户消息/assistant 消息落库后，`updatedAt` 和 `preview` 更新，列表会自动刷新并重新排序。

### 7.2 删除与清空

- 删除单个会话：`MainActivity` 调用 `conversationList.delete(id)`（异步删除 Room 数据），随后调用 `chatFeatures.release(id)`；`release` 会先调用 `ChatFeature.discard()` 停止该会话的后台 job 并清空内存状态，避免晚到写入重新插入会话行。
- 清空全部：先 `chatFeatures.clear()`（对每个缓存控制器 `discard`），再 `conversations.clearAll()`；这样流式/工具 job 不会在清空后落库。
- Chat 页内的 “Clear conversation” 调用 `ChatFeature.clearConversation()`，然后 provider `release` 并返回会话列表；`clearConversation` 删除当前会话 Room 数据，`discard` 负责停止后台工作。
- 缓存没有 LRU/上限，生命周期与 Activity 相同；访问过的会话越多，内存中的控制器越多，直到删除、清空或 Activity 重建。

### 7.3 discard 语义

`dispose`/`discard` 只用于删除场景：取消 job、丢弃 pending calls、重置 `ChatUiState`，不写任何 tool denial。普通的 `cancel()` 仍会为未完成工具调用写 denied tool result，保证 history 合法。

## 8. 状态模型与 Room v3

### 8.1 数据库

`AgentDatabase` 当前 `version = 3`，导出 schema 到 `adapter/storage-room/schemas/.../3.json`。

`conversations` 表：

| 列 | 类型 | 说明 |
|---|---|---|
| `id` | TEXT PK | 会话 ID（当前为 UUID） |
| `title` | TEXT NULL | 首条用户消息生成的标题；旧数据可为空 |
| `updatedAt` | INTEGER NOT NULL DEFAULT 0 | 最近一次消息追加时间，列表排序键 |
| `preview` | TEXT NULL | 最近一条 user/assistant 消息的摘要；tool/system 不覆盖 |

`messages` 表在 v2 已有 `toolCallId`、`toolCallsJson`；v3 不改消息表。

迁移：

- `MIGRATION_1_2`：给 `messages` 增加 `toolCallId`、`toolCallsJson`。
- `MIGRATION_2_3`：给 `conversations` 增加 `title`、`updatedAt`（默认 0）、`preview`。
- 旧会话迁移后 `title`/`preview` 为 NULL、`updatedAt = 0`，会排在列表末尾；直到下一次追加消息才获得新的活动时间。`ChatController` 在 hydrate 时若发现标题为空，会从第一条用户消息推断并 `ensureTitle`。

### 8.2 标题生成

- `ConversationTitle.from(text)`：trim、把连续空白折叠为单空格、截断到 60 字符。
- `SendMessageUseCase` 在追加用户消息后调用 `ConversationRepository.ensureTitle`；`ConversationDao.setTitleIfBlank` 只在 `title IS NULL OR title = ''` 时写入，因此**第一条用户消息获胜**，后续消息不会重命名。
- 历史遗留会话在 `ChatController.hydrateConversation()` 中按第一条 user 消息补标题；`ChatUiState.conversationTitle` 会先用于 UI 展示，再异步持久化。
- 标题是纯文本，只用于列表/页头，不会作为独立字段回传给模型。

### 8.3 列表排序与预览

- `ConversationDao.observeConversations()`：`ORDER BY updatedAt DESC, id ASC`。
- `RoomConversationRepository.observeSummaries()` 映射为 `ConversationSummary(id, title, preview, updatedAtMillis)`；`ConversationListController` 再映射为 `ConversationSummaryUi`。
- 每次 `append` 都写入 `updatedAtMillis = nowMillis()`；`updatedAt` 变化会让列表 Flow 发出新值。
- `Message.previewText()` 只取 user/assistant 的 content，做空白折叠并截断到 96 字符；tool/system 返回 null，SQL 使用 `COALESCE(:preview, preview)` 保留上一条可见预览。
- 列表 UI 显示相对时间（`DateUtils.getRelativeTimeSpanString`），无标题时显示 “Untitled conversation”，无预览时显示占位文案。
- 列表状态：`isLoading`、`conversations`、`error`；`ConversationListController` 在收集失败时展示 “Unable to load conversations”。

## 9. 测试策略

### 9.1 当前覆盖

| 层 | 测试 | 数量 | 覆盖点 |
|---|---|---|---|
| Feature UI | `feature:chat:ui` 的 `ChatScreenTest` | 21 | 输入/发送、流式停止、审批卡片、工具执行中、工具风险标签、长工具结果展开/复制、Markdown 渲染、错误重试、未配置模型引导、空状态建议、隐私同意、清空会话、举报、标题/返回、触控目标 |
| Feature UI | `ConversationListScreenTest` | 8 | 空状态、列表打开、删除确认、设置入口、搜索过滤/清空/空态、触控目标 |
| Feature UI | `SettingsScreensTest` | 6 | 隐私/关于/举报历史/清空全部、版本与模型、模型服务入口 |
| Feature UI | `ModelSettingsScreenTest` | 6 | BYOK 输入、校验、保存、保留 Key、清除、48dp |
| Feature UI | `ReportsScreenTest` | 2 | 空态、举报历史列表 |
| Feature controller | `ConversationListControllerTest` | 2 | 列表映射、删除委托 |
| Feature controller | `ChatControllerTest` | 12 | 审批、多工具顺序、取消落盘、discard、步数上限、清空、历史/标题恢复、失败重试、重试并发守卫等 |
| Feature tools | `feature:tools:impl:test` | 36 | 8 个工具、参数/路径/命令/SSRF、Bing 解析与结果重排 |
| Fake 契约 | `feature:chat:fake:test` | 14 | fake 状态、provider 缓存/release、列表删除 |
| Room | `AgentDatabaseMigrationTest` | 2 | 1→2 保留消息并加工具列；1→3 保留数据并加会话元数据 |
| Room | `RoomConversationRepositoryTest` | 9 | 顺序、隔离、工具元数据、clearAll、摘要排序、标题首条获胜、空会话过滤 |
| App instrumentation | `MainActivityTest` | 1 | 包名 smoke |
| App instrumentation | `AppNavigationInstrumentedTest` | 5 | 首页、Settings/Privacy/About、新建会话、删除、清空全部 |
| App instrumentation | `AgentAppFakeTest` | 6 | 纯 fake 渲染：首页→Chat、新建/发送、Settings/Privacy/About/Reports、清空、隐私同意 |
| App instrumentation | `AgentViewModelRetentionTest` | 1 | Activity 重建后仍是同一 ViewModel/ChatController |
| App instrumentation | `EncryptedLlmConfigStoreTest` | 4 | BYOK 配置往返、清除、密文、损坏数据 |
| App instrumentation | `RealAgentJourneyTest` | 6（默认跳过） | 搜索、文件写读、命令、拒绝审批、中文对话、流式生成中旋转继续 |
| App instrumentation | `RealAgentVisualJourneyTest` | 1（默认跳过） | 搜索→抓取→写文件→读回；真实截图证据 |
| App instrumentation | `RealChatInstrumentedTest` | 2（默认跳过） | 真实 API 普通流式、审批→工具→继续生成；路径从会话列表新建会话进入 |

命令：

```powershell
.\gradlew.bat :feature:chat:ui:connectedDebugAndroidTest
.\gradlew.bat :adapter:storage-room:connectedDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

### 9.2 缺口与建议

多级导航主流程已由 `AppNavigationInstrumentedTest` 覆盖。仍建议补：

1. 流式回复中返回列表，列表可见会话且回复完成后 preview/排序更新；再次进入仍看到完整消息。
2. 删除正在流式输出的会话，确认 `discard` 后不会复活会话行。
3. `ControllerChatFeatureProvider` 的 fake 单元测试：release/clear 调用 discard、get 缓存复用。
4. 进程/配置重建后回退栈和聊天记录按预期恢复，进行中的流式任务按已知边界中止。
5. 举报写入后 Reports 页面刷新（当前进入页面时读取快照）。

Navigation 测试建议使用 `createAndroidComposeRule<MainActivity>()`，或直接给 `AgentApp` 注入 fake features 做 Compose 测试，避免依赖真实网络。

## 10. 已知边界

- **单 Activity + 自维护回退栈**：没有 Navigation Compose、NavHost、深层链接和路由级 ViewModel。
- **无 ViewModel/进程恢复**：`ChatController`、`ConversationListController` 和 provider 都由 `MainActivity` 持有；Activity 重建/进程死亡后重新创建。已落库消息从 Room 恢复，进行中的流式回复丢失；待审批状态只在内存，重启后 hydrate 会把未完成工具调用记为 denied。
- **回退栈可保存、控制器不保存**：路由栈用 `rememberSaveable`，系统提供 saved state 时可恢复；缓存和 job 不在 saved state 中。
- **释放不取消（已修正）**：`release`/`clear` 现在调用 `ChatFeature.discard()` 取消后台 job 并清空内存状态，删除/清空不会再被晚到写入复活。`discard` 不写 tool denial，普通 `cancel()` 仍会写。
- **审批状态只在内存**：未完成审批不会跨进程恢复；下次启动会写入 denied tool result 以保证历史合法。
- **会话列表能力有限**：无搜索、分页、手动重命名、置顶、归档；标题只自动生成，预览只保留最近一条可见消息。
- **同层转场方向**：`about -> privacy` 这类同层 push 使用后退方向，因为转场只比较 `routeDepth`。
- **预测性返回未接入动画**：已启用 `enableOnBackInvokedCallback`，但没有 `PredictiveBackHandler` 把手势进度映射到自定义转场。
- **举报仍为本地文件**：`filesDir/ai_content_reports.jsonl`，不上传后端。
- **隐私政策 URL 仍是占位符**：上线前必须替换为托管 HTTPS 地址。
