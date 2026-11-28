# Aster Agent UI/UX 审计与路线图

- 日期：2026-11-28
- 审计基线：`e1fb547`
- 本轮 UI 子任务：`feat/ui-polish` / `89e135a`（已合并，另含 IME/edge-to-edge 修复）
- 关联资源：[`ui-ux-resources.md`](ui-ux-resources.md)
- 范围：Compose UI（首页、Chat、Settings、Privacy、About、Reports）、主题、导航转场、无障碍与状态恢复；不包含后端、模型质量和安全策略

> **状态口径**：设计文档与 UI 代码均已合并到 master；文中“已实施”条目已经过 27 个 Compose UI 测试、14 个 app instrumentation、11 个 Room 测试以及实机截图检查。P0-6（大字体弹窗滚动）与 P0-7（浅色小字对比度）本轮已补修，但 200% 字体/TalkBack 全流程仍需在发布前人工复核。
>
> **2026-11-28 第三轮**：配置变更保留已落地（`AgentViewModel` 持有控制器），并有“真实流式中 Activity 重建”测试；进程死亡后的恢复仍未实现。Compose UI 测试已增至 35 个，app instrumentation 增至 22 个。

## 1. 结论摘要

| 优先级 | 数量 | 结论 |
|---|---:|---|
| P0 本轮应修 | 7 | 5 项已落地（搜索、48dp、最大宽度、FAB 动效、live region）；2 项已补修（弹窗滚动、主要小字对比度），仅剩 200% 字体人工复核 |
| P1 下一轮 | 5 | 预测性返回、动态色、ViewModel/进程恢复、平板/折叠双栏、TalkBack 完整播报 |
| P2 后续 | 6 | 举报历史刷新、加载骨架屏、M3 Expressive spring、搜索增强、性能/截图测试、折叠屏姿态细节 |

总体判断：

- 视觉方向已经稳定：品牌色 + M3 语义色、圆角气泡、轻量状态条，和聊天产品的心智一致。
- 当前最大的可用性风险不是“好不好看”，而是**可发现性、触控尺寸、平板空间利用和无障碍反馈**；本轮 UI 子任务已经覆盖前三项的主要部分。
- 下一轮应优先处理**配置变更/进程恢复**和**预测性返回**，否则聊天中的流式输出和工具审批在旋转屏幕后会出现“中断/被拒绝”的体验断点。
- 文档中的“现状”同时标注基线与 UI 分支，避免把已修问题和未修问题混在一起。

## 2. 审计方法与口径

1. 静态阅读 `e1fb547` 的 UI/导航/控制器代码，并对照 `89e135a` 的 diff 确认本轮实际改动。
2. 触控尺寸以代码中的 `.size(...)`、`defaultMinSize(...)` 和 Material 组件默认最小交互尺寸为准；最终仍需 Layout Inspector/Accessibility Scanner 复测。
3. 对比度按 WCAG 相对亮度公式计算，文本阈值 4.5:1（小字）、3:1（大字/非文本 UI）。
4. 未在本 worktree 运行设备测试；本文的“验收”是合并门禁，不是已完成证明。
5. 资源编号（如 #16、#31）对应 [`ui-ux-resources.md`](ui-ux-resources.md) 的表格序号。

## 3. 本轮 UI 子任务：已实施项

