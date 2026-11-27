# :adapter:llm-http

OpenAI-compatible Chat Completions 流式适配器，实现 `com.example.agent.application.LlmGateway`。

- 实现类：`com.example.agent.adapter.llm.http.OpenAiCompatibleLlmGateway`
- 纯 Kotlin/JVM（无 Android 依赖），使用 OkHttp + `okhttp-sse` + kotlinx.serialization。
- 每次收集 Flow 才发起请求（冷流）；取消收集会取消底层 EventSource/HTTP call。

## 使用

```kotlin
val sseClient = OkHttpClient.Builder()
    // SSE 是长连接，避免默认 10s readTimeout 中断慢响应
    .readTimeout(0, TimeUnit.MILLISECONDS)
    .build()

val gateway = OpenAiCompatibleLlmGateway(
    baseUrl = "https://api.example.com/v1", // 不要带末尾 /chat/completions
    apiKey = System.getenv("OPENAI_API_KEY") ?: error("missing OPENAI_API_KEY"),
    model = "your-model-name",
    client = sseClient, // 可选，默认 OkHttpClient()
)

gateway.stream(
    LlmRequest(
        conversationId = ConversationId("c1"),
        messages = listOf(
            LlmMessage(role = "system", content = "You are a helpful agent."),
            LlmMessage(role = "user", content = "What is the weather in Paris?"),
        ),
        tools = listOf(
            LlmTool(
                name = "get_weather",
                description = "Look up the weather for a city",
                parametersJson =
                    """{"type":"object","properties":{"city":{"type":"string"}},"required":["city"]}""",
            ),
        ),
    ),
).collect { chunk ->
    print(chunk.text)
    chunk.toolCalls.forEach { call ->
        // 交给 ToolRegistryPort 执行；结果如何回传见“限制”
        println("tool ${call.name}(${call.argumentsJson}) id=${call.id}")
    }
}
```

请求：

```http
POST {baseUrl}/chat/completions
Authorization: Bearer <apiKey>
Content-Type: application/json
Accept: text/event-stream
```

```json
{
  "model": "your-model-name",
  "stream": true,
  "messages": [
    {"role": "system", "content": "You are a helpful agent."},
    {"role": "user", "content": "What is the weather in Paris?"}
  ],
  "tools": [
    {
      "type": "function",
      "function": {
        "name": "get_weather",
        "description": "Look up the weather for a city",
        "parameters": {
          "type": "object",
          "properties": {"city": {"type": "string"}},
          "required": ["city"]
        }
      }
    }
  ],
  "tool_choice": "auto"
}
```

- `messages` 按 `request.messages` 原样、原顺序发送（system/user/assistant 多轮历史均由调用方维护）。
- `tools` 和 `tool_choice: "auto"` 仅在 `request.tools` 非空时出现；`parametersJson` 会被解析为 JSON 对象再嵌入，而不是作为转义字符串发送。
- `baseUrl` 末尾的 `/` 会被去掉；若服务端需要 `/v1`，请把它包含在 `baseUrl` 中。

## SSE 约定

响应需为 `Content-Type: text/event-stream`。适配器读取 `data:` 行。

### 文本流

```text
data: {"choices":[{"delta":{"content":"Hel"}}]}

data: {"choices":[{"delta":{"content":"lo"}}]}

data: [DONE]
```

- 只取 `choices[0].delta.content`；`choices` 为空、`delta` 缺失或 `content` 为 `null`/空串时忽略。
- 未知 JSON 字段忽略（`ignoreUnknownKeys = true`），可兼容常见 OpenAI 风格扩展字段。
- 收到 `[DONE]` 或服务端正常关闭 SSE 时 Flow 正常完成。
- 非法 JSON 以 `IOException` 结束 Flow，不会静默丢弃。
- 空 data/注释行由 SSE 解析器或适配器忽略。

### 工具调用流

```text
data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"call_1","type":"function","function":{"name":"get_weather","arguments":""}}]}}]}

data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"{\"city\":"}}]}}]}

data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"\"Paris\"}"}}]},"finish_reason":"tool_calls"}]}

data: [DONE]
```

上述 SSE 最终只产生一个工具块：

```kotlin
LlmChunk(
    toolCalls = listOf(
        LlmToolCall(id = "call_1", name = "get_weather", argumentsJson = """{"city":"Paris"}"""),
    ),
)
```

聚合规则：

- `delta.tool_calls` 按 `index` 归并同一个调用；首个分片通常带 `id` 和 `function.name`。
- 后续分片的 `function.arguments` 是字符串碎片，按到达顺序拼接，不做 JSON 逐片解析。
- 聚合结果在 `finish_reason == "tool_calls"` 时发出；若服务端没给该 finish_reason，则在 `[DONE]` 或 SSE 正常关闭前兜底发出。
- 每次请求最多发出一个工具块；`finish_reason`、`[DONE]`、关闭等多个触发点不会重复发送。
- 文本和工具调用可以出现在同一响应中：文本 delta 先按到达顺序发出，工具块在结束时发出。
- 若分片缺少 `id`/`name`，对应字段为空串（适配器不臆造值）。

## 错误处理

- HTTP 非 2xx：Flow 以 `OpenAiHttpException` 结束，包含 `statusCode` 和截断到 4 KiB 的 `errorBody`。
- 网络错误、读流失败：Flow 以对应的 `IOException`/`Throwable` 结束。
- 非法 `parametersJson`：在发请求前以 `IllegalArgumentException` 失败（包含工具名）。
- 协程取消：`awaitClose` 中调用 `eventSource.cancel()`，不产生额外错误。

## 限制

- **没有 tool result 回传循环**：适配器只负责发起请求和解析 `tool_calls`，不执行工具，也不自动把结果发回模型。`LlmMessage` 只有 `role`/`content`，没有 `tool_call_id` 或 tool result 消息结构；调用方需要在应用层完成“执行工具 → 构造下一轮 messages → 再次 `stream()`”的编排（当前契约下只能以普通文本消息承载结果）。
- 不做自动重试、退避、限流或 token 统计；429/5xx 直接抛给调用方。
- 不解析多 choice、usage、`logprobs` 等字段；只读取 `choices[0]`。
- EventSource 是回调式读取，Flow 使用无界缓冲（`Channel.UNLIMITED`）避免 `trySend` 丢块；消费端过慢时内存会增长，没有端到端背压。
- 超时完全由传入的 `OkHttpClient` 决定。默认 `OkHttpClient()` 的 10 秒 readTimeout 不适合长间隔的 SSE，生产环境建议将 `readTimeout` 设为 0 或较大值，并配合 `callTimeout`/外层超时控制。
- `apiKey` 由调用方通过环境变量/安全配置注入；仓库内不保存真实密钥。

## 测试

测试只使用 MockWebServer3，不会访问真实 LLM：

```powershell
.\gradlew.bat :adapter:llm-http:test --console=plain
.\gradlew.bat :adapter:llm-http:check --console=plain
```

覆盖：多轮 system/user/assistant 顺序、tools 的 name/description/parameters 请求格式、`tool_choice: "auto"`、空 tools 时字段省略、文本 delta 与空 delta 忽略、两段 tool_calls 聚合、`finish_reason` 触发、`[DONE]` 无 finish_reason 兜底、SSE 正常关闭兜底、文本与工具共存且不重复发送、非 2xx 异常、非法 JSON 异常、取消收集不崩溃。
