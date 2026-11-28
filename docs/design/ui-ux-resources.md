# Aster Agent UI/UX 权威资源清单

- 日期：2026-11-28
- 适用范围：Android 手机、平板、折叠屏；Jetpack Compose + Material 3
- 用途：为 [`ui-audit-and-roadmap.md`](ui-audit-and-roadmap.md) 中的审计结论提供可追溯依据
- 规模：62 条（M3 19、Android 21、参考实现 7、工具 7、灵感与研究 8）
- 优先级定义：
  - **P0**：本轮 UI 子任务直接使用，或修复当前可用性/无障碍问题必须参考
  - **P1**：下一轮自适应、恢复、动效与完整无障碍建设使用
  - **P2**：后续打磨、性能与灵感参考

> 链接说明：以下均指向官方或原始页面，优先使用一级入口而不是易失效的深链。2026-11-28 对 Material Design 3、Mobbin、NN/g、WebAIM 等站点做了 HTTP 抽查；`developer.android.com`、GitHub、Google Play 在部分受限网络需要代理，链接本身仍为标准官方地址。官方信息架构调整时，请从对应一级入口重新检索。

## 1. 使用原则

1. **先规范，后灵感**：组件行为、触控目标、对比度以 Material 3 和 Android 官方文档为准；Dribbble/Mobbin 只用于布局与视觉方向，不作为无障碍依据。
2. **按组件查无障碍页**：Material 3 每个组件都有独立的 accessibility 子页，涉及菜单、对话框、搜索时优先阅读该组件的规范与无障碍要求。
3. **参考实现看代码结构，不直接复制品牌资产**：Jetchat、Reply、Now in Android 用于对照状态管理、自适应布局与测试方式；颜色、图标、字体仍需按本项目品牌重新生成。
4. **每个结论要能落到设备**：TalkBack、200% 字体、平板/折叠屏、预测性返回都必须在真机或模拟器上验收，不能只靠静态代码判断。

## 2. Material Design 3 官方

| # | 资源 | URL | 适用场景 | 优先级 |
|---|---|---|---|---|
| 1 | Material Design 3 官网 | https://m3.material.io/ | 总入口；查组件、样式、基础规范与 M3 Expressive 更新 | P0 |
| 2 | Components | https://m3.material.io/components | 组件选型与规格；对照当前自绘气泡、卡片、菜单是否偏离平台行为 | P0 |
| 3 | Search 组件 | https://m3.material.io/components/search/overview | 首页搜索入口、搜索态、结果与空态设计 | P0 |
| 4 | Dialogs 组件 | https://m3.material.io/components/dialogs/overview | 举报、清空会话、隐私同意对话框的结构与按钮层级 | P1 |
| 5 | Color roles | https://m3.material.io/styles/color/roles | 语义色审计；确认组件只使用 `primary`/`surface`/`onSurface` 等角色，不硬编码 hex | P0 |
| 6 | Color system | https://m3.material.io/styles/color/system/overview | 从品牌色生成 tonal palette；评估 light/dark 主题一致性 | P1 |
| 7 | Dynamic color | https://m3.material.io/styles/color/dynamic-color/overview | Android 12+ 动态取色；评估是否提供品牌色/动态色开关 | P1 |
| 8 | Typography | https://m3.material.io/styles/typography/overview | 字号、行高、层级；大字体下的标题与正文策略 | P0 |
| 9 | Type scale tokens | https://m3.material.io/styles/typography/type-scale-tokens | 对照 `labelSmall`、`bodyLarge`、`titleMedium` 等 token 的使用是否合理 | P1 |
| 10 | Motion 概览 | https://m3.material.io/styles/motion/overview | 页面转场、FAB、列表插入删除的动效语言 | P0 |
| 11 | Motion specs（含 spring tokens） | https://m3.material.io/styles/motion/overview/specs | M3 Expressive 的 spatial/effects spring 参数、时长与 easing token；替代固定 tween | P0 |
| 12 | Applying transitions | https://m3.material.io/styles/motion/transitions/applying-transitions | 前进/后退方向、共享容器变换、转场编排 | P1 |
| 13 | Building with M3 Expressive | https://m3.material.io/blog/building-with-m3-expressive | M3 Expressive 的动效、形状、颜色更新；判断哪些适合当前产品 | P1 |
| 14 | Accessibility overview | https://m3.material.io/foundations/overview/principles | TalkBack、语义、触控目标、焦点顺序的总览 | P0 |
| 15 | Color contrast | https://m3.material.io/foundations/designing/color-contrast | 小字 4.5:1、大字 3:1；审计当前 `outline` 文本对比度 | P0 |
| 16 | Touch targets | https://m3.material.io/foundations/designing/structure | 48x48dp 最小触控目标；检查消息菜单、会话菜单、Header 操作 | P0 |
| 17 | Icon buttons accessibility | https://m3.material.io/components/icon-buttons/accessibility | 图标按钮的 48dp 目标、contentDescription 与嵌套场景 | P0 |
| 18 | Breakpoints | https://m3.material.io/foundations/layout/breakpoints | compact/medium/expanded 断点；平板与折叠屏最大宽度、双栏决策 | P0 |
| 19 | Adaptive design overview | https://m3.material.io/foundations/layout/layout-overview/adaptive-design | 自适应布局原则；从单栏到列表-详情的心智模型 | P0 |

