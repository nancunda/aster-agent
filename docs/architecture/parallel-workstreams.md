# 并行工作流（本轮）

- 日期：2026-11-28
- 平台预注册提交：`6cbcef2`
- 目标：三个独立模块并行实现，主线程最后做 app 集成。

## 1. Worktree 与所有权

| Worktree | 分支 | 负责目录 | 任务 |
|---|---|---|---|
| `D:\Qwen-Agent\test\30\wt\llm-http` | `feat/llm-http` | `adapter/llm-http/**` | OkHttp + SSE 的 OpenAI-compatible LLM adapter |
| `D:\Qwen-Agent\test\30\wt\storage-room` | `feat/storage-room` | `adapter/storage-room/**` | Room 2.8.5 会话/消息持久化 |
| `D:\Qwen-Agent\test\30\wt\chat-ui` | `feat/chat-ui` | `feature/chat/ui/**` | Compose 聊天界面 |

共享文件（`settings.gradle.kts`、根 build、版本目录、`:app`、`:core:*`）已由主线程预注册，子任务不得修改。

## 2. 为什么先做平台预注册

三个任务都需要新模块和依赖。如果各自修改 `settings.gradle.kts` / `libs.versions.toml`，会产生必然冲突。因此主线程先一次性完成：

- 注册 `:adapter:llm-http`、`:adapter:storage-room`、`:feature:chat:ui`。
- 加入插件：Kotlin serialization、Compose compiler、KSP、KAPT。
- 加入依赖别名：OkHttp/SSE/MockWebServer、kotlinx.serialization、Room、Compose BOM/UI/Material3。
- 创建空壳模块，保证 `check` / `buildHealth` 仍然绿。

## 3. 版本约束

- Compose BOM：`2026.06.01`（Compose UI `1.11.4`），因为 `2026.11.01` 要求 compileSdk 37 + AGP 9.1。
- Room：`2.8.5`；Google Maven 当前未发布 Room 3 制品。
- KSP：`2.3.14`；需由 storage-room 任务验证与 Kotlin 2.3.21 的兼容性。
- OkHttp：`5.5.1`；`okhttp-sse` 同版本。
- kotlinx.serialization：`1.13.0`。

## 4. 合并顺序

```text
feat/llm-http
  -> feat/storage-room
    -> feat/chat-ui
      -> app integration（主线程）
```

原因：三个模块互不依赖；先合并独立模块，最后在 `:app` 做 composition root 装配。每个分支合并前先 rebase `master`。

## 5. 集成检查清单

- [ ] 三个分支的 `git diff --stat master...<branch>` 只包含各自模块目录。
- [ ] 每个分支的模块级 `assembleDebug` / `check` 通过。
- [ ] 合并后主线程跑全量 `check` / `buildHealth`。
- [ ] `:app` 增加 `activity-compose`、新模块依赖。
- [ ] `:app` 用 `ChatScreen` 替换原生 Activity 布局（或先并存）。
- [ ] `:app` 装配 `RoomConversationRepository`（需要 Context）。
- [ ] `:app` 装配 `OpenAiCompatibleLlmGateway` 时使用本地配置，不提交真实 API Key。
- [ ] 若真实 LLM 未配置，回退 `FakeLlmGateway`。
- [ ] architecture-tests 增加新模块的层规则。
- [ ] 模拟器跑 `connectedDebugAndroidTest`。
- [ ] 更新 ADR/README。

## 6. 第二轮并行（多轮 + 工具调用）

平台契约分支：`feat/tool-contracts`（提交 `870dd34` 起）

| Worktree | 分支 | 负责目录 | 任务 |
|---|---|---|---|
| `D:\Qwen-Agent\test\30\wt\llm-tools` | `feat/llm-tools` | `adapter/llm-http/**` | 多轮 messages + 流式 tool_calls 聚合 |
| `D:\Qwen-Agent\test\30\wt\chat-ui-polish` | `feat/chat-ui-polish` | `feature/chat/ui/**` | 精致 Compose UI + 工具审批卡片 |

契约冻结内容：

- `LlmRequest.messages/tools`
- `LlmChunk.toolCalls`
- `ToolRegistryPort` / `ToolSpec` / `ToolResult`
- `ChatUiState.pendingToolCall/isToolRunning`
- `ChatFeature.approveToolCall/denyToolCall`
- `ChatMessage.timestampMillis`

主线程负责：`ChatController`、`ExecuteToolUseCase`、`DefaultToolRegistry`、app 集成、architecture-tests。

合并顺序：`feat/llm-tools` → `feat/chat-ui-polish` → app integration。  
状态：两个分支均已合并；实机工具审批测试通过。
共享文件仍由主线程修改；子任务只改各自模块目录。

## 7. 风险

- 三个 Gradle 构建并发可能吃内存；使用 `--max-workers=2`，失败则串行。
- Room/KSP 版本组合可能不兼容；任务允许 KAPT 回退并记录。
- Compose 1.11.4 与 Kotlin 2.3.21 的 Compose compiler 兼容性需模块构建验证。
- 子任务完成后，主线程必须检查没有越界修改共享文件。
- 工具调用需要审批，不能自动执行；生产前需补权限 scope/参数策略/沙箱。

