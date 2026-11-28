# 实机验证记录

- 日期：2026-11-28
- 设备：Xiaomi `M2012K11AC`，Android 13 / API 33
- 连接：`adb devices` 可见，`transport_id` 正常
- 测试方式：instrumentation（MIUI 禁止 `adb shell input` 注入事件）

## 1. 真实 LLM API（宿主机）

Provider：硅基流动 `https://api.siliconflow.cn/v1`  
Model：`XingChenAGI/Xing4.1-Preview`

非流式：

```text
HTTP 200
finish_reason = stop
usage = prompt 9 / completion 335 / total 344
```

流式：

```text
content chunks = 9
[DONE] = true
joined = "Hello! It's great to meet you."
```

说明：该模型会先返回 `delta.reasoning_content`，再返回 `delta.content`。Adapter 只消费 `content`，符合当前 UI 需求。

## 2. 实机 UI + 真实 API + Room

测试：`RealChatInstrumentedTest`（2 个用例）

```text
Starting 2 tests on M2012K11AC - 13
Finished 2 tests on M2012K11AC - 13
BUILD SUCCESSFUL in 22s
```

验证内容：

- 普通多轮：Compose 输入 → 真实 API 流式完成 → Room 有非空 ASSISTANT 消息。
- 工具闭环：输入 “What time is it? Use the get_current_time tool.” → 审批卡片 → Approve → 工具执行 → Room 有 TOOL 消息 → tool result 回传模型 → 第二次流式生成最终回答。
- 无 `ERROR` 横幅，审批卡消失后不再残留 “Running tool”。
- UI 亮色/暗色均已在设备截屏检查：空状态、Header、suggestion chips、输入栏、主题切换正常。

安全：测试使用本地 `local.properties` 的 Key；Key 未提交。该测试默认跳过，必须显式传：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealChatInstrumentedTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"
```

## 3. Room instrumentation

```text
Starting 11 tests on M2012K11AC - 13
Finished 11 tests on M2012K11AC - 13
BUILD SUCCESSFUL in 13s
```

覆盖：

- append/load 顺序、空会话、多 conversation 隔离。
- tool call 元数据持久化（`toolCallId` / `toolCallsJson`）。
- v1 → v2 迁移：旧消息保留，新列默认 `NULL`，schema 校验通过。
- v1 → v3 迁移：会话 `title` / `updatedAt` / `preview` 新列。
- 会话摘要排序、标题首条获胜、无可见消息的空会话过滤。

## 3.1 Compose UI instrumentation

```text
Starting 43 tests on M2012K11AC - 13
Finished 43 tests on M2012K11AC - 13
BUILD SUCCESSFUL
```

覆盖：发送/禁用态、流式取消、审批卡片、工具运行态、工具风险标签、隐私同意、清空会话确认、AI 回复举报、空状态建议、会话列表/删除、搜索过滤/清空/无结果、48dp 触控目标、Settings/Privacy/About、举报历史、长工具结果展开/复制、失败重试、Markdown 渲染、BYOK 模型设置页与未配置引导。

## 3.1.1 工具单测与联网实机验证

```text
:feature:tools:impl:test = 36 tests PASS
LiveWebToolsTest (device, temporary) = 2 tests PASS
```

- `search_web`：设备上真实请求 Bing，返回 ≥1 条 https 结果。
- `fetch_url`：设备上抓取 `https://example.com/`，HTML 转为可读文本非空。
- 覆盖 8 个工具：time / search / fetch / list / read / write / edit / run_command。
- 覆盖路径穿越、编辑唯一性、命令白名单、HTTP 超时/大小、Bing 解析样本文档。

## 3.2 App navigation instrumentation

```text
Starting 26 tests on M2012K11AC - 13
Finished 26 tests on M2012K11AC - 13
BUILD SUCCESSFUL
```

说明：26 个测试中包含 9 个默认跳过的真实用例；1 个包名 smoke、5 个多级导航、6 个纯 fake 驱动的 `AgentApp` 用例、1 个 ViewModel 保留用例、4 个 BYOK 加密存储用例实际执行。真实用例覆盖 6 个用户旅程、1 个多步可视化、2 个真实 API。

覆盖：

- 首页入口与隐私同意。
- Settings → Privacy → 托管政策（拦截 ACTION_VIEW）→ About → 返回。
- New conversation → Chat → 返回首页。
- Room 播种会话 → 列表显示 → 删除确认 → 条目消失。
- 清空全部 → 首页空状态。
- `AgentAppFakeTest`：不启动 `MainActivity`、不访问 Room/网络，用 `:feature:chat:fake` 验证首页→Chat、新建/发送、Settings/Privacy/About/Reports、清空与同意。

## 3.2.1 真实用户 Agent 旅程（真实 LLM）

`RealAgentJourneyTest`，6 tests，0 failed，0 skipped；新增“流式生成中 Activity 重建”用例，验证同一 `AgentViewModel`/`ChatController` 在旋转后继续完成回复。

| 场景 | 结果 | 真实结果 |
|---|---|---|
| 联网搜索 + Approve | PASS | Bing 返回结果；最终回复首个 URL |
| write_file → read_file 逐个审批 | PASS | `Wrote ... bytes` / `Read ... bytes`，磁盘文件内容正确 |
| `run_command ls -la` | PASS | `Exit code: 0`，无 Unknown tool/Tool failed |
| Deny 审批 | PASS | TOOL 消息 `Tool call denied: Denied by user`，assistant 继续回复 |
| 中文普通对话 | PASS | 未触发工具，中文回复非空 |
| 流式中旋转 Activity | PASS | `scenario.recreate()` 后同一 ViewModel/控制器继续流式并完成，无 error |