| 项目 | 已实施内容 | 证据 | 明确边界 |
|---|---|---|---|
| 首页搜索 | Header 增加搜索按钮；展开 `OutlinedTextField`；按标题和 preview 大小写不敏感过滤；无结果空态；清除/关闭；查询用 `rememberSaveable` 保留 | `ConversationListScreen.kt`、`ChatScreenTestTags.kt`、`values/strings.xml`、`values-zh-rCN/strings.xml`；测试 `searchFiltersByTitleAndPreviewIgnoringCase`、`clearingSearchRestoresFullListAndSearchCanBeClosed`、`searchShowsEmptyStateWhenNothingMatches` | 只搜标题 + preview，不是全量消息全文；无结果计数、无最近搜索 |
| 48dp 触控目标 | 消息菜单 26dp → 48dp；会话菜单 34dp → 48dp；Chat Header 溢出 40dp → 48dp；返回、搜索、设置、发送、停止、审批、对话框按钮补 `defaultMinSize(minHeight = 48.dp)` | `ChatMessageItem.kt`、`ConversationListScreen.kt`、`ChatScreen.kt`、`ToolApprovalCard.kt`、`PrivacyConsentDialog.kt`、`SettingsScreens.kt`；测试 `homeActionsMeetMinimumTouchTargets`、`headerApprovalAndMessageActionsMeetMinimumTouchTargets` | 只保证显式改造的控件；仍需用 Scanner 扫全部可点击节点（尤其自绘 `Row.clickable`） |
| 响应式最大宽度 | 新增 `CenteredContent`；列表/设置/隐私/关于/举报最大 720dp，聊天记录与输入区最大 840dp；手机仍占满宽度 | `AdaptiveLayout.kt`、`ConversationListScreen.kt`、`ChatScreen.kt`、`SettingsScreens.kt`、`ReportsScreen.kt` | 只做最大宽度，不是双栏；Header 仍是全宽，平板端标题/操作与内容列可能不对齐 |
| FAB 动效 | 首页 FAB 首次组合后以淡入 + 上滑进入（220ms），退出 120ms | `ConversationListScreen.kt` 的 `AnimatedVisibility` | 不是“滚动隐藏/出现”；未使用 M3 spring；未单独验证系统“动画关闭” |
| TalkBack live region | 错误条 `Assertive`，流式状态条 `Polite`；状态变化可被读屏播报 | `ChatScreen.kt` 的 `semantics { liveRegion = ... }` | 只覆盖错误条和流式条；助手回复完成、Header 状态 pill、工具审批结果尚未播报 |

> 合并前请把上表的“已实施”改成“已合并”并补上验收记录；不要在 `89e135a` 尚未进入目标分支时对外宣称功能已发布。

## 4. 逐项审计

### 4.1 P0：本轮应修

#### P0-1 触控目标 48dp（已实施，待验收）

- **现状**：基线中消息菜单 `26.dp`（`ChatMessageItem.kt`）、会话菜单 `34.dp`（`ConversationListScreen.kt`）、Chat Header 溢出按钮 `40.dp`（`ChatScreen.kt`），均低于 Material/Android 的 48dp 建议。`89e135a` 已改为 48dp，并给主要文字按钮补了 48dp 最小高度；新增测试断言高度。
- **影响**：手部震颤、单手操作、戴手套或大屏远距离点击时误触率明显升高；Accessibility Scanner 会把小于 48dp 的目标标为问题。26dp 只有建议值的约一半，是明确的发布级缺陷。
- **建议实现**：保持图标视觉尺寸 16–20dp，但点击区域至少 48×48dp；优先用 `.size(48.dp)` 或 `Modifier.minimumInteractiveComponentSize()`；列表项右侧菜单要确认不会与整行点击冲突；给 `IconButton`/`TextButton` 增加宽高双维度测试，而不只测高度。
- **涉及文件**：`feature/chat/ui/src/main/kotlin/com/example/agent/feature/chat/ui/ChatMessageItem.kt`、`ConversationListScreen.kt`、`ChatScreen.kt`、`ToolApprovalCard.kt`、`PrivacyConsentDialog.kt`、`SettingsScreens.kt`、`ChatScreenTest.kt`、`ConversationListScreenTest.kt`
- **验收**：所有可点击/可聚焦节点 ≥48×48dp；Accessibility Scanner 无 touch target 警告；`homeActionsMeetMinimumTouchTargets` 与 `headerApprovalAndMessageActionsMeetMinimumTouchTargets` 通过。
- **参考**：#16、#17、#29、#59。

#### P0-2 首页搜索（已实施，待验收）

- **现状**：基线没有任何搜索入口或查询状态；会话多时只能滚动查找。`89e135a` 新增 Header 搜索按钮、搜索框、大小写不敏感过滤、无结果空态、清除/关闭，并把查询保存在 `rememberSaveable` 中。
- **影响**：会话数量增长后，找回历史对话的成本高；没有搜索也会让“最近会话”列表的扩展性变差。
- **建议实现**：保留现有标题 + preview 过滤作为第一版；若仓储层支持，再评估消息全文检索（Room FTS）。搜索框应声明 `ImeAction.Search`、清除按钮有内容描述；结果变化时可用 polite live region 播报“N 个结果”，但不要每输入一个字符都播报。
- **涉及文件**：`ConversationListScreen.kt`、`ChatScreenTestTags.kt`、`feature/chat/ui/src/main/res/values/strings.xml`、`values-zh-rCN/strings.xml`、`ConversationListScreenTest.kt`
- **验收**：标题/preview 均可命中且忽略大小写；无结果有空态；清除后恢复全量；关闭搜索后列表恢复；旋转屏幕后查询仍在；TalkBack 能读出搜索框、清除按钮和结果数量。
- **参考**：#3、#35、#55、#60。

