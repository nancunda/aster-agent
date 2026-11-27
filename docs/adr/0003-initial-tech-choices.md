# ADR-0003: 初始技术栈与内部能力选择

- 状态：Proposed（初始骨架；可按 spike 结果替换）
- 日期：2026-11-28
- Owner：Architecture
- 关联：`docs/research/component-candidates.md`（spike 仓库）

## 背景

P0 已确认：手机端 App + 云端 LLM API + 模块化单体。当前需要一个可运行的最小垂直切片，同时避免过早锁定重框架。

## 决策

| 能力 | 初始选择 | 理由 | 替换触发条件 |
|---|---|---|---|
| UI | 原生 Activity（骨架）；生产目标 Compose | 先验证 wiring，避免 UI 依赖干扰门禁 | 进入真实聊天 UI 时切 Compose |
| 状态管理 | `StateFlow` + immutable `ChatUiState` | 零框架锁定、易测 | 状态复杂度/恢复需求上升时评估 Circuit/Orbit |
| 领域状态机 | `sealed interface AgentRunState` + 用例内显式状态 | Agent loop 线性、可审计 | 出现层级/并行状态机时评估 KStateMachine |
| 存储 | `ConversationRepository` Port + 内存适配器 | 先跑通流程；避免 Room schema 过早设计 | 需要持久化/迁移时引入 Room 3 |
| 校验 | `ToolArgumentValidator` Port（待加）；JSON Schema 为生产方向 | 工具参数不可信；schema 是 wire contract | 接入真实工具调用时实现 |
| LLM | `LlmGateway` Port + `FakeLlmGateway` | 先验证流式契约；不绑定供应商 | 接真实 API 时加 HTTP/SSE adapter |
| 网络 | 暂未引入 | 当前是 fake；避免无意义依赖 | HTTP adapter 时选 Ktor/OkHttp |
| DI | 手动组合根（`:app`） | 骨架简单、边界清晰 | 模块/作用域复杂后评估 Hilt |
| 观测 | `TelemetryPort` + `NoopTelemetry` | 领域不依赖 vendor | OTel Android 支持 compileSdk 36/37 后接入 |
| 评测 | 暂未实现 | 先有 trace/事件模型 | 有 golden task 后加 `eval` 模块 |
| 并发 | Kotlin Coroutines/Flow | 流式/取消/结构化并发 | 无 |

## 备选

- 状态管理：Circuit、Orbit、Mavericks、MVIKotlin、Decompose。
- 存储：Room 3、SQLDelight、DataStore + 文件。
- 状态机：KStateMachine、Monaka、自研 sealed FSM。
- 校验：Konform、Arrow Raise、JSON Schema。
- DI：Hilt、Koin、Kotlin Inject。
- 网络：Ktor、Retrofit/OkHttp。

## 后果

- 正向：当前骨架依赖少、构建快、门禁清晰。
- 负向：UI/存储/网络/DI 都是“可替换的占位”，不是最终生产实现。
- 约束：替换时必须保持 Port 签名与模块依赖方向；不得把框架类型泄漏到 domain/application。

## 版本约束（2026-11-28 实测）

- Compose BOM 选用 `2026.06.01`（Compose UI `1.11.4`），可在 AGP 8.13.2 / compileSdk 36 上构建。  
  `2026.11.01`（Compose UI 1.13）要求 compileSdk 37 + AGP 9.1+，当前基线不可用。
- Room 使用 `2.8.5`；Google Maven 当前未发布 Room 3 制品，研究文档中的 3.0.3 需以实际元数据为准。
- KSP 使用 `2.3.14`，与 Kotlin 2.3.21/AGP 8.13 的组合由 storage-room spike 验证。

## 证据

- `:app` 使用 `FakeLlmGateway` + `InMemoryConversationRepository` + `NoopTelemetry` 跑通聊天流程。
- `architecture-tests` 验证层方向。
- `./gradlew check` 通过。
