# git worktree 并行开发手册（Draft）

- 状态：Draft，已在本机 spike 验证
- 日期：2026-11-28
- 依据：`docs/spikes/worktree-parallel.md`、`docs/spikes/toolchain.md`
- 适用：Android 多模块 + Gradle + Windows + 多 AI/人类并行任务

## 1. 前提与并行度

本机实测：i5-9300H 4C/8T，15.9GB RAM，C 盘约 20GB 空闲，D 盘约 90GB。

建议：
- 活跃 worktree：**2 个**；最多 3 个轻量任务。
- 同时全量构建：**1 个**；其他 worktree 只跑目标模块。
- 2 个 Debug 构建可并发：无 CC 峰值约 2.9GB；CC 冷启动峰值约 4.8GB。
- `clean`、`assembleRelease`、instrumentation：**串行**。
- 同时开模拟器时：只跑 1 个 worktree 的构建。

## 2. 任务切分

| 切分方式 | 适用 | 不重叠保证 | 风险 |
|---|---|---|---|
| 按 Gradle 模块 | 最推荐 | 一个 worktree 一个模块 | 共享 settings/版本目录 |
| 按 feature（api+impl） | 推荐 | 一个 feature 一个 worktree | 跨 feature 契约要先冻结 |
| 按端口/适配器 | 推荐 | 一个 adapter 一个 worktree | Port 变更要先合并 |
| 按契约模块 | 必须单独 | 契约 PR 先合并 | 不能和实现混在一个 PR |
| 按层（domain/UI） | 不推荐 | 容易跨多个 feature | 冲突面大 |

任务卡必须包含：ID、owner、分支、worktree 路径、allowed paths、依赖契约、禁止修改路径、验收命令、基线 commit、TTL、设备需求。

## 3. worktree 与分支规范

```powershell
git fetch --prune origin
git worktree add -b feat/ABC-123-chat ..\wt\ABC-123 origin/main
cd ..\wt\ABC-123
git push -u origin HEAD
```

命名：
- `feat/<ticket>-<slug>`
- `fix/<ticket>-<slug>`
- `contract/<ticket>-<slug>`
- `spike/<ticket>-<slug>`
- `chore/<ticket>-<slug>`

规则：
- 一个 worktree 一个分支；同一分支不能双开。
- 目录与主仓库平级，不嵌套。
- 每日 rebase `origin/main`；分支寿命 ≤ 3 个工作日。
- 新 worktree 没有 `local.properties`；用 `ANDROID_HOME` 或从主 worktree 复制（不提交）。
- 删除前先 `gradlew --stop`、关 IDE、关文件句柄。

清理：

```powershell
cd ..
git worktree remove ..\wt\ABC-123
git worktree prune
git branch -d feat/ABC-123-chat
```

## 4. 契约先行

1. 契约 PR 只包含接口、DTO、错误码、契约测试、版本说明。
2. 契约先合并到 main；打 tag 或记录 SHA。
3. 实现 worktree rebase 到契约基线，再并行开发。
4. 契约变更：提案 → 架构 owner 评审 → 合并 → 通知消费者 → 消费者 rebase。
5. 禁止临时复制 DTO 绕过契约。
6. 合并顺序：contract → domain/application → adapter → feature impl → app wiring。

本机实测：契约合并时出现真实冲突（ktlint 多行格式 vs 旧单行 + 新 `AgentTrace`），解决方式是保留格式 + 保留新类型；`apiCheck` 通过。

## 5. 模块所有权与共享文件

| 文件/目录 | Owner | 策略 |
|---|---|---|
| `settings.gradle.kts` | build captain | 模块预注册；功能 PR 不改 |
| `gradle/libs.versions.toml` | dependency owner | 单一写入者；依赖列车 |
| 根 `build.gradle.kts` / `build-logic/` | build captain | 平台 PR + 全量 CI |
| `gradle.properties` | build captain | CC 输入；修改会让所有 worktree CC 失效 |
| CI workflows | ci owner | 只由 CI owner 修改 |
| `detekt-baseline.xml` / `lint-baseline.xml` | gate owner | 只允许专门 PR 更新 |
| `architecture/`、waivers | architect | 规则/豁免单独 PR |
| `CODEOWNERS` | repo admin | 单独 PR |
| `local.properties` / `.idea/` | 各 worktree | 不提交 |

**集中变更窗口**：每天固定时段合并共享文件 PR；功能 worktree 不碰共享文件。  
**预注册模块**：并行开始前一次性把所有模块写入 settings；功能 PR 只填实现。

## 6. 依赖与锁文件