## 3. Android 官方

| # | 资源 | URL | 适用场景 | 优先级 |
|---|---|---|---|---|
| 20 | Material Design 3 in Compose | https://developer.android.com/develop/ui/compose/designsystems/material3 | Compose 主题、`MaterialTheme`、动态色 API、M3 Expressive 组件入口 | P0 |
| 21 | Dynamic colors（Views 文档，含 Compose 指引） | https://developer.android.com/develop/ui/views/theming/dynamic-colors | Android 12+ 动态取色、fallback、品牌色兼容 | P1 |
| 22 | Build adaptive apps | https://developer.android.com/develop/ui/compose/build-adaptive-apps | 单栏/双栏切换、自适应导航、设备形态适配总览 | P0 |
| 23 | Use window size classes | https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes | 计算窗口宽度类别；确定 600/840dp 等布局切换点 | P0 |
| 24 | Canonical layouts | https://developer.android.com/develop/ui/compose/layouts/adaptive/canonical-layouts | 列表-详情、支持面板等成熟布局；下一轮平板双栏参考 | P1 |
| 25 | Adaptive app quality guidelines | https://developer.android.com/docs/quality-guidelines/adaptive-app-quality | 平板/折叠屏质量分级与测试项；作为自适应验收基线 | P0 |
| 26 | Core app quality guidelines | https://developer.android.com/docs/quality-guidelines/core-app-quality | 所有设备的最低 UI/UX 质量要求；发布前检查 | P0 |
| 27 | Set up edge-to-edge（Compose） | https://developer.android.com/develop/ui/compose/system/setup-e2e | 状态栏/导航栏/IME insets；检查聊天输入区与列表底部 | P0 |
| 28 | Add support for predictive back | https://developer.android.com/guide/navigation/predictive-back-gesture | Android 13+ 预测性返回；当前自定义回退栈的改造依据 | P1 |
| 29 | Accessibility in Compose | https://developer.android.com/develop/ui/compose/accessibility | 语义、内容描述、焦点顺序、触控目标 | P0 |
| 30 | Compose accessibility testing | https://developer.android.com/develop/ui/compose/accessibility/testing | 自动化无障碍检查；TalkBack 手动测试清单 | P0 |
| 31 | Compose semantics | https://developer.android.com/develop/ui/compose/accessibility/semantics | `liveRegion`、`heading`、`stateDescription` 等语义；流式消息播报 | P0 |
| 32 | Support user-scalable content | https://developer.android.com/develop/ui/compose/accessibility/scalable-content | 200% 字体、字体缩放与布局回流；大字体验收 | P0 |
| 33 | Testing Compose layouts | https://developer.android.com/develop/ui/compose/testing | Compose UI 测试、语义查询、断言尺寸 | P1 |
| 34 | Compose Preview Screenshot Testing | https://developer.android.com/studio/preview/compose-screenshot-testing | 多设备/多字体/明暗主题截图回归；当前项目尚未配置 | P1 |
| 35 | SearchBar（Compose） | https://developer.android.com/develop/ui/compose/components/search-bar | M3 搜索栏实现；替代临时 `OutlinedTextField` 搜索态 | P0 |
| 36 | Dark theme | https://developer.android.com/develop/ui/views/theming/darktheme | 深色主题配色、系统栏图标、对比度 | P1 |
| 37 | Baseline Profiles overview | https://developer.android.com/topic/performance/baselineprofiles/overview | 首屏与聊天滚动性能；P2 阶段优化启动/卡顿 | P2 |
| 38 | State and Jetpack Compose | https://developer.android.com/develop/ui/compose/state | 状态提升、`remember`/`rememberSaveable` 边界 | P1 |
| 39 | ViewModel overview | https://developer.android.com/topic/libraries/architecture/viewmodel | 配置变更下保留控制器与流式任务；替代 Activity 级 `lifecycleScope` 单例 | P1 |
| 40 | Save UI state in Compose | https://developer.android.com/develop/ui/compose/state-saving | 进程重建、草稿/路由/滚动位置恢复；区分 `rememberSaveable` 与持久层 | P1 |

