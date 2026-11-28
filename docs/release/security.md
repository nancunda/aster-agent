# Release 安全基线

## 1. release 不包含真实 LLM Key

`app/build.gradle.kts` 的 release build type 固定写入：

```kotlin
LLM_API_KEY = ""
LLM_BASE_URL = <llm.releaseBaseUrl / LLM_RELEASE_BASE_URL / "">
LLM_MODEL = <llm.model>
```

- debug 才从 `local.properties` 读取 `llm.baseUrl` / `llm.apiKey` / `llm.model`。
- release 不读取 `llm.apiKey`，也不读取 `LLM_API_KEY` 环境变量。
- 默认 base URL 为空，release 不会误连任何端点；未配置时 `AgentViewModel` 使用
  `UnconfiguredLlmGateway`。
- v0.1.0 支持用户自带模型（BYOK）：在 Settings → Model service 填写 HTTPS Base URL、
  Model 和 API Key；Key 用 Android Keystore AES/GCM 加密保存在本机，不写入 APK。
- 构建后应确认 release APK/AAB 中不存在 debug key（见第 8 节命令）。

> **发布方式**：公开 GitHub Release 使用 BYOK，不内置任何真实 Key。若后续提供
> 官方后端，仍建议由代理持有厂商 Key，移动端只访问自建 HTTPS 代理。

## 2. 后端代理要求

生产环境不要让移动端直连模型厂商。要求：

- 移动端只访问自建 HTTPS 代理；代理持有厂商 Key，移动端无 Key。
- 代理做身份认证/设备注册、速率限制、配额、滥用检测、请求体大小限制。
- 代理不记录完整 prompt/response 到普通日志；如需留存，明确期限、访问控制、加密。
- 代理设置超时、上游错误归一化；不要回传上游原始错误体中的敏感信息。
- Key 定期轮换；泄露时立即吊销并更新代理。
- 强制 TLS 1.2+；可选证书 pinning（需评估运维成本）。
- 对工具调用参数做服务端校验；工具审批不能替代服务端授权。

## 3. 备份与数据外泄

Manifest 已设置：

```xml
android:allowBackup="false"
android:fullBackupContent="false"
android:dataExtractionRules="@xml/data_extraction_rules"
```

`data_extraction_rules.xml` 对 `cloud-backup` 与 `device-transfer` 排除全部域
（root/file/database/sharedpref/external 及 device_*）。因此：

- Room 对话数据库不进入云备份或换机迁移。
- 卸载/清除数据会删除本地历史；后端是否保留由隐私政策说明。
- 不要为了“方便迁移”重新打开 allowBackup；如有合规需求，使用显式、加密的导出。

## 4. 禁止 cleartext

- release：`android:usesCleartextTraffic="false"` +
  `res/xml/network_security_config.xml` 的 `cleartextTrafficPermitted="false"`。
- debug：通过 manifest placeholder 切换到
  `res/xml/network_security_config_debug.xml`，只对 `localhost`、`127.0.0.1`、
  `10.0.2.2` 放行 cleartext，并信任用户 CA（便于抓包）。
- 该 debug 资源在 release 资源收缩中被移除，不会进入 release APK。
- 验证：

```bash
$ANDROID_HOME/build-tools/36.0.0/aapt2 dump xmltree \
  app/build/outputs/apk/release/app-release-unsigned.apk \
  --file res/<obfuscated>.xml   # 或在合并 manifest 中查看 networkSecurityConfig
```

更简单：检查 `app/build/intermediates/merged_manifests/release/.../AndroidManifest.xml`
中的 `networkSecurityConfig` 与 `usesCleartextTraffic`。

## 5. 日志脱敏

- 当前 telemetry 为 `NoopTelemetry`，不发送分析数据。
- 不要 `Log.d` 输出 Authorization、API Key、完整 prompt、工具参数、Room 内容。
- `OpenAiHttpException` 会携带最多 4 KB 的上游错误体；UI 展示前应评估是否含敏感信息，
  日志中禁止输出完整 body。
- 未来接入崩溃/分析 SDK 时：
  - 关闭自动收集 URL/请求体；
  - 对 prompt、token、文件路径做 redaction；
  - 设置数据保留期限与地域；
  - 在 Data Safety 中如实申报。

## 6. 本地数据与权限

- 仅声明 `INTERNET` 权限（无存储、定位、通讯录、相机等）。
- Room 数据库位于应用沙箱，未加密；依赖 Android 文件级加密与沙箱隔离。
  如需更高保障，评估 SQLCipher/加密字段，并处理密钥托管。
- 不导出 Activity/Service/Receiver；当前只有 launcher Activity。
- 工具调用（`feature:tools`）对破坏性操作要求用户审批；不要绕过审批 UI。
- 未来新增 deep link、FileProvider、WebView 时需单独做安全评审。

## 7. 生成式 AI 合规

Google Play 生成式 AI 政策要求（以最新政策为准）：

- 应用内提供举报/反馈 AI 生成不当内容的入口。
- 对 AI 输出做滥用防护，禁止生成违法/有害内容。
- 在商店 listing、隐私政策中说明 AI 功能、数据流向、模型/代理。
- 如面向儿童，需额外遵守 Families 政策。

当前状态：应用内举报入口已实现（每条 assistant 消息的溢出菜单 → 原因 + 说明），
报告写入本地 `filesDir/ai_content_reports.jsonl`。发布前仍需把该队列上报到开发者
后端/支持流程，并在隐私政策与 Data Safety 中披露。

## 8. 发布前安全检查命令

```bash
# 1) release BuildConfig 不含 Key
grep -R "LLM_API_KEY" app/build/generated/source/buildConfig/release/

# 2) release dex 不含 debug key（示例 key 名）
unzip -p app/build/outputs/apk/release/app-release-unsigned.apk classes.dex \
  | strings | grep -F "debug-local-placeholder" || echo "clean"

# 3) 合并 manifest 策略
grep -E "allowBackup|fullBackupContent|dataExtractionRules|networkSecurityConfig|usesCleartextTraffic" \
  app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml

# 4) 签名（有 keystore 时）
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab

# 5) 依赖与 lint
./gradlew :app:lintRelease
```

## 9. 事件响应

- Key 泄露：立即在代理商吊销、轮换代理 Key；检查代理日志；发布新版本仅当客户端内置了泄露物。
- upload key 泄露：Play Console 申请 upload key reset；监控异常上传。
- 用户数据事件：按隐私政策与当地法律通知；保留证据链。
- 发现恶意 AI 输出：下线相关模型/提示词，更新代理过滤规则，评估是否需要强制升级。
