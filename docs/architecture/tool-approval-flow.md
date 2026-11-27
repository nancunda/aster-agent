# 工具调用与审批流程

- 日期：2026-11-28
- 状态：契约已实现；UI/adapter 并行升级中
- 关联：ADR-0005、`docs/spikes/tool-calling.md`

## 1. 流程

```text
User message
  -> SendMessageUseCase
     -> ConversationRepository.load()
     -> LlmRequest(system + history + user, tools)
     -> LlmGateway.stream()
        -> text deltas -> ChatUiState.messages
        -> tool_calls  -> SendMessageEvent.ToolCallRequested
  -> ChatUiState.pendingToolCall
  -> UI approval card
     -> Approve -> ExecuteToolUseCase
        -> ToolRegistryPort.execute(call)
        -> ConversationRepository.append(Tool message)
        -> ChatUiState.messages += Tool result
     -> Deny -> ChatUiState.messages += System "denied"
```

## 2. 关键约束

1. 工具调用**不得自动执行**；必须经过 UI 审批。
2. 工具名必须在 `ToolRegistryPort.tools()` 白名单内；未知工具返回 `ToolResult(isError=true)`。
3. 工具参数是模型生成的不可信输入；接入真实工具前必须做 JSON Schema 校验、长度/深度限制、路径/命令 allowlist。
4. 工具执行必须有超时、取消、幂等键；当前 skeleton 尚未实现。
5. 审批与工具结果需要审计；当前只写入 Room 的 Tool 消息，未落审批表。
6. 工具结果暂不自动回传 LLM；下一轮可发送下一条用户消息。

## 3. UI 契约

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

## 4. 生产前必须补

- JSON Schema 校验（当前只传 schema，不校验）。
- 权限 scope（文件/网络/设备能力）。
- 工具执行超时/取消/幂等。
- 审批持久化、过期、审计。
- 工具结果标准回传（OpenAI `tool_call_id`）。
- 多工具循环与最大步数限制。
- 成本/Token 预算与熔断。

## 5. 测试

- 单测：`SendMessageUseCaseTest` tool call 事件；`ChatControllerTest` 审批后执行；`DefaultToolRegistryTest`。
- Adapter：MockWebServer 流式 tool_calls 聚合。
- UI：Compose 审批卡片/按钮回调。
- 实机：发送 “What time is it? Use get_current_time.” -> 审批 -> 工具结果。