- 版本目录唯一事实源；模块 build 文件禁止硬编码版本。
- 新依赖走“依赖变更 PR”：用途、许可证、包体、替代方案、移除计划。
- Renovate/Dependabot 分组升级；不在功能 PR 升级 AGP/Gradle/Kotlin。
- dependency verification / lockfile 的 `--write-locks` 只在专门 PR 执行。
- 依赖变更后跑 `buildHealth` + 全量 `check`。
- 冲突由 dependency owner 解决；功能作者不自行选版本。

## 7. 每 worktree CI

| 阶段 | 内容 | 目的 |
|---|---|---|
| 本地快速循环 | 目标模块 test/lint/detekt/ktlint | 分钟级反馈 |
| pre-push | 目标模块 check + 架构测试 | 防止明显违规进 PR |
| PR CI | `check`、`buildHealth`、`apiCheck`、`assertModuleGraph`、`assembleDebug` | 统一门禁 |
| Merge queue | 组合构建 + 关键测试 | 防“各自绿、合起来红” |
| Nightly | instrumentation、截图、性能、评测 | 重测试 |

要求：
- 每个 worktree 独立跑，不依赖“我本地过了”。
- CI 使用与本地一致的 JDK/Gradle/AGP 矩阵。
- 失败保留报告/截图/日志；不“重跑直到绿”。
- 禁止 `[skip ci]` 绕过；紧急修复也要最小门禁。

## 8. 合并策略

- 合并前 rebase 到最新 main；保持线性历史。
- 必须走 merge queue 或等价合并列车；不支持时用脚本串行合并。
- 冲突责任人：后合并的 PR 作者；共享文件冲突升级 build captain；架构冲突升级 architect。
- 合并顺序按契约依赖 DAG，不按“谁先写完”。
- 共享文件变更集中在固定窗口。
- 回滚：保留可回滚的 merge commit/标签；门禁失败优先回滚，不绕过。

## 9. 生命周期

```text
提出任务 → 任务卡 → worktree/分支 → 开发 → 本地门禁
→ PR → 评审 → merge queue → 合并 → 清理 → 关任务
```

TTL：
- feature ≤ 3 个工作日
- spike ≤ 1 个工作日
- 每日检查僵尸 worktree；每周清理

清理清单：
- [ ] PR 已合并/关闭
- [ ] `gradlew --stop`
- [ ] 关闭 IDE/文件句柄
- [ ] `git worktree remove`
- [ ] `git worktree prune`
- [ ] 删除本地分支
- [ ] 释放设备/模拟器
- [ ] 更新任务板

## 10. 并行开发观测

- 看板：Backlog / Ready / In Worktree / In Review / Gate / Merge Queue / Done。
- 任务卡显示：worktree、分支、owner、依赖契约、门禁状态、TTL。
- `tools/dev/worktree-status.ps1` 输出：路径、分支、HEAD、dirty、ahead/behind、locked/prunable。
- 指标：并行任务数、门禁通过率、冲突率、返工率、平均合并时间、僵尸 worktree 数。

## 11. Windows 专项

- `core.longpaths=true` 已开启；但仍建议短路径 `D:\dev\wt\ABC-123`。
- `core.autocrlf=true` 必须配 `.gitattributes`；源码 LF，`.bat` CRLF，jar/png binary。
- 删除 worktree 前先停 Gradle/Kotlin daemon、关 Studio；Windows 文件锁会导致 remove 失败。
- 同时只开 1 个模拟器；不同 worktree 用 `ANDROID_SERIAL` 或不同 AVD。
- 杀毒排除 `GRADLE_USER_HOME`、项目目录、SDK；不要关闭实时保护。
- `local.properties`、`.idea/`、`build/` 每个 worktree 独立。

## 12. 本机已验证

| 项 | 结果 |
|---|---|
| worktree 创建/分支隔离 | 通过 |
| 契约先行 + 合并冲突解决 | 通过 |
| 双 worktree 并发 Debug 构建 | 通过（54.4s / 2.9GB） |
| 开启 CC 后并发 | 通过（热 28.2s / 4.8GB 冷峰值） |
| configuration cache 单 worktree | 通过；check 复用 3s |
| instrumentation | 通过（API 36，1 test） |

## 13. 待确认

- 仓库托管与 CI：GitHub/GitLab/自建？merge queue 是否可用？
- 最大并行 worktree 数、TTL、共享文件 owner。
- 是否允许 AI Agent 各自占一个 worktree；谁负责合并。
- 分支策略：squash 还是 merge commit？是否要求线性历史。
- 契约模块是否独立发布，还是同仓 project 依赖。
- 设备测试：AVD、真机、GMD、云设备农场。
