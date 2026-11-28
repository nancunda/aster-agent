# GitHub 仓库配置与发布流程

本文记录 `nancunda/aster-agent` 的仓库设置、分支保护、CI、依赖更新和发布约定。
仓库当前为 **private**；配置项以 GitHub 当前 UI 为准，若套餐不支持某项功能，
在对应条目中记录替代方案。

## 1. 仓库基本信息

| 项 | 值 |
|---|---|
| 仓库 | `nancunda/aster-agent` |
| 可见性 | private（公开前见第 11 节） |
| 默认分支 | `main` |
| 许可证 | Apache-2.0（`LICENSE`、`NOTICE`） |
| 代码所有者 | `@nancunda`（`.github/CODEOWNERS`） |
| CI | `.github/workflows/ci.yml`，job `verify` |
| 依赖更新 | `.github/dependabot.yml`（Gradle + GitHub Actions，weekly） |
| 安全报告 | GitHub Security Advisories（见 `SECURITY.md`） |

## 2. 分支模型

- `main` 始终可构建，只接受经过 PR 和 CI 的变更。
- 功能/修复分支：`<type>/<short-topic>`，例如 `feat/conversation-search`、`fix/ime-insets`。
- 并行任务使用独立 worktree（建议 `wt/<topic>`），不要在一个工作目录混入多个未完成改动。
- 合并策略：**Squash merge**；PR 标题使用 Conventional Commits，作为 squash 后的提交标题。
- 合并后自动删除 head branch；不保留长期 `develop` 分支。
- 禁止直接 push、force push 或删除 `main`。

## 3. `main` 分支保护 / Ruleset

> **当前仓库状态（2026-11-28）**：`nancunda/aster-agent` 已改为 **public**，
> 并已启用 classic branch protection：
> `enforce_admins=true`、required check `verify`、strict up-to-date、required PR、
> linear history、禁止 force push/删除、要求 conversation resolution。
> Secret scanning + push protection 与 private vulnerability reporting 已启用。
>
> 后续所有改动必须走分支 + PR；本文件下方的 Ruleset 配置与当前 classic protection 等价。

在 **Settings → Rules → Rulesets → New branch ruleset** 创建，Target 选 `main`，
Enforcement 设为 **Active**。建议配置：

- [x] Require a pull request before merging
  - Required approvals: **0（当前单人维护）**；增加第二位 maintainer 后改为 **1**
  - [ ] Dismiss stale pull request approvals when new commits are pushed（有审批后启用）
  - [ ] Require review from Code Owners（有第二位 maintainer 后启用）
  - [ ] Require approval of the most recent reviewable push（有审批后启用）
- [x] Require status checks to pass before merging
  - Required check：`CI / verify`（首次推送并运行 CI 后才会出现在列表中；
    若 Actions 显示为 `verify`，以实际名称为准）
  - [x] Require branches to be up to date before merging
- [x] Require conversation resolution before merging
- [x] Require linear history（与 squash-only 配合）
- [x] Block force pushes
- [x] Restrict deletions
- [ ] Allow bypass（默认不勾选；紧急情况由管理员临时调整并记录）

仓库 Settings → General → Pull Requests：

- [x] Allow squash merging（默认标题：Pull request title）
- [ ] Allow merge commits / rebase merging（建议关闭，保持线性历史）
- [x] Automatically delete head branches

如果使用 GitHub CLI，可先导出当前规则再修改，避免覆盖其他设置：

```bash
gh api repos/nancunda/aster-agent/rulesets
gh api repos/nancunda/aster-agent/branches/main/protection
```

> 不要求把 token 写进命令或仓库；`gh` 使用本机已有的登录态。

## 4. Actions 权限与 CI 约束

**Settings → Actions → General**：

- Actions permissions：仅允许 GitHub 官方 Actions 和必要的已验证 Marketplace Action
  （当前使用 `actions/*`、`gradle/actions/*`、`android-actions/setup-android`）。
- Workflow permissions：**Read repository contents and packages permissions**。
- 不勾选 “Allow GitHub Actions to create and approve pull requests”。
- Fork pull request 默认不共享仓库 secrets；本项目 CI 不需要任何 secret。
- 环境变量只使用非敏感值（JDK、SDK、Gradle 参数）。

