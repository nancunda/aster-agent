# ADR-0002: 构建基线使用 AGP 8.13，AGP 9 作为迁移候选

- 状态：Accepted（生产骨架）
- 日期：2026-11-28
- Owner：Build Platform
- 关联：`docs/spikes` 中的 AGP 9 证据（spike 仓库）

## 背景

已验证两条基线：

- 基线 A：AGP 8.13.2 + Gradle 8.13 + Kotlin 2.3.21 + JDK 17；门禁全绿。
- 基线 B：AGP 9.5.3 + Gradle 9.6.1 + Kotlin 2.4.21 + JDK 17；在 spike 工程上 full build + 门禁通过。

基线的已知风险：

- AGP 9 的 built-in Kotlin 不允许 Android 模块应用 `org.jetbrains.kotlin.android`。
- detekt 1.23.8 只在 JVM 模块验证；Android built-in Kotlin 场景未验证。
- BCV 0.18.2 只在 JVM 契约模块验证；Android library 的 `apiDump/apiCheck` 可能不注册。
- dependency-analysis 3.20.4 对 AGP 9.5.3 仅警告支持范围到 9.3.1。

## 决策

生产骨架先使用基线 A：

```text
AGP 8.13.2
Gradle 8.13
Kotlin 2.3.21
JDK 17
compileSdk 36
minSdk 26
```

AGP 9 作为迁移候选，不进入当前基线；满足以下条件后再评估：

1. Android library 的 BCV/ABI 负向测试通过。
2. detekt 在 Android built-in Kotlin 模块上通过，或明确只用于 JVM 模块。
3. dependency-analysis 正式声明支持 AGP 9.5+。

## 后果

- 正向：构建/门禁/依赖分析全部稳定；团队可以立即并行开发。
- 负向：未来需要一次 AGP 9 迁移。
- 约束：不得在 feature PR 中升级 AGP/Gradle/Kotlin；构建栈升级走专门 ADR/PR。

## 证据

- `./gradlew :app:assembleDebug` 成功。
- `./gradlew check` 全绿。
- `./gradlew buildHealth` 无 violation。
- `:core:contract:apiCheck`、`:app:assertModuleGraph` 生效。
