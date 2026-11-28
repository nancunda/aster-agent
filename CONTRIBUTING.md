# 贡献指南（Contributing to Aster Agent）

感谢你愿意改进 Aster Agent。本文说明本地环境、门禁、分支约定和 PR 流程。
提交贡献即表示你同意按本仓库的 Apache License 2.0 授权该贡献。

## 1. 行为准则与安全问题

- 参与项目即表示同意遵守 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。
- 发现安全漏洞时**不要**开公开 Issue，请按 [SECURITY.md](SECURITY.md) 私密报告。
- 不要在 Issue、PR、日志或截图中粘贴真实 API Key、keystore、用户对话或设备标识。

## 2. 环境准备

| 项目 | 要求 |
|---|---|
| JDK | 17（CI 使用 Eclipse Temurin 17） |
| Android SDK | Platform 36、Build-Tools 36.0.0、Platform-Tools |
| Gradle | 使用仓库自带 `gradlew` / `gradlew.bat`，不要另装 Gradle 替代 |
| 系统 | Windows、Linux、macOS 均可；hook 需在 Git Bash 下可运行 |

首次配置：

```powershell
# Windows PowerShell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME = 'D:\Android\Sdk'
```

```bash
# Linux / macOS / Git Bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=$HOME/Android/Sdk
```

- `local.properties`、`keystore.properties`、`*.jks`、`*.keystore` **不得入库**，已在 `.gitignore` 中忽略。
- `local.properties` 只放本机 SDK 路径和本地调试配置；不要提交真实 Key。
- release 构建不含客户端长期 Key；生产环境必须通过后端代理/短期令牌接入模型厂商。

## 3. 安装提交钩子（推荐，首次必做）

仓库使用版本化的 `.githooks/`，不依赖 `.git/hooks` 中的本地副本。

```powershell
# Windows PowerShell
.\tools\dev\install-hooks.ps1
```

```bash
# Linux / macOS / Git Bash
./tools/dev/install-hooks.sh
```

脚本会执行 `git config core.hooksPath .githooks`，并在文件已被跟踪时设置可执行位。

钩子行为：

| Hook | 作用 |
|---|---|
| `pre-commit` | 拒绝暂存 `local.properties`、`keystore.properties`、`*.jks`、`*.keystore`、`*.p12`、`.env`；扫描暂存 diff 中的 GitHub token、`sk-` Key、AWS `AKIA`、私钥块等 |
| `commit-msg` | 校验 Conventional Commits；允许 `merge:`、`fixup!`、`squash!`（以及 Git 原生 `Merge ...`） |
| `pre-push` | 运行 `check`、`buildHealth`、`:core:contract:apiCheck`、`:app:assertModuleGraph`；可用 `SKIP_GRADLE_HOOK=1` 临时跳过 |

误报时优先改写为明显的占位符（例如 `ghp_...EXAMPLE`）。确需绕过钩子时使用
`git commit --no-verify` / `SKIP_GRADLE_HOOK=1 git push`，并在 PR 中说明原因；CI 仍会执行门禁。

## 4. 门禁与测试矩阵

提交前至少运行受影响模块的测试和静态检查；合并前必须通过完整门禁。

```bash
# 完整本地门禁（与 CI 等价的核心任务）
./gradlew --no-daemon check buildHealth :core:contract:apiCheck :app:assertModuleGraph :app:assembleDebug

# 分项执行
./gradlew check                 # 单测 + ktlint + detekt + Lint + Konsist/ArchUnit
./gradlew buildHealth           # dependency-analysis
./gradlew :core:contract:apiCheck
./gradlew :app:assertModuleGraph
./gradlew :app:assembleDebug
```

Windows 本地汇总脚本（生成 `build/gate-reports/summary.md`）：

```powershell
.\tools\dev\ci-check.ps1 -RepoRoot (Get-Location).Path -MaxWorkers 2
```

| 层级 | 内容 | 何时运行 |
|---|---|---|
| JVM 单测 | `core:*`、`feature:*`、`adapter:*` 的 unit tests | 每次改动 |
| 架构测试 | `:architecture-tests` 的 Konsist + ArchUnit | 改模块边界、包结构、依赖时 |
| 静态检查 | ktlint、detekt、Android Lint、BCV `apiCheck` | 每次 PR |
| 依赖卫生 | `buildHealth` | 每次 PR |
| 模块图 | `:app:assertModuleGraph` | 新增/调整模块依赖时 |
| Instrumentation | Compose UI、Room/迁移、app 导航与 fake 驱动 | 涉及 UI/存储/导航时，需真机或模拟器 |