CI 工作流约定：

- 触发：`push` / `pull_request` 到 `main`，以及手动 `workflow_dispatch`。
- Runner：`ubuntu-latest`，JDK 17（Temurin），Android SDK 36 / Build-Tools 36.0.0。
- 先验证 Gradle Wrapper，再执行：
  `./gradlew --no-daemon check buildHealth :core:contract:apiCheck :app:assertModuleGraph :app:assembleDebug`
- 最小权限：`contents: read`；PR 使用 concurrency 取消旧运行。
- 产物：`build/gate-reports/summary.md`、`gates.log`、Lint/detekt/ktlint 报告，保留 7 天。
- CI **不引用真实 LLM Key**；真实 API instrumentation 只在本地按需运行。
- Action 版本当前使用主版本标签（`@v4`/`@v3`）；安全要求提高时可改为固定 SHA。

## 5. Dependabot 与供应链安全

**Settings → Code security and analysis**（private 仓库部分功能取决于套餐）：

- [x] Dependabot alerts
- [x] Dependabot security updates
- [x] Secret scanning
- [x] Secret scanning push protection
- [ ] Code scanning / CodeQL（可后补；先保证 CI 的 lint/测试门禁）

`.github/dependabot.yml`：

- Gradle：weekly（周一 09:00 Asia/Shanghai），最多 5 个 PR，
  minor/patch 合并为一个 group；major 单独评估。
- GitHub Actions：weekly（周一 09:30），最多 3 个 PR，
  minor/patch 合并为一个 group。
- 依赖 PR 必须通过完整 CI；升级 Kotlin/AGP/compileSdk 时同时检查
  `docs/adr/0002-build-baseline.md`、`THIRD_PARTY_NOTICES.md` 和真机测试。
- 不默认开启 auto-merge；安全更新可优先人工评审。

## 6. 标签（Labels）

建议使用以下标签，Issue 模板已引用 `bug` / `enhancement`：

| 标签 | 用途 |
|---|---|
| `bug` | 可复现缺陷 |
| `enhancement` | 功能/改进请求 |
| `type: docs` | 文档 |
| `type: chore` | 维护/工具 |
| `type: security` | 安全相关（不含敏感细节） |
| `priority: p0` | 阻断发布/数据泄露 |
| `priority: p1` | 当前迭代必须处理 |
| `priority: p2` | 可排期 |
| `status: needs-triage` | 待分类 |
| `status: blocked` | 被外部依赖阻塞 |
| `area: ui` / `area: core` / `area: storage` / `area: llm` / `area: ci` | 影响范围 |
| `dependencies` | Dependabot / 依赖升级 |

可用 `gh label create` 批量创建（按需调整颜色）：

```bash
gh label create "type: docs" --color 0075ca --description "Documentation"
gh label create "type: chore" --color fef2c0 --description "Maintenance and tooling"
gh label create "priority: p0" --color b60205 --description "Release blocker"
gh label create "status: needs-triage" --color fbca04 --description "Needs triage"
gh label create "area: ci" --color 5319e7 --description "Build, release, and CI"
```

## 7. 版本策略

- 遵循 Semantic Versioning；`1.0.0` 之前 minor 版本可包含破坏性变更，patch 版本
  也可能包含小的行为调整（在 CHANGELOG 中说明）。
- 当前默认 `versionName = 0.1.0`、`versionCode = 1`，尚未发布。
- `versionCode` 必须单调递增；可用 `-PversionCode` / `-PversionName` 覆盖。
- 预发布使用 `-alpha.N` / `-beta.N` / `-rc.N` 后缀。
- Git tag 使用 `v<versionName>`，例如 `v0.1.0`，附注标签。
- `CHANGELOG.md` 遵循 Keep a Changelog；发布时把 `Unreleased` 条目移到新版本并写日期，
  不提前编造发布日期。

## 8. Release 流程

1. 确认 `main` CI 全绿，CHANGELOG 和版本号已更新。
2. 在本地或受控发布环境构建 release 产物（不要提交 keystore）：
   ```bash
   ./gradlew :app:assembleRelease :app:bundleRelease \
     -PversionCode=<n> -PversionName=<x.y.z>
   ```
