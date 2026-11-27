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

gateway.stream(LlmRequest(ConversationId("c1"), "hello"))
    .collect { chunk -> print(chunk.text) }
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
    {"role": "user", "content": "hello"}
  ]
}
```

`baseUrl` 末尾的 `/` 会被去掉；若服务端需要 `/v1`，请把它包含在 `baseUrl` 中。

## SSE 约定

响应需为 `Content-Type: text/event-stream`。适配器读取 `data:` 行：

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

## 错误处理

- HTTP 非 2xx：Flow 以 `OpenAiHttpException` 结束，包含 `statusCode` 和截断到 4 KiB 的 `errorBody`。
- 网络错误、读流失败：Flow 以对应的 `IOException`/`Throwable` 结束。
- 协程取消：`awaitClose` 中调用 `eventSource.cancel()`，不产生额外错误。

## 限制

- 不做自动重试、退避、限流或 token 统计；429/5xx 直接抛给调用方。
- 不解析 tool calls、finish_reason、usage、多 choice。
- 只发送单条 user 消息（Port 目前只提供 `prompt`，不包含历史消息或 system prompt）。
- EventSource 是回调式读取，Flow 使用无界缓冲（`Channel.UNLIMITED`）避免 `trySend` 丢块；消费端过慢时内存会增长，没有端到端背压。
- 超时完全由传入的 `OkHttpClient` 决定。默认 `OkHttpClient()` 的 10 秒 readTimeout 不适合长间隔的 SSE，生产环境建议将 `readTimeout` 设为 0 或较大值，并配合 `callTimeout`/外层超时控制。
- `apiKey` 由调用方通过环境变量/安全配置注入；仓库内不保存真实密钥。

## 测试

测试只使用 MockWebServer3，不会访问真实 LLM：

```powershell
.\gradlew.bat :adapter:llm-http:test --console=plain
.\gradlew.bat :adapter:llm-http:check --console=plain
```

覆盖：请求路径/Authorization/body、两个 delta、空 delta 忽略、`[DONE]` 后完成、非 2xx 异常、非法 JSON 异常、取消收集不崩溃。
