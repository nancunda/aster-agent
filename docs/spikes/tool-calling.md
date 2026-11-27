# Tool Calling 验证记录

- 日期：2026-11-28
- Provider：硅基流动 `https://api.siliconflow.cn/v1`
- Model：`XingChenAGI/Xing4.1-Preview`

## 1. 非流式

请求加入：

```json
{
  "tools": [
    {
      "type": "function",
      "function": {
        "name": "get_current_time",
        "description": "Return the current local time.",
        "parameters": {"type": "object", "properties": {}, "required": []}
      }
    }
  ],
  "tool_choice": "auto"
}
```

响应：

```text
finish_reason = tool_calls
content = ""
tool_calls = [{
  "index": 0,
  "id": "call_...",
  "type": "function",
  "function": {"name": "get_current_time", "arguments": "{}"}
}]
```

## 2. 流式

```text
delta.tool_calls[0] = {index:0, id:"call_...", function:{name:"get_current_time", arguments:""}}
delta.tool_calls[1] = {index:0, id:null, function:{name:"", arguments:"{}"}}
finish_reason = tool_calls
[DONE] = true
```

结论：

- adapter 必须按 `index` 聚合；
- 首片提供 id/name，后续片拼接 arguments；
- 只能在 `finish_reason=tool_calls` 或 `[DONE]` 时发出一次完整 `LlmToolCall`；
- 不能每片都发，否则 UI 会重复审批。

## 3. 契约映射

```text
OpenAI delta.tool_calls
  -> LlmToolCall(id, name, argumentsJson)
  -> LlmChunk(toolCalls = listOf(...))
  -> SendMessageEvent.ToolCallRequested(ToolCall)
  -> ChatUiState.pendingToolCall
  -> UI Approve/Deny
  -> ExecuteToolUseCase -> ToolResult -> MessageRole.TOOL
```

## 4. 当前限制

- 工具结果尚未自动回传 LLM 继续生成（用户可继续发下一条）。
- 历史中的 tool 消息当前映射为 user 文本。
- 无参数 JSON Schema 校验、权限 scope、沙箱、审批持久化。
- 真实 API 测试需显式开启，默认不跑。

## 5. 待验证

- adapter MockWebServer 工具流测试（`feat/llm-tools`）。
- Compose 审批卡片测试（`feat/chat-ui-polish`）。
- 实机发送 “What time is it? Use get_current_time.” -> 审批 -> 工具结果。