## 4. 参考实现

| # | 资源 | URL | 适用场景 | 优先级 |
|---|---|---|---|---|
| 41 | android/compose-samples | https://github.com/android/compose-samples | 官方 Compose 样例总入口；按场景挑选，不整包照搬 | P0 |
| 42 | Jetchat | https://github.com/android/compose-samples/tree/main/Jetchat | 聊天列表、消息气泡、输入区、无障碍与深色主题的最佳对照 | P0 |
| 43 | Reply | https://github.com/android/compose-samples/tree/main/Reply | M3 品牌主题、自适应列表-详情、转场与动效 | P1 |
| 44 | JetNews | https://github.com/android/compose-samples/tree/main/JetNews | 列表/详情、响应式布局、状态恢复与测试 | P1 |
| 45 | Jetsnack | https://github.com/android/compose-samples/tree/main/Jetsnack | 自定义设计系统、形状/动效、品牌化组件 | P1 |
| 46 | Now in Android | https://github.com/android/nowinandroid | 模块化、动态色、自适应、截图测试、Baseline Profiles 的生产级参考 | P0 |
| 47 | Material Components Catalog | https://github.com/material-components/material-components-android/tree/master/catalog | 逐组件对照 Material 行为、深色主题与 API 差异 | P1 |

## 5. 工具

| # | 资源 | URL | 适用场景 | 优先级 |
|---|---|---|---|---|
| 48 | Material Theme Builder（Web） | https://m3.material.io/theme-builder | 从品牌 seed 生成 light/dark 语义色、导出 Compose 主题 | P0 |
| 49 | Material Theme Builder（Figma 插件） | https://www.figma.com/community/plugin/1034969338659738588/material-theme-builder | 设计稿与代码共用同一套 token；Figma 需登录 | P1 |
| 50 | Accessibility Scanner | https://play.google.com/store/apps/details?id=com.google.android.apps.accessibility.auditor | 真机扫描触控目标、对比度、内容描述；每个主要页面跑一遍 | P0 |
| 51 | WebAIM Contrast Checker | https://webaim.org/resources/contrastchecker/ | 精确计算前景/背景对比度；验证自定义 `outline` 文本 | P0 |
| 52 | Android Studio Layout Inspector | https://developer.android.com/studio/debug/layout-inspector | 检查 Compose 语义树、实际边界、重组次数；定位 48dp 与遮挡问题 | P0 |
| 53 | Compose Preview | https://developer.android.com/develop/ui/compose/tooling/previews | 多设备、多字体、明暗主题快速预览；提交前截图 | P0 |
| 54 | Accessibility Test Framework for Android | https://github.com/google/Accessibility-Test-Framework-for-Android | 在 instrumentation 中自动检查触控目标、对比度、重复描述 | P1 |

## 6. 灵感与研究

