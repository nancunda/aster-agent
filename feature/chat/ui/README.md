# feature:chat:ui

`:feature:chat:ui` 是 `:feature:chat:api` 的无状态 Compose 渲染层。它只接收
`ChatUiState`，不持有业务状态、不收集 `StateFlow`，发送/取消都通过回调交给上层。

## 组件 API

```kotlin
@Composable
public fun ChatScreen(
    state: ChatUiState,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
)
```

行为：

- `LazyColumn` 按 `ChatMessage.id` 作为 `key` 渲染消息（role + content）。
- 底部 `OutlinedTextField` + `Send` 按钮；点击发送或按下 IME 的 Send 后清空输入。
- 输入为空白时 Send 禁用；`state.isStreaming == true` 时 Send 也会禁用。
- `state.isStreaming == true` 时显示进度指示器与 `Stop` 按钮，`Stop` 调用 `onCancel`。
- `state.error != null` 时在输入区上方显示错误横幅。
- 消息数量变化时通过 `LaunchedEffect(state.messages.size)` +
  `LazyListState.animateScrollToItem` 滚动到最后一条。
- 所有颜色来自 `MaterialTheme.colorScheme`，深色主题由宿主提供的
  `MaterialTheme` 决定，模块内没有固定品牌色。
- 输入框内容使用 `rememberSaveable` 保存，仅属于 UI 本地状态。

该模块还公开了稳定的测试 tag：

```kotlin
object ChatScreenTestTags {
    const val MESSAGES
    const val INPUT
    const val SEND
    const val STOP
    const val STREAMING
    const val ERROR
    fun message(id: String): String
}
```

## 状态契约

`ChatUiState` 来自 `:feature:chat:api`：

```kotlin
data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val error: String? = null,
)
```

宿主需要保证：

1. **顺序**：`messages` 按从旧到新排列。
2. **唯一 id**：每条消息的 `id` 在一次会话内稳定且唯一，`LazyColumn` 用它做 key。
   流式 assistant 消息必须在整个流式过程中复用同一个 `id`，只更新 `content`，
   这样列表项会原地增量重组。
3. **streaming 生命周期**：发送后置 `isStreaming = true`；完成、失败或取消后置
   `false`。`error` 非空时 UI 会持续显示错误，直到宿主清空。
4. **不要在 UI 层再次收集状态**：`ChatScreen` 不接收 `ChatFeature`，也不使用
   `collectAsState`。状态收集由 app/ViewModel 完成。

## 集成示例（伪代码）

`settings.gradle.kts` 已经包含 `:feature:chat:ui`。app 侧添加：

```kotlin
dependencies {
    implementation(project(":feature:chat:ui"))
}
```

宿主用 Compose 渲染（app 需要自己提供 `ComponentActivity`、
`setContent` 和 `MaterialTheme`）：

```kotlin
@Composable
fun ChatRoute(chat: ChatFeature) {
    // app/ViewModel 负责收集 state；ChatScreen 本身是无状态的。
    val state by chat.state.collectAsStateWithLifecycle()

    MaterialTheme {
        ChatScreen(
            state = state,
            onSend = chat::send,
            onCancel = chat::cancel,
        )
    }
}
```

如果宿主已有主题，直接把 `ChatScreen` 放进自己的 `MaterialTheme` 即可；
`ChatScreen` 会自动读取当前 `colorScheme`，因此深色主题无需额外参数。

## 预览

`ChatScreenPreviews.kt` 提供正常对话、流式、错误和深色四个 `@Preview`。
Composable 使用 PascalCase 命名，文件通过 `@Suppress("FunctionName",
"ktlint:standard:function-naming")` 兼容 ktlint 的 `function-naming` 规则。

## 构建与测试

```text
.\gradlew.bat :feature:chat:ui:assembleDebug --console=plain
.\gradlew.bat :feature:chat:ui:ktlintCheck --console=plain
.\gradlew.bat :feature:chat:ui:compileDebugAndroidTestKotlin --console=plain
```

`src/androidTest` 中的 `ChatScreenTest` 使用 `createComposeRule` 覆盖：

- 空输入时 Send 禁用；
- 输入文本后点击 Send 回调收到文本且输入框被清空；
- 流式状态显示 Stop，点击后回调 `onCancel`。

注意：当前模块未引入 `androidx.compose.ui:ui-test-manifest`（共享 catalog 中没有
对应 alias），因此本 worktree 只验证 androidTest 编译；要在设备/模拟器上运行
Compose 测试，集成方需要按 Compose 测试惯例为 debug 变体提供该测试 manifest。

## 已知限制

- 只负责渲染，不负责发送、重试、Markdown、代码高亮、消息分页或附件。
- 320dp 是消息气泡的最大宽度，针对手机竖屏；平板/大屏可后续按窗口宽度调整。
- 自动滚动由 `messages.size` 变化触发；如果宿主在流式期间只更新同一 id 的
  `content` 而不改变消息数量，内容超出视口时不会持续跟随滚动。
- 错误只展示文本，不包含重试按钮；重试逻辑由宿主决定。
