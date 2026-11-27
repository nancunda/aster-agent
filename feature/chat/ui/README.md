# feature:chat:ui

`:feature:chat:ui` 是 `:feature:chat:api` 的无状态 Compose 渲染层。它只接收
`ChatUiState`，不持有业务状态、不收集 `StateFlow`，发送、取消、工具审批都通过回调
交给上层。

这一版把聊天界面重做为完整的 Agent 工作台：品牌主题、欢迎空状态、带时间戳的不对称
气泡、流式光标/三点动画、工具结果卡片，以及醒目的工具审批卡片。

## 组件 API

```kotlin
@Composable
public fun ChatScreen(
    state: ChatUiState,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onApproveToolCall: () -> Unit,
    onDenyToolCall: () -> Unit,
    modifier: Modifier = Modifier,
)
```

行为概览：

- **Header**：`Android Agent` / `Cloud LLM` 品牌区，Canvas 绘制机器人头像，状态点
  显示 `Online`、`Thinking…`、`Approval needed`、`Running tool`；静态 `4 tools`
  chip 只做展示，不引入模型或工具注册表字段。
- **空状态**：机器人插画（Canvas 几何图形，无图片资源）、欢迎语，以及三个直接调用
  `onSend` 的建议 chip：`What time is it?`、`Summarize a note`、`Plan my day`。
- **消息**：用户气泡右对齐 `primaryContainer`，助手气泡左对齐 `surfaceVariant`，
  圆角不对称；助手带 30dp 圆形头像。角色标签与 `timestampMillis` 转成的 `HH:mm`
  一起显示，`timestampMillis == 0` 时不显示时间。
- **工具消息**：紧凑的 `Tool result` 卡片（等宽字体、最多 8 行省略）。
- **流式**：最后一条助手气泡显示闪烁光标；内容为空时显示三点跳动。底部出现
  `Thinking…` 状态条与 `Stop` 按钮，`Stop` 调用 `onCancel`。
- **工具审批**：`pendingToolCall != null` 时在输入栏上方固定显示审批卡片，包含
  tool name、可滚动的 arguments JSON、`Deny` / `Approve` 按钮。`isToolRunning`
  为真时显示 `Running tool…` 与不确定进度条，并禁用两个按钮；若运行中的工具没有
  pending 请求，则显示独立的 running 卡片。
- **输入栏**：26dp 圆角的多行 `OutlinedTextField`（1–4 行），圆形 Send 按钮。
  输入为空、流式、工具运行或等待审批时 Send 禁用；发送或 IME Send 后清空。
- **滚动**：新消息自动滚到底部；流式期间只有已经接近底部时才继续跟随。不在底部时
  右下角出现 `↓` 小 FAB，点击滚到最新消息。
- **错误**：`state.error != null` 时在审批/流式区域上方显示错误横幅，直到宿主清空。

所有组件只读取 `MaterialTheme.colorScheme` / `typography` / `shapes`，没有把颜色写死
在组件里。

## 设计系统：AgentTheme

```kotlin
@Composable
public fun AgentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
)
```

公开的设计 token：

| Token | 值 |
| --- | --- |
| `AgentLightColorScheme` | 品牌蓝 `#1F5AD8`、青绿 secondary `#00696B`、绿松 tertiary `#006C51`，配套 M3 surface/container 色阶 |
| `AgentDarkColorScheme` | 深色背景 `#121318`，亮蓝 primary `#B4C5FF`，青绿/薄荷辅助色 |
| `AgentTypography` | 标题 SemiBold、正文 15sp/22sp、紧凑的 label 字阶 |
| `AgentShapes` | 8 / 12 / 16 / 22 / 28dp 圆角 |
| `AgentAvatar`（internal） | 渐变圆形 + Canvas 机器人脸，用于 header、消息与空状态插画 |

宿主应使用 `AgentTheme` 包裹 `ChatScreen`：

```kotlin
AgentTheme(darkTheme = isSystemInDarkTheme()) {
    ChatScreen(...)
}
```

若宿主已经有自己的 `MaterialTheme`，也可以不包裹；组件会回退到当前主题，只是不会
自动获得品牌色。

## 状态契约

`ChatUiState` 来自 `:feature:chat:api`：

```kotlin
data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestampMillis: Long = 0L,
)

data class PendingToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val isToolRunning: Boolean = false,
    val pendingToolCall: PendingToolCall? = null,
    val error: String? = null,
)
```

宿主需要保证：

1. **顺序**：`messages` 按从旧到新排列。
2. **唯一 id**：每条消息的 `id` 在一次会话内稳定且唯一，`LazyColumn` 用它做 key
   和 `animateItem` 的动画身份。流式 assistant 消息必须复用同一个 `id`，只更新
   `content`。
3. **streaming 生命周期**：发送后置 `isStreaming = true`；完成、失败或取消后置
   `false`。审批期间建议同时设置 `pendingToolCall`，批准后清空它并设置
   `isToolRunning = true`，工具结束后再置 `false`。
4. **审批是阻塞态**：`pendingToolCall != null` 时 Send 会被禁用，避免用户在决策前
   继续发送。
