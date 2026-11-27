# ADR-0001: 采用 App 内逻辑微服务 + 六边形架构

- 状态：Accepted
- 日期：2026-11-28
- Owner：Architecture
- 关联：P0-1 = A；手机端运行；云端 LLM API

## 背景

已确认：

1. “微服务”指 **App 内逻辑微服务**，不是把 Android 拆成物理部署服务。
2. App 运行在手机端。
3. LLM 通过云端 API 调用，不在端侧跑模型。

因此需要在不引入分布式系统的前提下，获得清晰的模块边界、可并行开发和可测试的领域逻辑。

## 决策

采用 **模块化单体（modular monolith）+ 六边形架构（Ports & Adapters）**：

- 每个 feature 是一个逻辑服务，拥有 `api` 契约与 `impl` 实现。
- `core:domain` / `core:application` / `core:contract` 为纯 Kotlin JVM，不依赖 Android。
- `feature:*:api` / `core:contract` 是跨模块契约；其他模块只能依赖 `api`，不能依赖 `impl`。
- `adapter:*` 实现外部能力（LLM、存储、观测等），由 `:app` 组合根装配。
- 所有跨边界调用走 Port 接口；框架类型不进入 domain/application。
- 不使用 AIDL/Binder/进程间调用作为 App 内部模块通信；保持进程内契约。

## 备选

| 方案 | 优点 | 缺点 | 未选原因 |
|---|---|---|---|
| 单体单模块 | 最快 | 边界消失，无法并行 | 不满足并行/门禁要求 |
| 物理微服务 + App 客户端 | 独立部署 | 对手机端过重；需要后端/运维 | P0-1 明确选 A |
| 多 APK/动态特性 | 独立发布 | 复杂、Play 限制、共享状态难 | 当前阶段不需要 |

## 后果

- 正向：模块边界可门禁、feature 可并行、domain 可纯 JVM 测试。
- 负向：模块数量增加，构建配置与契约管理成本上升。
- 约束：`feature:*:impl` 之间不得直接依赖；跨 feature 必须通过 `api` 或 `core:application`。
- 后续如出现真实后端，可在 `adapter` 层增加 HTTP/gRPC 契约，不改变 domain 边界。

## 证据

- `architecture-tests` 的 Konsist/ArchUnit 规则。
- `:app:assertModuleGraph` 白名单。
- `./gradlew check` 通过。