#### P0-3 平板/折叠屏最大宽度（已实施，待验收）

- **现状**：基线所有主页面 `fillMaxWidth()`，在 800dp+ 平板上正文行长过大，消息气泡被拉到屏幕两侧。`89e135a` 新增 `CenteredContent`，列表/次级页面 720dp、聊天 840dp；手机宽度不变。
- **影响**：平板上阅读行长超过可读范围，聊天上下文与输入区距离过远；折叠屏展开后同样显得空。仅做最大宽度能解决“拉伸”，但不能解决“空间浪费”和列表/聊天来回切换的上下文丢失。
- **建议实现**：本轮先保证 720/840dp 居中；下一轮根据 `WindowSizeClass` 在 expanded 宽度使用列表-详情双栏（列表约 360dp + 聊天区），并让 Header 内部内容与内容列对齐。折叠屏还要考虑铰链/姿态，不要只按屏幕宽度判断。
- **涉及文件**：`AdaptiveLayout.kt`、`ConversationListScreen.kt`、`ChatScreen.kt`、`SettingsScreens.kt`、`ReportsScreen.kt`、`AgentApp.kt`
- **验收**：360dp 手机布局与基线一致；720dp/840dp 内容不被拉伸且居中；平板横竖屏切换不丢状态；双栏为 P1 项，本轮不宣称已完成。
- **参考**：#18、#22、#23、#24、#43。

#### P0-4 FAB 动效（已实施，待验收）

- **现状**：基线 FAB 首帧直接出现，没有进入动效；`89e135a` 用 `AnimatedVisibility` 在首次组合后淡入 + 上滑，220ms 进入、120ms 退出。
- **影响**：首帧突变会让首页显得“跳一下”；这是观感问题，不影响核心任务，因此不应挤占 P1 的恢复/返回改造。
- **建议实现**：保留轻量进入动效；本轮不扩展到滚动隐藏。后续可换成 M3 spatial spring，并确保系统“动画时长 0”时立即可见；不要给 FAB 增加无限循环或过度弹跳。
- **涉及文件**：`ConversationListScreen.kt`
- **验收**：冷启动首页 FAB 只进入一次；旋转/重组不重复播放；关闭系统动画后无长时间空白；不遮挡列表最后一项（现有 bottom padding 120dp）。
- **参考**：#10、#11、#12。

#### P0-5 TalkBack live region（已实施，范围有限）

- **现状**：基线没有 `liveRegion` 语义；错误条和流式状态变化不会被读屏主动播报。`89e135a` 给错误条加 `Assertive`、给流式条加 `Polite`。
- **影响**：视障用户发送消息后不知道是否仍在生成、是否失败；工具审批状态变化也可能错过。若每个 token 都播报，会造成严重噪音，因此必须控制粒度。
- **建议实现**：保留错误 `Assertive`，流式状态 `Polite`；助手回复完成时只播报一次“回复已完成/失败”，不要播报 token；Header 的状态 pill 可用 `stateDescription` 或独立 polite 节点；工具审批结果给一次确认播报。用 TalkBack 验证不重复、不打断用户当前焦点。
- **涉及文件**：`ChatScreen.kt`、`ChatMessageItem.kt`、`ToolApprovalCard.kt`
- **验收**：发送后读出“正在生成”；完成后只播报一次；失败/错误可被读出；快速连续 token 不产生逐字播报；打开菜单/审批按钮仍可正常聚焦。
- **参考**：#31、#30、#14。

#### P0-6 大字体与弹窗滚动（未完成）

- **现状**：`89e135a` 已把 Chat Header 标题/副标题放宽到 2 行并加省略，但 `ReportDialog` 的内容是一个不可滚动的 `Column`，包含 5 个举报原因、说明和输入框；`PrivacyConsentDialog` 的正文也是普通 `Column`；`EmptyReports` 没有滚动容器。项目没有 fontScale 2.0 的截图/测试证据。
- **影响**：200% 字体、横屏或小屏上，举报对话框的底部按钮/输入框可能被挤出屏幕；用户无法完成举报或首次隐私同意。大字体是系统级无障碍设置，属于高优先级可用性问题。
- **建议实现**：给 `AlertDialog` 的 `text` 内容加 `Modifier.verticalScroll(rememberScrollState())` 和 `heightIn(max = ...)`；不要把按钮放进滚动区；检查 Header 在 200% 下状态 pill、标题、菜单的挤压顺序；为 `fontScale = 1.0/1.3/2.0` 增加 Compose Preview/截图用例；正文不要用固定高度。
- **涉及文件**：`ChatScreen.kt`（`ReportDialog`、清空/关于对话框）、`PrivacyConsentDialog.kt`、`ReportsScreen.kt`（`EmptyReports`）、`ChatScreenPreviews.kt`
- **验收**：200% 字体下举报、隐私同意、清空确认的标题/正文/按钮均可到达；内容可滚动且按钮始终可见；无文字截断导致的语义丢失；横屏手机同样通过。
- **参考**：#32、#8、#53、#60。

