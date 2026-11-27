# ADR-0004: 接入 OpenAI-compatible LLM、Room 与 Compose

- 状态：Accepted（本地 Debug 集成）
- 日期：2026-11-28
- Owner：Architecture
- 关联：P0-2 手机端运行 + 云端 LLM API

## 背景

生产骨架已确认：

- App 运行在手机端。
- LLM 通过云端 API 调用。
- 架构为 App 内逻辑微服务 + 六边形。

本轮完成了三个并行模块：

1. `adapter:llm-http`：OpenAI-compatible HTTP/SSE。
2. `adapter:storage-room`：Room 2.8.5 会话/消息持久化。
3. `feature:chat:ui`：Compose 聊天界面。

## 决策

### LLM

- 使用 OpenAI-compatible `POST {baseUrl}/chat/completions`，`stream=true`。
- 默认 provider：硅基流动 `https://api.siliconflow.cn/v1`，模型 `XingChenAGI/Xing4.1-Preview`。
- 传输：OkHttp `5.4.0` + `okhttp-sse`，因 `5.5.1` 的 Android AAR 要求 compileSdk 37。
- 解析：`choices[0].delta.content`；忽略 `reasoning_content` 与空 delta；`[DONE]` 结束。
- 超时：App 注入 `readTimeout=0`、`connectTimeout=30s`，适配推理模型的长时间流。
- 不在 adapter 内做自动重试/限流；由上层或后续 resilience 模块负责。

### 存储

- Room `2.8.5` + KSP `2.3.14` + Kotlin `2.3.21` + AGP `8.13.2`。
- 表：`conversations`、`messages`；message 以 `conversationId + sequence` 排序。
- schema v1 导出到 `adapter/storage-room/schemas/`。
- `RoomConversationRepository` 实现 `ConversationRepository`。

### UI

- Compose BOM `2026.06.01`（Compose UI `1.11.4`）；`2026.11.01` 要求 compileSdk 37 + AGP 9.1。
- `ChatScreen` 为无状态组件；`MainActivity` 收集 `ChatController.state`。
- 使用 `collectAsStateWithLifecycle`。

### 配置与密钥

- `llm.baseUrl` / `llm.apiKey` / `llm.model` 从本地 `local.properties` 读取，写入 `BuildConfig`。
- `local.properties` 已被 `.gitignore` 忽略；仓库不包含真实 Key。
- 未配置 Key 时 App 回退 `FakeLlmGateway`，保证无网络也能启动。
- Debug APK 会包含 Key（BuildConfig），仅限本地测试；生产必须改为后端代理/短期令牌/安全存储。

## 后果

- 正向：手机端可以真实调用云端 LLM，回复流式显示并持久化到 Room。
- 负向：当前只支持单轮 user prompt；不发送历史消息/system prompt/tool calls；无重试/限流/取消后的服务端补偿。
- 安全：Debug Key 嵌入 APK；不能分发该 APK。
- 兼容：OkHttp 5.4.0 是 compileSdk 36 的上限；升级 compileSdk 37/AGP 9 后可再升 5.5.x。

## 证据

- 宿主机 API 验证：非流式 HTTP 200；流式收到 9 个 content chunk + `[DONE]`。
- 实机 `M2012K11AC`（Android 13 / API 33）：
  - `RealChatInstrumentedTest` 通过（20s），真实 API 完成流式并写入 Room。
  - `RoomConversationRepositoryTest` 5 个 instrumentation 用例通过（23s）。
- `./gradlew check` 全绿；`buildHealth` 无 violation。

## 复审触发条件

- 需要多轮历史/工具调用/系统提示时。
- 需要生产级密钥管理时。
- 需要取消、重试、限流、成本核算时。
- compileSdk 升 37 / AGP 9 迁移时。
