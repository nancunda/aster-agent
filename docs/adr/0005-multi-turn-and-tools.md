# ADR-0005: 多轮历史与工具调用/审批骨架

- 状态：Accepted（契约已冻结，UI/adapter 并行实现中）
- 日期：2026-11-28
- Owner：Architecture
- 关联：ADR-0004、`docs/spikes/real-device.md`

## 背景

当前 App 只发送单轮 user prompt，LLM adapter 不发送历史消息，也没有工具调用能力。  
已验证硅基流动 `XingChenAGI/Xing4.1-Preview` 支持 OpenAI-compatible tool calling：

```json
{"finish_reason":"tool_calls","message":{"tool_calls":[{"id":"call_...","type":"function","function":{"name":"get_current_time","arguments":"{}"}}]}}
```

流式响应中 `delta.tool_calls` 分两片：首片带 id/name，次片带 arguments。

## 决策

### 多轮历史

- `LlmRequest` 改为携带 `messages: List<LlmMessage>`，不再只有 `prompt`。
- `SendMessageUseCase` 组装：
  ```text
  system prompt
  + conversation history (user/assistant/tool)
  + 当前 user message
  ```
- 历史从 `ConversationRepository.load()` 读取；Room 已持久化，因此跨请求保留。
- `MessageRole.TOOL` 在当前 OpenAI 请求中映射为 user 内容 `Tool result (...)`；后续再做标准 `tool_call_id` 回传。

### 工具注册与执行

- `ToolRegistryPort` 在 `core:application`：
  ```kotlin
  fun tools(): List<ToolSpec>
  suspend fun execute(call: ToolCall): ToolResult
  ```
- `ToolSpec` 携带 `parametersJson`（JSON Schema），由 adapter 原样发送给模型。
- 默认工具：`get_current_time`，无参数，返回设备本地时间。
- `ExecuteToolUseCase` 负责执行并把结果作为 `MessageRole.TOOL` 消息持久化。
- 工具执行必须经过审批；当前没有自动执行路径。

### 审批流

- LLM adapter 聚合流式 `tool_calls`，最终以 `LlmChunk(toolCalls=...)` 发出。
- `SendMessageUseCase` 发出 `ToolCallRequested`；不自动执行、不自动 append assistant 消息。
- `ChatUiState` 增加：
  - `pendingToolCall`
  - `isToolRunning`
- UI 显示审批卡片；Approve -> `ExecuteToolUseCase`，Deny -> 系统消息。
- 审批结果进入聊天记录；当前 **不自动把 tool result 发回 LLM 继续生成**，用户可继续输入下一条消息。

## 备选

| 方案 | 优点 | 缺点 | 未选 |
|---|---|---|---|
| 自动执行所有工具 | 快 | 安全风险 | 必须审批 |
| 无工具调用，仅文本 | 简单 | 不是 Agent | 不满足需求 |
| 在 UI 层直接执行工具 | 少一层 | 破坏六边形边界 | 不可测 |

## 后果

- 正向：多轮上下文、真实 tool_calls、审批 UI 骨架、工具结果持久化。
- 负向：工具调用后没有自动二次生成；`tool_call_id` 未按 OpenAI 标准回传；历史中的 tool 消息被映射为 user 文本。
- 安全：工具默认需要审批；但当前没有权限 scope/参数策略/沙箱，生产前必须补。
- 兼容：adapter 必须保留文本流；tool_calls 聚合必须只发一次。

## 证据

- 宿主机 API：非流式 `finish_reason=tool_calls`；流式 2 个 `delta.tool_calls` 分片。
- `SendMessageUseCaseTest`：tool call 事件、不持久化 assistant。
- `DefaultToolRegistryTest`：current time / unknown tool。
- `ChatControllerTest`：流式状态。
- UI/adapter 的 MockWebServer/Compose 测试待合并后补。

## 复审触发条件

- 需要工具调用后自动继续生成。
- 接入多个工具/参数 schema/权限 scope。
- 需要工具审批持久化/超时/审计。
- 接入 MCP/AppFunctions。
