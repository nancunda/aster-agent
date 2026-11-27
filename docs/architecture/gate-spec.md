# 架构门禁规范（生产骨架）

- 日期：2026-11-28
- 依据：`docs/adr/`、`docs/architecture/module-map.md`
- 目标：把模块边界、契约、依赖和代码规范变成可执行门禁。

## 1. 原则

1. Fail closed：门禁失败不得合并。
2. Shift left：编译期/单测期优先。
3. 单一事实源：规则集中在 `architecture/`、`build-logic/`、CI。
4. 证据化：失败输出规则 ID、文件、行号。
5. 豁免显式、有 owner、有到期日。

## 2. 门禁矩阵

| ID | 门禁 | 规则 | 机制 |
|---|---|---|---|
| G1 | 模块依赖方向 | domain/application 不依赖 Android/UI/adapter | Kotlin JVM 模块 + Konsist + ArchUnit |
| G2 | 端口/适配器 | 用例只依赖 Port；不直接依赖 HTTP/DB/第三方 SDK | detekt ForbiddenImport + 评审 |
| G3 | 跨 feature | 只依赖 `feature:*:api`，禁止 `impl` | modules-graph-assert + `internal` |
| G4 | 循环依赖 | 模块/包/类级无环 | Gradle + ArchUnit slices |
| G5 | API 契约 | 公共 API 变更显式声明 | `explicitApi()` + BCV `apiCheck` |
| G6 | 代码规范 | ktlint/detekt/Lint/Konsist/ArchUnit | `check` |
| G7 | CI | PR 必须通过架构/依赖/单测/构建/静态分析 | 本地 `ci-check`；远程待接 |
| G8 | ADR | 关键决策/边界变更 | `docs/adr/` |
| G9 | 豁免 | 显式、可追踪、有时限 | `architecture/waivers.json` |
| G10 | 观测 | 通过率/耗时/豁免数 | gate report |

## 3. 工具映射

| 能力 | 工具 | 当前范围 |
|---|---|---|
| 模块图 | modules-graph-assert | `:app` 白名单 |
| 源码层 | Konsist | domain/application/feature/adapter/app |
| 字节码层 | ArchUnit | domain 不依赖 Android；application 不依赖 feature/adapter |
| API 契约 | BCV | `:core:contract`（JVM） |
| 代码规范 | ktlint + detekt + Android Lint | JVM 模块 detekt；全模块 ktlint |
| 依赖卫生 | dependency-analysis | 全模块 `buildHealth` |
| 豁免 | PowerShell validator | `architecture/waivers.json` |

## 4. 豁免

```json
[
  {
    "id": "ARCH-WA-001",
    "rule": "G1",
    "path": ":legacy:data",
    "owner": "@team",
    "reason": "migration",
    "ticket": "ABC-123",
    "expires": "2027-03-31",
    "approved_by": "@architect"
  }
]
```

- 不允许内联 `@Suppress` 作为架构豁免。
- 过期自动失败。
- 审批人：architecture owner + tech lead。

## 5. CI 分层

| 层 | 内容 |
|---|---|
| 本地快速 | 目标模块 test/lint/detekt/ktlint |
| pre-push | 目标模块 check + 架构测试 |
| PR | `check` + `buildHealth` + `apiCheck` + `assertModuleGraph` + `assembleDebug` |
| Merge queue | 组合构建 + 关键测试（远程待接） |
| Nightly | instrumentation、截图、性能、评测 |

## 6. 当前证据

- `./gradlew check` 全绿。
- `./gradlew buildHealth` 报告为空。
- `:core:contract:apiCheck` 存在。
- `:app:assertModuleGraph` 通过。
- `architecture-tests` 的 Konsist/ArchUnit 通过。

## 7. 待确认

- 门禁严格度：阻断 vs 警告。
- domain 是否允许 `javax.inject`/coroutines/serialization。
- 是否所有模块 `explicitApi`。
- 豁免审批人与时限。
- 远程 CI/merge queue。
