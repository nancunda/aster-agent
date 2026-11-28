# 发布检查清单（Android）

本清单覆盖 Aster Agent（Android）从构建到 Google Play 分阶段发布的 P0 项。
所有命令在仓库根目录执行，JDK 17、Android SDK 36。

> 当前状态说明
>
> - `app_name` = **Aster Agent**；v0.1.0 发布使用该名称。
> - `applicationId` = `io.github.nancunda.asteragent`（GitHub 命名空间）；首次上架后无法更改。
> - release 的 `LLM_API_KEY` 固定为空，默认 base URL 为空；v0.1.0 使用用户自带模型
>   （BYOK）：Settings → Model service 填写 HTTPS 端点、Model、API Key，Key 加密存本机。
> - AI 生成内容举报入口已实现（应用内对话框 + 本地队列）；仍需要后端接收与审核流程。

## 0. 一次性上架决策

- [x] 确定 v0.1.0 `applicationId`：`io.github.nancunda.asteragent`（GitHub 命名空间）。
- [x] 隐私政策：`docs/privacy.md`，应用内链接到 GitHub 托管页面。
- [ ] 确认品牌名 `Aster Agent` 的商标与商店展示名（如后续上架 Play）。
- [ ] 准备支持邮箱、开发者账号与 Play Console 权限（GitHub Release 不需要）。
- [ ] 确定 AI 生成内容举报/反馈入口的后端处置流程（应用内入口已实现，队列当前仅本地）。
- [ ] 确认目标市场、内容分级、目标受众（是否面向儿童）。
- [ ] 准备 512×512 商店图标、Feature Graphic、截图、简短/完整描述。
- [x] `keystore.properties`、`*.jks`、`*.keystore` 已在 `.gitignore` 中。

## 1. 版本与构建

- [ ] `versionCode` 单调递增；`versionName` 与商店发布说明一致。
- [x] v0.1.0 默认值：`versionCode=1`、`versionName=0.1.0`。
- [ ] 本次发布使用 Gradle property 覆盖，例如：

```bash
./gradlew :app:bundleRelease -PversionCode=2 -PversionName=0.2.0
```

- [x] 确认 `targetSdk=36`、`minSdk=26`、`compileSdk=36`。
- [x] 确认 release 的 `LLM_API_KEY` 为空；默认 `LLM_BASE_URL` 为空，v0.1.0 通过 BYOK 配置。
- [ ] 确认 debug 仍可构建（不要用 debug 包发布）：

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
./gradlew :app:lintRelease
```

- [ ] 保存四类构建产物与 SHA-256：
      APK、AAB、`mapping.txt`、`configuration.txt`。

## 2. 签名

- [x] 已生成 v0.1.0 upload keystore（RSA 4096，10000 天，仓库外保存）。
- [x] `keystore.properties` 存在且不入库；CI 使用 `AGENT_KEYSTORE_*` secret。
- [ ] 已启用 Play App Signing（v0.1.0 仅 GitHub Release，尚未上架 Play）；上传密钥与 App Signing Key 分离。
- [x] 发布 AAB 已签名并通过校验：

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```

- [x] APK 已签名并通过校验：

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

- [x] 没有 keystore 时只能得到 unsigned 产物，禁止上传商店。
- [ ] upload key 遗失时走 Play Console 的 “Request upload key reset”，不要重建应用。

## 3. R8 / mapping

- [x] release 开启 `isMinifyEnabled=true`、`isShrinkResources=true`。
- [x] 规则文件为 `proguard-android-optimize.txt` + `app/proguard-rules.pro`。
- [x] 每次发布归档：
      `app/build/outputs/mapping/release/mapping.txt`
      `configuration.txt`、`seeds.txt`、`usage.txt`、`resources.txt`。
- [ ] 将 `mapping.txt` 上传到 Play Console（Deobfuscation file），保留至少一个大版本。
- [x] v0.1.0 release 包已安装并冷启动；BYOK 配置/加密存储由 debug instrumentation 覆盖。
- [x] 重点检查 kotlinx.serialization、OkHttp/SSE、Room、Compose 未被误裁（release 构建/lint/启动通过）。

## 4. 16 KB page size / 对齐

- [ ] 所有 native `.so` 满足 16 KB ELF 对齐（`LOAD` 段 `align 0x4000`）。
- [ ] APK 通过 zipalign 校验：