#### P0-7 浅色主题小字对比度（未完成）

- **现状**：`AgentLightColorScheme.outline = #757780`，被用作时间戳、会话时间、设置页脚等小字颜色。按 WCAG 计算：
  - `outline` on `surface` `#FAF9FE` = **4.26:1**
  - `outline` on `surfaceContainerLow` `#F4F3FA` = **4.05:1**
  - `outline` on `surfaceContainer` `#EEEDF4` = **3.84:1**
  均低于小字 4.5:1；深色主题同一组约为 5.4–5.9:1，可以通过。
- **影响**：低视力用户在浅色模式下难以读取时间、页脚和次要说明；这也是当前主题最明确的 WCAG AA 失败点。`outline` 作为边框/分隔线只需要 3:1，作为文字则不够。
- **建议实现**：正文/时间/页脚改用 `onSurfaceVariant`（浅色约 8.97:1），`outline` 只用于边框和非文本图形；若必须保留浅色 outline 文本，则把颜色加深到至少 4.5:1。新增纯 Kotlin 的 WCAG 对比度单测，覆盖 light/dark 的 `onSurface`/`onSurfaceVariant`/`outline` 与 surface 组合；用 WebAIM 复核。
- **涉及文件**：`AgentTheme.kt`、`ChatMessageItem.kt`、`ConversationListScreen.kt`、`SettingsScreens.kt`、`ReportsScreen.kt`
- **验收**：浅色/深色所有小字 ≥4.5:1，大字/图标 ≥3:1；时间戳在聊天和会话列表中清晰可读；对比度测试进入 CI。
- **参考**：#15、#51、#5、#50。

### 4.2 P1：下一轮

#### P1-1 预测性返回动画（未完成）

- **现状**：`AndroidManifest.xml` 已设置 `android:enableOnBackInvokedCallback="true"`，但 `AgentApp.kt` 仍用 `BackHandler` + `AnimatedContent` 固定 `tween(260/200)`；没有 `PredictiveBackHandler`，也没有把手势进度映射到转场。
- **影响**：Android 13+ 用户从边缘慢滑时看不到“将返回到哪里”的预览，松手后才播放固定动画；与系统手势预期不一致，严重时出现系统动画和自定义动画叠加。
- **建议实现**：优先迁移到 Navigation Compose 的预测性返回支持；若保留自定义回退栈，使用 `PredictiveBackHandler` 读取 `BackEventCompat.progress`/`swipeEdge`，驱动当前页位移/缩放和下一页淡入；手势取消要回弹，提交后才 `pop()`；为 API 33/34/35 和 3 键导航提供回退。
- **涉及文件**：`app/src/main/AndroidManifest.xml`、`app/src/main/kotlin/com/example/agent/app/AgentApp.kt`、`app/src/androidTest/kotlin/com/example/agent/app/AppNavigationInstrumentedTest.kt`、`gradle/libs.versions.toml`（如引入 Navigation Compose）
- **验收**：API 35 手势导航下慢滑，当前页跟随手指移动并露出目标页；取消回弹且不改变回退栈；提交后只导航一次；3 键导航/旧版本仍正常。
- **参考**：#28、#12、#60。

#### P1-2 动态色（未完成，需产品决策）

- **现状**：`AgentTheme` 只有固定的 `AgentLightColorScheme`/`AgentDarkColorScheme`，通过 `isSystemInDarkTheme()` 切换；没有调用 `dynamicLightColorScheme`/`dynamicDarkColorScheme`，也没有开关。
- **影响**：Android 12+ 用户无法获得 Material You 个性化；但当前品牌蓝/青配色是产品识别的一部分，直接强制动态色可能破坏品牌一致性。
- **建议实现**：增加 `dynamicColor: Boolean = false` 参数和设置项（或至少记录“保持品牌色”的产品决策）；开启时在 `Build.VERSION.SDK_INT >= S` 使用动态 scheme，失败/旧版本回退固定色；用 Theme Builder 检查动态色的对比度；不要让动态色影响语义错误色。
- **涉及文件**：`AgentTheme.kt`、`MainActivity.kt`（主题调用）、`SettingsScreens.kt`（如加开关）、`AgentApp.kt`
- **验收**：开关切换后 light/dark 都正确；API 31+ 生效、API 26–30 回退；动态色下对比度仍达标；关闭时与当前品牌视觉一致。
- **参考**：#7、#21、#5、#48。