| # | 资源 | URL | 适用场景 | 优先级 |
|---|---|---|---|---|
| 55 | Mobbin：Messaging UI flows | https://mobbin.com/explore/mobile/flows/chatting-sending-messages | 聊天/发消息流程、空态、输入区、消息操作的真实产品样本 | P1 |
| 56 | Mobbin：Communication apps | https://mobbin.com/explore/mobile/app-categories/communication | 通讯类应用的信息架构、会话列表、搜索与设置 | P1 |
| 57 | Dribbble：Chat UI | https://dribbble.com/tags/chat-ui | 气泡、输入区、会话卡片的视觉方向；只取样式，不取交互规范 | P2 |
| 58 | Dribbble：Dark mode | https://dribbble.com/tags/dark-mode | 深色主题的层级、对比与品牌色表现 | P2 |
| 59 | NN/g：Touch targets | https://www.nngroup.com/articles/touch-target-size/ | 触控目标的人因依据；解释为什么 26/34/40dp 不可接受 | P0 |
| 60 | NN/g：10 usability heuristics | https://www.nngroup.com/articles/ten-usability-heuristics/ | 评审搜索、错误提示、恢复、状态可见性等通用原则 | P0 |
| 61 | NN/g：Progressive disclosure | https://www.nngroup.com/articles/progressive-disclosure/ | 设置页、举报流程、工具审批的信息分层 | P1 |
| 62 | NN/g：Dark mode | https://www.nngroup.com/articles/dark-mode/ | 深色模式的可读性、对比与使用场景；避免“纯黑+纯白” | P2 |

## 7. 与本项目审计项的对应关系

| 审计项 | 首要资源 | 辅助资源 |
|---|---|---|
| 48dp 触控目标 | #16 Touch targets、#17 Icon buttons accessibility | #29 Compose accessibility、#59 NN/g touch targets |
| 首页搜索 | #3 Search 组件、#35 Compose SearchBar | #55 Mobbin messaging flows、#60 NN/g heuristics |
| 平板/折叠屏最大宽度 | #18 Breakpoints、#23 Window size classes | #22 Build adaptive apps、#24 Canonical layouts、#43 Reply |
| 大字体 | #32 Support user-scalable content | #8 Typography、#53 Compose Preview |
| TalkBack live region | #31 Compose semantics | #30 Compose accessibility testing、#14 Accessibility overview |
| 预测性返回动画 | #28 Predictive back | #12 Applying transitions、#60 NN/g heuristics |
| 动态色 | #7 Dynamic color、#21 Dynamic colors | #5 Color roles、#48 Theme Builder |
| ViewModel/进程恢复 | #39 ViewModel、#40 Save UI state | #38 State in Compose、#46 Now in Android |
| 举报历史空态/刷新 | #4 Dialogs、#60 NN/g heuristics | #46 Now in Android（状态建模与测试） |
| 加载骨架屏 | #10 Motion、#12 Applying transitions | #46 Now in Android、#53 Compose Preview |
| 对比度 | #15 Color contrast、#51 WebAIM | #5 Color roles、#50 Accessibility Scanner |

## 8. 本轮推荐阅读顺序

1. **先定无障碍底线**：#14 Accessibility overview → #16 Touch targets → #15 Color contrast。
2. **再定 Compose 主题与搜索**：#20 Material 3 in Compose → #48 Theme Builder → #3 Search / #35 SearchBar。
3. **再做自适应**：#18 Breakpoints → #23 Window size classes → #22 Build adaptive apps → #24 Canonical layouts。
4. **最后做动效与恢复**：#11 Motion specs → #28 Predictive back → #39 ViewModel / #40 Save UI state。
5. **实现对照**：Jetchat（聊天 UI）→ Reply（自适应）→ Now in Android（工程化与测试）。

## 9. 维护规则

- 每季度检查一次 Material 3 与 Android 官方链接；信息架构调整后优先保留一级入口。
- 新增资源必须写明“适用场景”和优先级，避免只堆链接。
- 设计灵感链接不得作为无障碍或平台行为依据；相关结论必须回到 Material/Android 官方文档。
- 与代码相关的结论以 `docs/design/ui-audit-and-roadmap.md` 的文件路径和验收项为准。