```bash
$ANDROID_HOME/build-tools/36.0.0/zipalign -c -P 16 -v 4 \
  app/build/outputs/apk/release/app-release-unsigned.apk
```

- [ ] AAB 由 Play 生成 APK；确认 Play Console 的 16 KB 兼容性预检通过。
- [ ] 如引入新的 native 依赖，重新执行 ELF 与 zipalign 检查。

## 5. Manifest 与安全策略

- [ ] `allowBackup=false`、`fullBackupContent=false`、
      `dataExtractionRules` 排除 cloud-backup 与 device-transfer 全部域。
- [ ] release `networkSecurityConfig` 仅允许系统 CA、禁止 cleartext。
- [ ] debug 仅允许 `localhost` / `127.0.0.1` / `10.0.2.2` 的 cleartext。
- [ ] `usesCleartextTraffic=false`。
- [ ] 仅声明 `INTERNET` 权限；新增权限需在 Data Safety 中复核。
- [ ] `supportsRtl=true`、`enableOnBackInvokedCallback=true`。
- [ ] 图标为 adaptive icon（前景/背景/monochrome），不含 Android 机器人或 Google 品牌。
- [ ] 主题为平台 `Theme.Material`，Light/Night 与 system bar 正确；
      不引入 Material Components 运行时依赖。

## 6. Google Play Console

- [ ] 创建应用，包名与 `applicationId` 一致，默认语言正确。
- [ ] 启用 Play App Signing；上传首个 AAB 后确认证书指纹。
- [ ] 填写 Data Safety：
      - 收集：聊天文本、用户主动提交的工具参数（如未来启用）。
      - 用途：应用功能；是否共享给 LLM 代理/模型提供商。
      - 传输加密：是（HTTPS）。
      - 删除机制：本地清空/卸载；后端保留策略需在隐私政策中说明。
      - 备份：已禁用。
- [ ] 隐私政策 URL 可公开访问，内容覆盖 LLM 代理、日志、数据保留、删除。
- [ ] 内容分级问卷、广告声明（无广告）、目标受众、新闻/健康等敏感类别。
- [ ] 生成式 AI 声明：
      - 说明 AI 生成内容、模型/代理、滥用防护。
      - 应用内举报入口已实现；发布前确认举报可被后端/支持流程实际处理。
- [ ] 应用访问权限说明（如适用）；本应用无登录/账号体系。
- [ ] 商店素材与截图不含真实用户数据、Key、内部 URL。

## 7. 测试轨道与预发布报告

- [ ] 先走 Internal testing（最多 100 人），验证签名、安装、升级。
- [ ] 再走 Closed testing，覆盖 API 26 / 31 / 33 / 35 / 36 设备。
- [ ] 运行 Play Pre-launch report，检查：
      - 崩溃/ANR、启动失败、深色模式、RTL、字体缩放。
      - 无网络/弱网、代理 401/429/5xx、SSE 中断。
      - 工具审批拒绝、进程被杀后的 Room 恢复。
- [ ] 检查 Play Console 的 Android vitals、16 KB 预检、目标 API 警告。
- [ ] 收集测试反馈并修复后再进入生产。

## 8. 分阶段发布（staged rollout）

- [ ] 生产轨道 5% → 观察 24–48h。
- [ ] 无新增崩溃/ANR 后 20% → 50% → 100%。
- [ ] 观察指标：crash-free users、ANR、启动时间、LLM 代理错误率。
- [ ] 触发回滚条件：crash-free 下降 > 1%、启动崩溃、数据损坏、Key 泄漏。
- [ ] 回滚方式：Play Console “Halt rollout”，发布更高 versionCode 的修复版；
      不要尝试上传相同 versionCode。
- [ ] 发布后归档 release notes、mapping、AAB SHA-256、证书指纹、灰度记录。

## 9. 已知缺口（需要外部/后续工作）

- [ ] 包名与品牌名定稿。
- [ ] 真实后端代理地址；release 不再回退 Fake（已实现 Unconfigured 兜底）。
- [ ] AI 举报队列上报后端与审核流程（应用内入口已实现）。
- [ ] 隐私政策、Data Safety 文案、商店素材。
- [x] `keystore.properties` / `*.jks` 已加入 `.gitignore`。
- [ ] 可选：Room 数据库加密、证书 pinning、崩溃日志脱敏 SDK。