真机测试命令见 README「实机测试」。没有设备时在 PR 中说明未运行的原因，不要伪造结果。

## 5. 分支与 worktree

- `main` 为受保护分支，只接受 PR；不要直接推送。
- 分支命名：`<type>/<short-topic>`，例如 `feat/conversation-search`、`fix/ime-insets`、`docs/github-standards`、`chore/deps`。
- 一个分支只做一件事，避免混入无关格式化或重构。
- 并行开发使用独立 worktree（见 `docs/architecture/worktree-playbook.md`），目录建议 `wt/<topic>`；不要在同一个工作目录切换大量未提交改动。
- 合并后删除远程/本地分支；发布标签使用 `v<semver>`。

## 6. 提交信息（Conventional Commits）

格式：

```text
<type>(<scope>)!: <subject>

[optional body]

[optional footer]
```

允许的 type：`build`、`chore`、`ci`、`docs`、`feat`、`fix`、`perf`、`refactor`、`revert`、`style`、`test`。

示例：

```text
feat(chat): add conversation search entry
fix(storage): handle v2 to v3 migration for empty titles
docs(github): document repository rulesets
chore(deps): bump kotlinx-coroutines to 1.10.2
feat(api)!: change ChatFeature contract
```

- scope 使用模块或领域名（`chat`、`storage`、`llm`、`ci`、`release` 等）。
- 破坏性变更使用 `!` 并在 footer 写 `BREAKING CHANGE:`。
- 合并提交允许 `merge:` 前缀或 Git 原生 `Merge ...`；变基辅助提交允许 `fixup!`、`squash!`，合并前应整理。
- 不要用 `update`、`fix`、`wip` 之类的裸消息。

## 7. Pull Request 流程

1. 从最新 `main` 创建分支，完成最小可评审改动。
2. 运行门禁，UI 变更附截图/录屏（浅色 + 深色，手机 + 平板宽度如适用）。
3. 填写 PR 模板：变更说明、测试/门禁、截图、密钥检查、发布影响、关联 Issue。
4. 确认没有提交 `local.properties`、keystore、`.env`、真实 token、用户数据。
5. 至少 1 名 reviewer 审核；单人维护阶段由 owner 自查并确保 CI 全绿。新增第二位维护者后启用必需审批和 Code Owners 审核。
6. 使用 Squash merge，保持 `main` 线性历史；PR 标题遵循 Conventional Commits。
7. 不要强制推送 `main`，不要绕过必需检查（管理员绕过也应避免）。

## 8. 密钥与敏感数据

- 禁止提交任何形式的长期凭据：LLM API Key、GitHub token、AWS key、签名私钥、`.env`。
- 调试日志不要输出 Authorization、完整 prompt、工具参数、Room 内容或用户标识。
- 如误提交：立即吊销/轮换凭据，清理 git 历史（私有仓库可在公开前重写），检查 Actions 日志与缓存，并按 `SECURITY.md` 记录事件。
- CI **不需要**真实 LLM Key；测试使用 fake 或本地 mock。

## 9. 许可证与贡献条款

- 本仓库使用 [Apache License 2.0](LICENSE)，版权行为 `Copyright 2026 Aster Agent contributors`。
- 依 Apache-2.0 第 5 条，除非你明确另行声明，你有意提交并被纳入本项目的贡献按 Apache-2.0 授权，不附加额外条款。
- 不需要签署 CLA；提交 PR 即确认你有权提交该内容，且内容不侵犯第三方权利。
- 新增或升级依赖时，同步检查许可证并更新 `THIRD_PARTY_NOTICES.md`；不要引入不兼容的 copyleft 依赖。
- 第三方商标归属见 `NOTICE`。

## 10. 文档与问题

- 仓库配置与发布流程：`docs/github/repository-setup.md`。
- 架构与门禁：`docs/architecture/gate-spec.md`、`docs/architecture/module-map.md`。
- 发布检查：`docs/release/checklist.md`、`docs/release/signing.md`、`docs/release/security.md`。
- 普通问题使用 Issue 模板；安全问题和密钥泄露走私密通道。

再次感谢你的贡献。