#### P1-3 ViewModel/进程恢复（配置变更已完成，进程死亡未完成）

- **现状**：`MainActivity` 用 `lifecycleScope` 创建 `ConversationListController` 和每个会话的 `ChatController`，没有 ViewModel/SavedStateHandle；`ChatController` 在 `init` 中从 Room 重新 hydrate，并把未完成的工具调用自动 `deny("Interrupted before approval")`。ChatScreen 的输入草稿和回退栈用 `rememberSaveable`，但流式任务、待审批队列和生成中的助手消息不在保存范围。
- **影响**：旋转屏幕会取消当前流式请求，用户看到回复中断；未审批的工具调用会被当作“被打断”拒绝；进程死亡后路由/草稿可能恢复，但运行中的任务无法继续，容易让用户重复发送或误以为工具已执行。
- **建议实现**：为会话引入 ViewModel（或保留式 state holder），把发送/流式/审批状态从 Activity 提升；把 run、消息 delta、pending approval 持久化到 Room（至少记录终态和可恢复标记）；配置变更只重建 UI，不取消任务；进程死亡后明确显示“上次生成已中断，可重试”，不要静默 auto-deny；用 `SavedStateHandle` 只存路由/草稿等小状态。
- **涉及文件**：`MainActivity.kt`、`ControllerChatFeatureProvider.kt`、`feature/chat/impl/.../ChatController.kt`、`ConversationListController.kt`、`core/application/.../SendMessageUseCase.kt`、`adapter/storage-room/...`、`AgentApp.kt`
- **验收**：流式生成中旋转屏幕，任务继续或可恢复且不重复发送；pending tool call 旋转后仍可审批；进程死亡后页面明确提示中断并可重试；回退栈/草稿恢复；Room 中不出现重复助手消息。
- **参考**：#39、#40、#38、#46。

#### P1-4 平板/折叠双栏与 Header 对齐（未完成）

- **现状**：`89e135a` 只做了 720/840dp 最大宽度；首页、设置、聊天仍单栏，Header 仍全宽。没有 `WindowSizeClass`/`currentWindowAdaptiveInfo()`，也没有折叠屏 `FoldingFeature` 处理。
- **影响**：平板 expanded 宽度下仍有大量留白，列表到聊天需要整页切换，失去“边看列表边聊”的效率；Header 操作在屏幕两端、内容在中间，视觉上脱节。折叠屏铰链可能压住内容。
- **建议实现**：引入 Material 3 adaptive/WindowSizeClass；expanded 使用列表-详情双栏（左侧会话列表约 360dp，右侧 Chat），medium 可保持单栏但加宽内容；把 Header 的内部 Row 包进 `CenteredContent` 与内容列对齐；折叠屏读取 `FoldingFeature`，避免内容跨铰链；双栏切换时保留当前会话和滚动位置。
- **涉及文件**：`AdaptiveLayout.kt`、`ConversationListScreen.kt`、`ChatScreen.kt`、`AgentApp.kt`、`feature/chat/ui/build.gradle.kts`（adaptive 依赖）、`MainActivity.kt`
- **验收**：840dp 宽度出现双栏；600–839dp 单栏且内容居中；折叠/展开不丢当前会话；Header 与内容列左对齐；手机布局无回归。
- **参考**：#18、#22、#23、#24、#43、#46。

#### P1-5 TalkBack 完整播报与语义（部分完成）

- **现状**：错误条和流式条已有 live region；但 `AgentStatusPill` 的 Online/Thinking/Approval/Running 变化没有语义播报，助手消息完成也没有“回复完成”提示；消息行的 role/time/menu 与气泡文本可能被拆成多个焦点。
- **影响**：读屏用户只知道“正在生成”，不知道何时结束；工具审批结果可能被错过；消息操作菜单的可发现性依赖读屏遍历。
- **建议实现**：给状态 pill 增加 `stateDescription`/polite live region；回复完成只播报一次，失败用 assertive；消息气泡保持文本可读，但把装饰性 role dot、时间分隔符标为 `clearAndSetSemantics {}` 或 `contentDescription = null`；菜单按钮保留“更多操作”描述；用 TalkBack 逐页走查并记录播报顺序。
- **涉及文件**：`ChatScreen.kt`、`ChatMessageItem.kt`、`ToolApprovalCard.kt`、`ChatScreenTest.kt`
- **验收**：发送→生成→完成/失败的播报链完整且不重复；审批通过/拒绝有确认；消息菜单可聚焦可操作；无逐 token 噪音。
- **参考**：#31、#30、#29、#14。

