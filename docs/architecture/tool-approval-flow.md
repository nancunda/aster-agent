# 工具调用与审批流程

- 日期：2026-11-28
- 状态：标准 tool loop 已实现并通过实机验证
- 关联：ADR-0005、`docs/spikes/tool-calling.md`、`docs/spikes/real-device.md`

## 1. 流程

```text
User message
  -> SendMessageUseCase
     -> ConversationRepository.load()
     -> LlmRequest(system + trimmed history + user, tools)
     -> LlmGateway.stream()
        -> text deltas -> ChatUiState.messages
        -> tool_calls  -> SendMessageEvent.ToolCallRequested
  -> per-conversation ChatController queues pending calls (FIFO)
  -> UI approval card (one call at a time)
     -> Approve -> ExecuteToolUseCase
        -> ToolRegistryPort.execute(call)
        -> ConversationRepository.append(TOOL message with toolCallId)
        -> ChatUiState.messages += Tool result
     -> Deny -> ExecuteToolUseCase.deny()
        -> ConversationRepository.append(TOOL message with toolCallId)
  -> all calls resolved -> SendMessageUseCase.continueConversation()
     -> history includes assistant.tool_calls + every tool result
     -> LLM streams the final answer
```

## 2. 关键约束

1. 工具调用**不得自动执行**；必须经过 UI 审批。
2. 工具名必须在 `ToolRegistryPort.tools()` 白名单内；未知工具返回 `ToolResult(isError=true)`。
3. 工具参数是模型生成的不可信输入；`DefaultToolRegistry` 会拒绝未知字段、错误类型、超限值，原始参数 JSON 上限 1,000,000 字符。文件路径、命令和 URL 另有独立 allowlist。
4. 工具执行必须有超时、取消、幂等键；当前 `ExecuteToolUseCase` 把异常转成 error tool result。联网/命令工具自身实现了 10–15s 超时，但 `ExecuteToolUseCase` 仍未提供统一取消。
5. 每个 assistant tool call 必须在后续消息中得到对应 `tool_call_id` 的 tool result；否则下一次请求会被 provider 拒绝。
6. 单轮最多 4 个工具步骤（`MAX_TOOL_STEPS`）。超限调用会立即写入 denied tool result，保证历史合法。
7. 多个 tool call 会逐个审批；全部解决后才继续生成。
8. 取消/重启时未完成的调用会写入 denied tool result，避免遗留非法 history。
9. 每个会话有独立的 `ChatController` 和审批队列；`ChatFeatureProvider` 按 `conversationId` 缓存，导航离开聊天页不会取消进行中的流式任务。删除会话时 `MainActivity` 调用 `release(id)`，它先 `discard()` 停止 job 再移除缓存。

## 3. 工具清单与安全边界

所有工具仍走第 1 节的审批流程，不自动执行。`DefaultToolRegistry` 统一校验参数 JSON 对象、未知字段、类型与上限，失败返回 `ToolResult(isError=true)`。

| 工具 | 参数与上限 | 说明 |
| --- | --- | --- |
| `get_current_time` | 空对象 `{}` | 返回设备本地时间。 |
| `search_web` | `query` 1–300 字符；`max_results` 1–8，默认 5 | 默认 `BingWebSearch` 请求 `https://www.bing.com/search?q=...&setlang=en`，使用移动 Chrome UA，解析 `li.b_algo` 的 `b_algoheader` 链接与首个 `<p>` 摘要；strip 标签、解码常见实体、跳过空标题/URL 和 `bing.com/ck/a` 跳转链接。结果按域名与查询 token 轻量重排（例如 `openai.com` 优先于 `developersopenai.com`）；query 含 `official` 且无精确品牌域名时追加“verify official sources”提示。无结果返回 error。 |
| `fetch_url` | `url` 仅 https、≤2048 字符；`max_chars` 1000–20000，默认 6000 | 只允许 443 端口、无 userinfo、无 localhost/私有/保留地址；先解析主机并拒绝任一非公网地址。手动跟随最多 3 次重定向且逐跳复验。10s 超时、响应 ≤1 MB，HTML 转可读文本并压缩空白，输出按 `max_chars` 截断。 |
| `list_files` | `path` 默认 `.`、≤512 字符；`recursive` 默认 false | 返回相对名称、类型、大小；最多 500 项、递归深度 16；跳过 canonical path 逃出 workspace 的条目。 |
| `read_file` | `path` 必填、≤512 字符；`max_bytes` 1–65536，默认 16384 | UTF-8 读取，超过上限截断并标注；返回读取字节数和文件总字节数。 |
| `write_file` | `path` 必填、≤512 字符；`content` ≤131072 字符且 UTF-8 ≤128 KB | 自动创建父目录；返回写入字节数。 |
| `edit_file` | `path`、`old_text`、`new_text`；文件 ≤128 KB | `old_text` 必须恰好出现一次；0 次或多次均返回 error；编辑后 UTF-8 仍须 ≤128 KB。 |
| `run_command` | `program` 必填；`args` ≤20 个、每个 ≤200 字符 | 白名单：`ls`、`pwd`、`cat`、`head`、`tail`、`wc`、`grep`、`date`、`echo`。拒绝绝对路径、`..`、`~`、NUL；`date` 不允许 `-s`/`--set`。 |

