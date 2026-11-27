# 关键内部能力候选对比（Research）

- 状态：Research，未做最终选型
- 日期：2026-11-28
- 范围：状态管理、校验、存储、状态机，以及 Agent 场景的特殊要求
- 说明：版本/维护状态来自检索，0.x 库需用本机 release 构建复核

## 1. 状态管理

| 候选 | 优势 | 主要风险/限制 |
|---|---|---|
| Circuit | Compose-native、MVI/导航、Slack 生产验证 | 0.x 演进；`rememberRetained` 不保证进程死亡；需持久层重建 |
| Orbit MVI | ViewModel + MVI 接近传统 Android；`orbit-test` | `SavedStateHandle` 不是可靠持久化；大状态不适合 Bundle |
| Mavericks | Airbnb 生产验证；`@PersistState` | Android-only；持久化受 Bundle 限制；Compose 集成较薄 |
| MVIKotlin | KMP、纯 reducer/executor 易测 | feature complete；无内建进程死亡恢复；样板多 |
| Decompose | 组件生命周期 + 状态保持 + 导航 | 不是状态管理库；component tree 样板多 |
| Fluxo | 统一 MVI/FSM 思路 | Alpha/SNAPSHOT，无生产证据；不能按稳定库评估 |
| 纯 StateFlow/MVI | 零依赖、完全可控 | 自建队列、持久化、取消、重试；`SharedFlow` 可能丢事件 |

**Agent 结论**：进程死亡恢复不能依赖 UI 状态容器；必须把 run/event/tool/approval 写入数据库，UI 从持久层重建。

## 2. 校验

| 候选 | 优势 | 限制 |
|---|---|---|
| Konform | KMP、零依赖、DSL | 0.x；发布节奏低；同步 only；无 JSON Schema |
| Valiktor | 简单 | 2020 年后基本停止维护；不建议新项目 |
| Arrow Raise | 类型化错误、函数式、KMP | 学习曲线；是控制流不是 schema；累积错误需额外处理 |
| JSON Schema | 工具参数 wire contract 的标准 | 需限制 `$ref`/大小/深度；错误消息需映射；R8 keep |
| kotlinx.serialization + 自定义 | 官方、编译期、KMP | 无 JSON Schema；默认值/未知字段可能掩盖问题 |

**建议方向（待确认）**：表单/领域用 typed validation；工具参数用 JSON Schema 作为 wire contract，再解码 + 策略校验；统一 `ValidationIssue` 错误模型。

## 3. 存储

| 候选 | 优势 | 限制 |
|---|---|---|
| Room 3 | 官方、KMP、KSP、迁移测试、Flow | 3.x 包名/构件变化；KSP-only；多模块 schema 组织复杂 |
| SQLDelight 2.4 | SQL-first、KMP、schema dependency | 多模块要求同 DB 名/唯一包名；迁移集中在 root；无内建加密 |
| DataStore 1.3 | 轻量、KMP、Flow、Tink 加密 | 不是数据库；无查询/join；不适合大状态 |
| ObjectBox 6 | 快、自带 vector search | Gradle plugin GPLv3；AGP 9 需 legacy-kapt；无 KSP；许可证混合 |
| Realm | 历史性能好 | 2025-09-30 EOL；仅 community；无安全更新 |
| SQLCipher | Room 3 官方支持；加密 | 密钥管理、明文迁移、16KB、native 包体 |
| sqlite-vec | 向量检索 | pre-1.0；Android 需 bundled SQLite；与 SQLCipher 组合难；16KB |

**Agent 结论**：存储选型的核心不是 ORM，而是 schema owner、单写者、迁移 CI、加密/向量扩展；每模块拥有自己的表/DAO，迁移由 DB owner 统一入口。

## 4. 状态机

| 候选 | 优势 | 限制 |
|---|---|---|
| KStateMachine | 层级/guard/可视化/持久化辅助；KMP | 0.x；BSL-1.0；snapshot 不恢复 history；结构变更需迁移 |
| Monaka | 单 actor、类型安全、Compose helpers | 0.1.x；社区小；effects 无 replay；无 durable store |
| Fluxo | 统一 MVI/FSM | Alpha；不是层级 FSM；无生产证据 |
| 自研 sealed FSM | 完全可控、审计友好、零依赖 | 自建队列/持久化/取消/重试/可视化 |

**建议边界（待确认）**：run 级用自研事件溯源 + sealed state + 纯 reducer；复杂工具编排子机可评估 KStateMachine；库内部状态不作为审计源。

## 5. Agent 场景特殊要求

- 流式 UI：delta 批处理、单调 `seq`、最终消息落库、限制重组。
- 取消：`cancelAndJoin`、关闭 SSE/WebSocket、工具 cancel、终态持久化；取消后不自动重放非幂等工具。
- 审批中断：持久化 `PendingApproval`、幂等决策、过期、审计。
- 长任务恢复：event log + checkpoint + WorkManager/前台服务 + lease/heartbeat。
- 工具参数：JSON Schema + 解码 + 策略校验 + 审批 + 幂等键。
- 审计：append-only event、`(run_id, seq)` 唯一、hash chain、保留/脱敏。
- 离线队列：transactional outbox、按会话保序、去重键、WorkManager。
- 测试：注入 Clock/IdGenerator、单线程 dispatcher、golden event log、property-based reducer。

## 6. 最小 spike 清单

| # | 验证 | 通过标准 |
|---|---|---|
| 1 | 进程死亡中的流式恢复 | 已提交 token 零丢失/零重复；恢复 p95 < 300ms |
| 2 | 审批中断恢复 | 100% 恢复；重复决策只执行一次 |
| 3 | 取消 + 重试幂等 | 非幂等工具零重复副作用；取消 p95 < 500ms |
| 4 | 事件回放/快照 | 10k 事件回放 p95 < 500ms；hash 一致 |
| 5 | Room 3 多模块迁移 | v1→v2 迁移测试通过；schema JSON 提交 |
| 6 | SQLDelight 多模块 | 同 DB 名/唯一包名；root 迁移通过 |
| 7 | SQLCipher + 16KB + R8 | 错误 key fail closed；16KB 对齐；release 无 missing class |
| 8 | sqlite-vec | 扩展加载；recall@10 ≥ 0.95；查询 p95 < 50ms |
| 9 | JSON Schema on Android | 错误映射完整；1k 次 < 100ms；无远程 $ref |
| 10 | Compose 流式性能 | 50 token/s 持续 60s；jank < 1% |

## 7. 待确认

- 状态管理：Circuit / Orbit / Mavericks / 自研？
- 存储：Room 3 / SQLDelight / DataStore + 文件？
- 状态机：自研 / KStateMachine？
- 校验：JSON Schema 库与 typed validation 的边界？
- 是否引入 KMP？影响存储/状态管理/FSM 选型。
- 进程死亡/审批/取消的验收阈值。