### 4.3 P2：后续

#### P2-1 举报历史空态/刷新（空态已实现，刷新缺失）

- **现状**：`ReportsScreen` 有空态（图标、标题、说明，`REPORTS_EMPTY`），但列表通过 `remember(route) { onLoadReports() }` 一次性读取；没有 loading/error/refresh，`LocalContentReportStore.read()` 读取失败会返回空列表，无法区分“没有举报”和“读取失败”。
- **影响**：用户停留在举报页时，新提交的举报不会自动出现；读取异常被伪装成空态，无法重试；没有手动刷新入口。
- **建议实现**：用 `ReportsUiState(isLoading, reports, error)` 建模；`read()` 返回成功/失败而不是吞异常；提供顶部刷新或下拉刷新；重新进入路由时刷新；空态与错误态分开；如后续上报后端，改为 repository Flow。
- **涉及文件**：`ReportsScreen.kt`、`AgentApp.kt`、`LocalContentReportStore.kt`、`ReportsScreenTest.kt`
- **验收**：空态/错误态/加载态可区分；下拉或按钮刷新后新举报可见；读取失败有重试；屏幕旋转不丢列表。
- **参考**：#4、#60、#46。

#### P2-2 加载骨架屏（未完成）

- **现状**：首页 loading 是居中 `CircularProgressIndicator`；Chat 在 hydrate 前先显示空态（可能闪一下“还没有消息”）；Reports 没有 loading。没有骨架屏。
- **影响**：首屏有布局跳动和“空态闪现”，慢设备/冷启动时显得不稳定；用户不知道是在加载还是真的没有内容。
- **建议实现**：为会话列表、聊天记录、举报列表增加与最终布局同形的 skeleton；延迟 150ms 显示，避免快速加载时闪烁；支持静态占位/低动态版本，遵循系统动画时长设置；加载完成后淡出。
- **涉及文件**：`ConversationListScreen.kt`、`ChatScreen.kt`、`ReportsScreen.kt`、`ChatEmptyState.kt`
- **验收**：冷启动不出现空态闪现；骨架与真实行高接近，切换无大幅跳动；动画关闭时仍可用；加载失败显示错误而非永久骨架。
- **参考**：#10、#12、#46、#53。

#### P2-3 M3 Expressive spring 动效（未完成）

- **现状**：页面转场、FAB 都使用固定 `tween`；没有使用 M3 Expressive 的 spatial/effects spring token。
- **影响**：动效可用但偏机械；与最新 M3 组件的物理感动效不一致；不是功能缺陷。
- **建议实现**：按元素尺寸选择 spatial/effects spring；页面转场保持可中断、可反向；FAB/列表插入删除先小范围试点；用系统动画缩放做降级；不要为了动效牺牲滚动性能。
- **涉及文件**：`AgentApp.kt`、`ConversationListScreen.kt`、`ChatScreen.kt`、`ChatMessageItem.kt`
- **验收**：转场可被下一次手势中断；低端机无明显掉帧；动画关闭时行为正确；与 M3 组件动效观感一致。
- **参考**：#10、#11、#12、#13。

#### P2-4 搜索增强（未完成）

- **现状**：当前只搜标题 + preview；字符串写的是“按标题或消息搜索”，但 preview 只是消息摘要，不是全文；没有结果计数、关键词高亮、最近搜索或搜索历史。
- **影响**：用户可能以为能搜到历史消息全文，结果不符预期；结果多时缺少数量反馈；重复搜索成本高。
- **建议实现**：先明确产品口径：若只搜标题/preview，改文案；若做全文，使用 Room FTS 并处理索引迁移；增加结果计数（polite 播报）、关键词高亮、最近搜索（DataStore，可清除）；不要默认上传搜索词。
- **涉及文件**：`ConversationListScreen.kt`、`values/strings.xml`、`values-zh-rCN/strings.xml`、`adapter/storage-room/.../ConversationDao.kt`、`ConversationListController.kt`
- **验收**：文案与能力一致；结果计数准确；全文搜索有性能上限和空态；最近搜索可关闭/清除；无隐私回归。
- **参考**：#3、#35、#55。

#### P2-5 性能与视觉回归基线（未完成）