`RealAgentVisualJourneyTest`，1 test，0 failed：

| 步骤 | 结果 | 真实结果 |
|---|---|---|
| search_web + fetch_url | PASS | 同一轮返回两个工具调用，按 FIFO 逐个审批；官方站点确认 Kotlin `2.4.21` |
| write_file | PASS | 写入 `notes/kotlin-version.txt`（68 bytes） |
| read_file | PASS | `Read 68 of 68 bytes`，最终回答引用精确输出 |
| 截图证据 | PASS | 7 张真实界面图存入 `Pictures/aster-evidence`（首页、空态、发送、搜索/抓取/写入/读取审批、最终回答） |

实测还发现：模型偶尔在 `write_file` 后直接结束，跳过 `read_file`。测试因此拆成两轮（先研究/写入，再明确要求读回），模拟真实用户追问；这也说明多步任务不能只依赖一次长提示。

实测发现并修复：
- 模型曾在未调用 `read_file` 时声称“已读回验证”；system prompt 已明确“写文件不等于验证，只有 read_file 结果才算”，并把多步任务要求显式化。
- 大模型输出 Markdown 时界面曾显示原始 `**` 标记；新增轻量 Markdown 渲染（粗体、斜体、行内代码、代码块、标题、列表）。
- 发送后键盘曾持续占据半屏；开始生成/审批时自动清除焦点并收起 IME，审批卡和回答获得完整空间。
- 长审批参数区域保持 112dp 可滚动；工具结果仍可展开/复制。
- 模型服务在实测中出现 `503 System is too busy` 与超时；`RetryingLlmGateway` 在首块前对网络错误/408/429/5xx 做 2 次指数退避重试，失败后 UI 提供“重试”且不重复用户消息。

搜索质量观察：Bing HTML 首条曾返回 `developersopenai.com` 仿站，而非 `openai.com`。已在结果中加入域名/token 轻量重排，并在查询含 `official` 且无精确品牌域名时追加“verify official sources”提示；生产仍建议使用搜索 API 或后端代理。

## 3.2.2 IME / edge-to-edge 实机检查

- `enableEdgeToEdge()` + `windowSoftInputMode=adjustNothing` + `imePadding()`。
- 键盘弹出时 Chat 输入框保持在键盘上方（实机截图检查）。
- 关闭搜索时清除焦点并隐藏 IME；返回 Chat 后不残留黑色 IME 区域。
- 首页搜索：键盘弹出不遮挡输入框，结果列表可滚动。

## 3.3 Release v0.1.0 构建与安装检查

```text
:app:assembleRelease / :app:bundleRelease / :app:lintRelease = BUILD SUCCESSFUL
package=io.github.nancunda.asteragent versionCode=1 versionName=0.1.0
minSdk=26 targetSdk=36 label='Aster Agent'
BuildConfig.LLM_API_KEY=""  BuildConfig.LLM_BASE_URL=""
APK v2/v3 signature verified; RSA 4096 upload key
APK secret scan: no debug key / ghp_ / github_pat_ / AKIA / AIza / sk- pattern
adb install + cold launch: PASS, no crash
```

产物：

- `app/build/outputs/apk/release/app-release.apk`（signed，可 sideload）
- `app/build/outputs/bundle/release/app-release.aab`（signed upload key）
- `app/build/outputs/mapping/release/mapping.txt`

v0.1.0 采用 BYOK：首次启动在 **Settings → Model service** 填写 HTTPS endpoint、model、API Key。公开 APK/AAB 不含 Key；用户 Key 使用 Android Keystore AES/GCM 保存在本机。BYOK 的往返、清除、损坏密文与 UI 校验已由 instrumentation 覆盖；由于测试机 MIUI 禁止 ADB 注入输入事件，release 包的 Key 输入未做脚本化自动填表，release 启动/安装/签名/密钥扫描已实测。

## 3.3.1 v0.1.1 极简品牌

- Agent 头像、自适应启动图标与 monochrome 图标统一为 **Spark Cut**：白底、石墨盘、奶油四角星、玫红中心点。
- 首屏插画去掉轨道/机器人/浮动气泡，只保留 mark。
- README 重写为面向关注者的安装/配置/构建入口，截图保存在 `docs/assets/`。
- 工具链锁定：Gradle wrapper SHA-256、AGP/Kotlin/Compose BOM 版本、CI runner 与 Action commit SHA；见 `docs/reproducible-builds.md`。
- Compose UI 43/43、app instrumentation 26/26 通过；v0.1.1 签名 APK 已安装/冷启动。

## 4. 已知限制

- MIUI 的 `adb shell input` 被 `INJECT_EVENTS` 权限拦截；实机自动化必须用 instrumentation/Compose Test。
- Debug APK 含 BuildConfig Key，不能分发；release 构建不注入 Key。
- 真实 API 测试默认跳过，避免 CI 依赖外部网络与密钥。
- 审批中断恢复：重启后会把未完成的工具调用记为 denied；审批队列只在内存中，进程死亡期间不会弹出审批。
- 上下文窗口当前按最近 40 条消息 + 96k 字符预算裁剪，尚未做 token 级预算与摘要。
- v0.1.0 不提供开发者托管后端，必须配置自己的 OpenAI 兼容端点；搜索仍使用 Bing HTML。