实现位置：`feature/tools/impl`。

### 3.1 文件工作区

- `MainActivity` 构造 `DefaultToolRegistry(File(applicationContext.filesDir, "agent-workspace"))`，目录不存在时自动创建。
- 所有文件工具先对目标做 canonical path 解析，再要求它等于 workspace root 或位于 `root + separator` 之下；`..`、绝对路径、`~`、NUL 和空路径直接拒绝。
- 输出只使用 workspace 相对路径；不返回 workspace 绝对路径。
- 不访问外部存储、`/sdcard`、其他 App 目录或系统路径。

### 3.2 命令沙箱

- 通过 `ProcessBuilder(List<String>)` 直接执行，不经过 shell，因此不会解释 `|`、`>`、`$()`、`&&` 等语法。
- 工作目录固定为 workspace；优先 `/system/bin/<program>`，不存在时回退到 `program`。
- 10s 超时后 `destroyForcibly()`；stdout/stderr 并发 drain，合并捕获上限 16 KB，超限标注 truncated。
- 返回 exit code、stdout、stderr；非零退出码或超时均为 error tool result。

### 3.3 联网安全

- `search_web` 和 `fetch_url` 均可替换：`WebSearch` 可换 Brave/Tavily/后端代理，`UrlFetcher` 可换自有抓取服务。
- `fetch_url` 拒绝 `localhost`、私有/保留/链路本地/组播 IP，限制 443 和 https，禁止 URL userinfo；DNS 解析结果全部检查。
- **生产建议**：搜索/抓取优先走后端代理或带 Key 的搜索 API，由服务端统一做出口策略、配额、缓存和审计。Bing HTML 是无需 Key 的默认实现，页面结构可能变化，也可能被反爬/限流；SSRF 检查属于尽力而为，DNS rebinding/TOCTOU 的最终防线应在受控代理侧。

## 4. UI 契约

```kotlin
ChatUiState(
  messages = ...,
  isStreaming = false,
  isToolRunning = true/false,
  pendingToolCall = PendingToolCall(id, name, argumentsJson),
  error = ...
)

ChatScreen(
  state = state,
  onSend = ...,
  onCancel = ...,
  onApproveToolCall = ...,
  onDenyToolCall = ...,
)
```

UI 要求：

- 审批卡片显示工具名、参数 JSON、风险提示。
- Approve/Deny 只在 `pendingToolCall != null` 时出现。
- `isToolRunning` 时禁用按钮并显示进度。
- 工具结果是 `MessageRole.TOOL` 消息，使用独立卡片样式。
- 错误显示在错误横幅，不覆盖审批卡片。
- 审批状态只保存在内存；进程被杀后下次启动会把未完成调用记为 denied。

## 5. 持久化

- Room v3：v2 的 `messages.toolCallId` + `messages.toolCallsJson`，v3 的 `conversations.title`/`updatedAt`/`preview`。
- `MIGRATION_1_2` 保留旧消息，新列默认 `NULL`。
- `MIGRATION_2_3` 保留会话/消息，旧会话的 `title`/`preview` 为 `NULL`、`updatedAt` 为 0。
- 映射与迁移测试位于 `adapter/storage-room/src/androidTest`。

## 6. 测试

- 单测：
  - `SendMessageUseCaseTest`：tool call 持久化、历史裁剪、错误映射。
  - `ChatControllerTest`：审批执行、多工具顺序、取消落盘、步数上限、清空会话、历史恢复。
  - `DefaultToolRegistryTest`：8 个工具、JSON Schema、未知工具与非法参数。
  - `FileToolsTest`：write/read/edit/list、截断、大小上限、路径穿越拒绝、edit 非唯一失败。
  - `SearchToolTest`：fake `WebSearch`、默认/显式 `max_results`、无结果、格式化。
  - `FetchToolTest`：fake `UrlFetcher`、https/私网/端口/userinfo 拒绝、截断。
  - `CommandToolTest`：fake `CommandRunner`、白名单、参数拒绝、超时/非零退出/输出截断。
  - `BingWebSearchParserTest`：内联 Bing 样本，不联网；覆盖实体、嵌套标签、ck 链接过滤。
- Adapter：MockWebServer 流式 `tool_calls` 聚合。
- UI：Compose 审批卡片/按钮、隐私同意、举报、清空会话（9 个用例）。
- Room：`AgentDatabaseMigrationTest` 2 个迁移用例；`RoomConversationRepositoryTest` 8 个仓储用例（含工具元数据）。
- 实机：`RealChatInstrumentedTest` 从会话列表新建会话，验证“提问 -> 审批 -> 工具结果 -> 第二次生成”。

## 7. 后续

- `ExecuteToolUseCase` 统一超时、取消与幂等键（联网/命令工具已有各自上限）。
- 搜索/抓取切到后端代理或搜索 API，并加入配额、缓存与审计。
- 审批持久化（跨进程恢复审批，而不是只记 denied）。
- 权限 scope 与高风险工具二次确认。
- Token/成本预算与熔断。