- **现状**：项目没有 Baseline Profiles，也没有 Compose 截图测试；UI 回归主要靠 instrumentation 断言和人工看屏。
- **影响**：冷启动、聊天长列表滚动的卡顿缺少量化基线；平板/大字体/深色主题的视觉回归容易漏。
- **建议实现**：为关键路径生成 Baseline Profiles；按当前 AGP 版本选择受支持的 Compose Preview Screenshot Testing 方案（AGP 8.13 与 9.5 test suites 的配置不同，先查官方兼容表）；在 CI 保存手机/平板、light/dark、fontScale 1.0/2.0 的基准图。
- **涉及文件**：`app/build.gradle.kts`、`gradle/libs.versions.toml`、`feature/chat/ui/src/main/kotlin/.../ChatScreenPreviews.kt`、CI 配置
- **验收**：首屏/聊天滚动有可对比的 Macrobenchmark 数据；截图差异能在 CI 阻断；基准图覆盖关键页面与状态。
- **参考**：#34、#37、#46、#53。

#### P2-6 折叠屏姿态、横屏与刘海细节（未完成）

- **现状**：目前按窗口宽度做最大宽度，没有处理 `FoldingFeature` 的铰链/桌面模式，也没有针对刘海、横屏、分屏的专门布局；Header 和输入区依赖 `statusBarsPadding`/`navigationBarsPadding`。
- **影响**：折叠屏半折叠或横屏时，内容可能跨铰链、被刘海遮挡，输入区与键盘的配合也可能变差。
- **建议实现**：读取 `WindowLayoutInfo`/`FoldingFeature`，在铰链处分割内容或留白；使用 `displayCutout` inset；横屏聊天考虑双栏或更紧凑的 Header；在分屏 50/50 下验证 48dp 与最大宽度。
- **涉及文件**：`MainActivity.kt`、`AgentApp.kt`、`ChatScreen.kt`、`ConversationListScreen.kt`、`AdaptiveLayout.kt`
- **验收**：折叠/展开、桌面模式、横屏、分屏下无内容被铰链/刘海遮挡；输入区不被键盘遮挡；触控目标仍 ≥48dp。
- **参考**：#18、#22、#23、#27、#43。

## 5. 验收标准

### 5.1 自动化门禁

在合并 `feat/ui-polish` 后，于目标分支运行：

```powershell
.\gradlew.bat :feature:chat:ui:connectedDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat check
```

通过标准：

- `:feature:chat:ui` 的搜索、触控目标、列表/聊天 UI 测试全部通过。
- `:app` 的多级导航、隐私同意、举报历史 instrumentation 测试全部通过。
- detekt/ktlint/架构测试无新增失败。
- 建议新增：
  - fontScale 2.0 的 `ReportDialog`/`PrivacyConsentDialog` 可滚动测试；
  - `SemanticsProperties.LiveRegion` 断言（错误条 Assertive、流式条 Polite）；
  - 颜色对比度纯 Kotlin 单测（light/dark 的文本组合 ≥4.5:1）；
  - 840dp 宽度下内容最大宽度断言；
  - 搜索旋转后查询保留的测试。
- 注意：项目当前未配置 Compose 截图测试；不要直接套用不兼容 AGP 版本的插件。先按 #34 的官方兼容说明选型，本轮可用 Compose Preview 手工截图替代。

### 5.2 设备与配置矩阵

| 设备/配置 | 用途 | 必测项 |
|---|---|---|
| Pixel 7 / API 35（或同等 1080p 手机） | 主验收机 | 搜索、48dp、对话流、TalkBack、预测性返回、深浅色 |
| API 26 模拟器 | 最低版本回退 | 启动、聊天、对话框、无动态色/预测性返回时的行为 |
| Pixel Tablet / API 35（或 10 英寸平板模拟器） | 大屏 | 720/840dp 最大宽度、横竖屏、双栏（P1）、分屏 |
| 7.6" Foldable 模拟器 / API 35 | 折叠屏 | 折叠/展开、铰链、桌面模式、内容不跨 hinge |
| 手机横屏 + 200% 字体 | 极端布局 | 举报/隐私对话框滚动、Header 不挤压、按钮可达 |
| 深色模式 + 200% 字体 | 无障碍组合 | 对比度、时间戳、状态 pill、输入区 |

补充：显示大小 1.3x、RTL（阿拉伯语/希伯来语）、三键导航各跑一次；TalkBack 与 Switch Access 至少各走一遍主流程。

### 5.3 截图清单

每个状态至少一张，建议放在 PR 附件或 `docs/design/evidence/2026-11-28/`（本任务未生成截图，不得伪造）：

