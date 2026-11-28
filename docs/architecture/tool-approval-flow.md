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
3. 工具参数是模型生成的不可信输入；`DefaultToolRegistry` 已校验 JSON 对象形状，接入真实工具前仍需 JSON Schema、长度/深度限制、路径/命令 allowlist。
4. 工具执行必须有超时、取消、幂等键；当前 `ExecuteToolUseCase` 把异常转成 error tool result，但尚未做超时控制。
5. 每个 assistant tool call 必须在后续消息中得到对应 `tool_call_id` 的 tool result；否则下一次请求会被 provider 拒绝。
6. 单轮最多 4 个工具步骤（`MAX_TOOL_STEPS`）。超限调用会立即写入 denied tool result，保证历史合法。
7. 多个 tool call 会逐个审批；全部解决后才继续生成。
8. 取消/重启时未完成的调用会写入 denied tool result，避免遗留非法 history。
9. 每个会话有独立的 `ChatController` 和审批队列；`ChatFeatureProvider` 按 `conversationId` 缓存，导航离开聊天页不会取消进行中的流式任务。删除会话时 `MainActivity` 调用 `release(id)` 移除缓存；该操作不取消 job，详见 `docs/architecture/navigation.md`。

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
- 审批状态只保存在内存；进程被杀后下次启动会把未完成调用记为 denied。

## 4. 持久化

- Room v3：v2 的 `messages.toolCallId` + `messages.toolCallsJson`，v3 的 `conversations.title`/`updatedAt`/`preview`。
- `MIGRATION_1_2` 保留旧消息，新列默认 `NULL`。
- `MIGRATION_2_3` 保留会话/消息，旧会话的 `title`/`preview` 为 `NULL`、`updatedAt` 为 0。
- 映射与迁移测试位于 `adapter/storage-room/src/androidTest`。

## 5. 测试

- 单测：
  - `SendMessageUseCaseTest`：tool call 持久化、历史裁剪、错误映射。
  - `ChatControllerTest`：审批执行、多工具顺序、取消落盘、步数上限、清空会话、历史恢复。
  - `DefaultToolRegistryTest`：未知工具与非法参数。
- Adapter：MockWebServer 流式 `tool_calls` 聚合。
- UI：Compose 审批卡片/按钮、隐私同意、举报、清空会话（9 个用例）。
- Room：`AgentDatabaseMigrationTest` 2 个迁移用例；`RoomConversationRepositoryTest` 8 个仓储用例（含工具元数据）。
- 实机：`RealChatInstrumentedTest` 从会话列表新建会话，验证“提问 -> 审批 -> 工具结果 -> 第二次生成”。

## 6. 后续

- 工具级超时、取消、幂等键。
- JSON Schema 校验与参数大小限制。
- 审批持久化（跨进程恢复审批，而不是只记 denied）。
- 权限 scope 与高风险工具二次确认。
- Token/成本预算与熔断。