3. 按 `docs/release/checklist.md` 检查签名、R8、网络策略、备份策略、隐私政策和
   release 内无客户端 Key（`docs/release/security.md`）。
4. 创建附注标签并推送（仅在确认版本后）：
   ```bash
   git tag -a v0.1.0 -m "Aster Agent 0.1.0"
   git push origin v0.1.0
   ```
5. 在 GitHub Releases 创建 release，引用 CHANGELOG，附上 release AAB/APK 的校验和
   与升级说明；**不要上传 debug APK**（debug 可能包含本地 Key）。
6. 需要回滚时发布新的 patch 版本；不要移动或覆盖已推送的 tag。

当前签名与上传流程为手工/受控执行，CI 不保存签名密钥。未来如需自动签名，使用
受保护的 Environment、最小权限和短期凭据，并单独评审。

## 9. CODEOWNERS 与评审

- `.github/CODEOWNERS`：`* @nancunda`，所有文件默认由仓库所有者评审。
- 当前单人维护：PR 由 owner 自查并依赖 CI；增加第二位 maintainer 后，在 Ruleset
  勾选 “Require review from Code Owners” 并把 required approvals 设为 1。
- 若 owner 暂时不可用，管理员可临时调整规则完成紧急修复，但必须在 PR 中记录原因，
  恢复规则后再合并后续变更。
- 架构/契约变更仍需遵循 `docs/architecture/gate-spec.md` 的 ADR 与豁免流程。

## 10. 许可证与安全策略

- `LICENSE`：Apache-2.0，版权行 `Copyright 2026 Aster Agent contributors`。
- `NOTICE`：项目说明与第三方商标归属；分发衍生作品时保留。
- `THIRD_PARTY_NOTICES.md`：主要依赖及许可证摘要；实际以依赖 POM 为准。
- `CONTRIBUTING.md`：贡献按 Apache-2.0 第 5 条授权，无 CLA。
- `SECURITY.md`：通过 GitHub Security Advisories 私密报告，禁止公开 Issue。
- 开启 secret scanning + push protection；提交钩子只做本地辅助。
- 新增依赖前检查许可证兼容性；不引入与 Apache-2.0 不兼容的强 copyleft 代码。

## 11. 后续公开仓库检查清单

在把仓库改为 public 之前逐项确认：

- [ ] 全历史 secret 扫描（本地工具或 GitHub secret scanning），确认没有真实 Key、
      keystore、`.env`、个人路径、内部 URL；如有，先吊销并重写历史。
- [ ] `local.properties`、`keystore.properties`、签名文件从未进入历史；`.gitignore`
      和 `.gitattributes` 生效。
- [ ] release 构建不含客户端长期 Key；隐私政策 URL 已替换为托管 HTTPS 地址。
- [x] `applicationId`（`io.github.nancunda.asteragent`）、品牌名 `Aster Agent`；v0.1.0 隐私政策见 `docs/privacy.md`，商店图标/素材仍待 Play 上架前准备。
- [ ] README 的 CI/License 徽章在公开后可访问；没有指向私有资源的链接。
- [ ] LICENSE/NOTICE/THIRD_PARTY_NOTICES 完整，依赖许可证已复核。
- [ ] SECURITY.md 的私密报告入口可用；Issue 模板、CODEOWNERS、Dependabot 正常。
- [ ] `main` ruleset 已启用，`CI / verify` 为必需检查，force push/删除被阻止。
- [ ] Actions 日志、缓存、Artifacts 不含敏感信息；Artifacts 保留期合理。
- [ ] 关闭不需要的 Discussions/Wiki/Projects，或明确其用途和 moderators。
- [ ] 准备公开的 release/tag、CHANGELOG、贡献指南和行为准则。
- [ ] 如曾误提交凭据：先轮换，再清理历史；公开后不要假设删除 commit 就安全。

## 12. 定期维护

- 每周：处理 Dependabot PR、安全公告和失败 CI。
- 每月：检查 ruleset、Actions 权限、secret scanning 告警、未使用标签。
- 每次发布：更新 CHANGELOG、版本号、release notes 和公开检查清单。
- 每季度：复核第三方许可证、Action 版本、Runner 镜像和 JDK/SDK 基线。