| 页面 | 状态 | 设备/配置 |
|---|---|---|
| 首页 | 空态、列表、搜索展开、搜索无结果、加载 | 手机 light/dark；平板 840dp |
| Chat | 空态建议、流式生成、工具审批、错误条、长消息、举报对话框 | 手机 light/dark；fontScale 2.0 |
| Settings | 默认、清空确认 | 手机 light/dark；平板 |
| Privacy / About | 默认、托管政策入口 | 手机；fontScale 2.0 |
| Reports | 空态、列表、加载/错误（实现后） | 手机；平板 |
| 导航 | 首页→Chat→返回、设置→举报、预测性返回中间帧 | API 35 手势导航 |

### 5.4 P0 逐项验收清单

- [ ] **48dp**：消息菜单、会话菜单、Header 返回/搜索/设置/溢出、发送/停止、审批/拒绝、对话框按钮全部 ≥48×48dp；Scanner 无警告。
- [ ] **搜索**：标题/preview 大小写不敏感命中；无结果空态；清除/关闭正确；旋转保留查询；TalkBack 可读搜索框与结果数。
- [ ] **最大宽度**：手机 360dp 无回归；720/840dp 内容居中且不被拉伸；Header 与内容列对齐（P1 双栏不阻塞本轮）。
- [ ] **FAB**：首次进入只播放一次；动画关闭时立即可见；不遮挡最后一项。
- [ ] **live region**：错误/流式状态可播报；完成只播报一次；无逐 token 噪音；审批结果可确认。
- [ ] **大字体**：fontScale 2.0 下举报/隐私/清空对话框可滚动，按钮始终可达；无关键文本裁切。
- [ ] **对比度**：浅色/深色小字 ≥4.5:1，大字/图标 ≥3:1；时间戳与页脚使用达标颜色。
- [ ] **回归**：`connectedDebugAndroidTest`、`check` 全部通过；截图与基线一致。

### 5.5 合并门禁

1. 将 `89e135a` 合入目标分支，确认 `docs/design-resources` 只新增文档、不动代码。
2. 在目标分支复跑 5.1 的命令，记录设备/API/结果。
3. 完成 5.3 截图，更新本文第 3 节状态为“已合并/已验收”。
4. 未完成项保持 P1/P2，不得在 release notes 中写成已完成。
5. 如产品决定“保持品牌色、不启用动态色”，在 P1-2 记录决策和理由，而不是默认宣称支持 Material You。

## 6. 建议实施顺序

1. **本轮收尾**：P0-6 大字体/弹窗滚动、P0-7 对比度；补齐 P0 验收截图与测试。
2. **下一轮前半**：P1-3 ViewModel/进程恢复、P1-1 预测性返回；这两项直接影响聊天主流程的可信度。
3. **下一轮后半**：P1-4 平板/折叠双栏、P1-5 TalkBack 完整播报；P1-2 动态色按产品决策排期。
4. **后续打磨**：P2-1 举报刷新、P2-2 骨架屏、P2-3 spring 动效、P2-4 搜索增强、P2-5 性能/截图基线、P2-6 折叠屏细节。

## 7. 风险与待决策

| 决策 | 选项 | 建议 |
|---|---|---|
| 动态色 | 强制 / 可选 / 不做 | 可选，默认关闭以保品牌；记录决策 |
| 平板布局 | 仅最大宽度 / 双栏 | 下一轮做双栏；本轮先验收最大宽度 |
| 预测性返回 | 迁移 Navigation Compose / 自研 `PredictiveBackHandler` | 若近期还要扩展路由，优先 Navigation Compose；否则自研并加测试 |
| 进程恢复 | 仅配置变更 / 进程死亡也恢复 | 至少配置变更不打断流式；进程死亡明确提示中断 |
| 搜索范围 | 标题+preview / 全文 | 先统一文案；全文检索单独立项，避免临时索引 |
| 动效 | 固定 tween / M3 spring | 先保留稳定 tween，P2 再换 spring，避免本轮引入不确定性 |

## 8. 明确未完成/未验证

- 没有在本 worktree 运行 `connectedDebugAndroidTest`；`89e135a` 的测试通过与否需在 UI 分支或合并后确认。
- 没有生成 200% 字体、平板、折叠屏、TalkBack 的截图或录屏。
- 没有实现动态色、预测性返回、ViewModel/进程恢复、双栏、举报刷新、骨架屏。
- 没有修改任何代码、Gradle 或其他文档；本文只描述现状、建议与验收标准。