5. **不要在 UI 层再次收集状态**：`ChatScreen` 不接收 `ChatFeature`，也不使用
   `collectAsState`。状态收集由 app/ViewModel 完成。

## 测试 tag

```kotlin
object ChatScreenTestTags {
    const val MESSAGES = "chat_messages"
    const val INPUT = "chat_input"
    const val SEND = "chat_send"
    const val STOP = "chat_stop"
    const val STREAMING = "chat_streaming"
    const val ERROR = "chat_error"
    const val APPROVAL = "chat_approval"
    const val APPROVE = "chat_approve"
    const val DENY = "chat_deny"
    const val SCROLL_TO_BOTTOM = "chat_scroll_to_bottom"
    const val TOOL_RUNNING = "chat_tool_running"

    fun message(id: String): String
}
```

无障碍方面：插画有 `contentDescription`，发送/滚动按钮的图标有说明文本，审批标题使用
heading 语义；装饰性头像和图标不重复播报。

## 集成示例（伪代码）

`settings.gradle.kts` 已经包含 `:feature:chat:ui`。app 侧添加：

```kotlin
dependencies {
    implementation(project(":feature:chat:ui"))
}
```

宿主用 Compose 渲染，并负责 state 收集：

```kotlin
@Composable
fun ChatRoute(chat: ChatFeature) {
    val state by chat.state.collectAsStateWithLifecycle()

    AgentTheme {
        ChatScreen(
            state = state,
            onSend = chat::send,
            onCancel = chat::cancel,
            onApproveToolCall = chat::approveToolCall,
            onDenyToolCall = chat::denyToolCall,
        )
    }
}
```

Activity 需要处理 edge-to-edge/insets 时，`ChatScreen` 内部已经对状态栏、IME 和
导航栏做了 padding；宿主不要再叠加同样的底部 inset。

## 预览

`ChatScreenPreviews.kt` 提供六个 `@Preview`，全部使用 `AgentTheme`：

- `Chat - empty`：欢迎空状态与 suggestion chips；
- `Chat - conversation`：用户/助手/工具结果混合对话；
- `Chat - streaming`：闪烁光标 + 底部 Stop；
- `Chat - tool approval`：审批卡片与 JSON 参数；
- `Chat - tool running`：独立运行进度卡；
- `Chat - dark`：深色主题下的审批场景。

Composable 使用 PascalCase 命名，文件通过
`@Suppress("FunctionName", "ktlint:standard:function-naming")` 兼容 ktlint 的
`function-naming` 规则。

## 构建与测试

```text
.\gradlew.bat :feature:chat:ui:assembleDebug --console=plain
.\gradlew.bat :feature:chat:ui:ktlintCheck --console=plain
.\gradlew.bat :feature:chat:ui:compileDebugAndroidTestKotlin --console=plain
```

`src/androidTest` 中的 `ChatScreenTest` 使用 `createComposeRule` 覆盖：

- 空输入时 Send 禁用；
- 输入文本后点击 Send 回调收到文本且输入框被清空；
- 流式状态显示 Stop，点击后回调 `onCancel`；
- `pendingToolCall` 显示审批卡片，Approve/Deny 分别触发回调；
- `isToolRunning` 显示 `TOOL_RUNNING`，并禁用 Approve/Deny；
- 空状态建议 chip 点击后直接调用 `onSend`。

注意：当前模块未引入 `androidx.compose.ui:ui-test-manifest`（共享 catalog 中没有
对应 alias），因此本 worktree 只验证 androidTest 编译；要在设备/模拟器上运行
Compose 测试，集成方需要按 Compose 测试惯例为 debug 变体提供该测试 manifest。

## 依赖

模块在 Compose BOM `2026.06.01` 下新增两个 versionless 依赖：

```kotlin
implementation("androidx.compose.animation:animation")
implementation("androidx.compose.material:material-icons-core")
```

Send、Build、Check、Close、Warning、KeyboardArrowDown 都是 icons-core 自带图标；
机器人头像和空状态插画完全由 Canvas 绘制。

## 已知限制

- 只负责渲染，不负责发送、重试、Markdown、代码高亮、消息分页或附件。
- `4 tools` 是静态展示 chip，不代表真实工具注册表；模型名 `Cloud LLM` 同样是展示
  文案，没有新增契约字段。
- 工具结果最多显示 8 行；审批参数最多 112dp 高并可纵向滚动。没有复制/剪贴板操作。
- 时间按设备时区显示 `HH:mm`，不显示日期；`timestampMillis == 0` 时隐藏。
- 气泡最大宽度 336–360dp，按手机竖屏优化；平板可后续按窗口宽度调整。
- 流式自动跟随只发生在用户尚未向上滚动时；如果用户主动查看历史，不会被强制拉回
  底部，可用右下角 FAB 返回最新消息。
- 错误只展示文本和图标，不包含重试按钮；重试逻辑由宿主决定。
- 本分支只改动 `feature/chat/ui`；app 的 `MainActivity` 仍按旧签名调用，需在集成
  worktree 更新为新的 `ChatScreen` 参数和 `AgentTheme`。
