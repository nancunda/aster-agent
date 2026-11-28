# 签名与 Play App Signing

## 1. 密钥模型

Google Play 推荐使用两层密钥：

1. **Upload key（上传密钥）**：本地/CI 用来给 AAB 签名。丢失可向 Google 申请重置。
2. **App Signing key（应用签名密钥）**：由 Google Play 保管，用于给最终 APK 签名。
   启用 Play App Signing 后，上传的 AAB 只需要 upload key 签名。

仓库中的 release 构建只配置 upload key。不要把 App Signing key 放进仓库或 CI。

## 2. 生成 upload keystore

在仓库外的安全目录执行（示例参数可按组织规范调整）：

```bash
keytool -genkeypair -v \
  -keystore ../keys/aster-upload.jks \
  -alias aster-upload \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -storetype PKCS12
```

要求：

- RSA 4096，有效期至少 25 年（Play 对密钥寿命有要求）。
- 使用组织密码库生成并保存强密码；至少两人/双份离线备份。
- 不要用 debug keystore、不要把 `.jks` 提交到 git、不要放进构建缓存。
- 记录证书 SHA-256 指纹，便于核对上传包。

## 3. `keystore.properties`

路径：仓库根目录 `keystore.properties`（不要提交）。模板见
`app/keystore.properties.example`。

```properties
storeFile=../keys/aster-upload.jks
storePassword=...
keyAlias=aster-upload
keyPassword=...
```

- `storeFile` 相对仓库根目录解析；也支持绝对路径。
- 四个字段必须齐全。文件存在但字段缺失、或 keystore 不存在时，Gradle 配置阶段会
  直接失败，避免“以为签名了其实没签”。
- 文件不存在且没有 `AGENT_KEYSTORE_*` 环境变量时，release 构建跳过签名，
  产出 `app-release-unsigned.apk` / `app-release.aab`，仅供本地验证，禁止上传商店。

> 当前仓库根 `.gitignore` 只忽略 `local.properties`，尚未忽略
> `keystore.properties` 和 `*.jks`。创建真实文件前先补上忽略规则，或把
> `keystore.properties` 放在仓库外并通过 CI secret 注入。

## 4. CI 注入

优先级：环境变量 > `keystore.properties`。

```text
AGENT_KEYSTORE_STORE_FILE=/secure/keys/aster-upload.jks
AGENT_KEYSTORE_STORE_PASSWORD=...
AGENT_KEYSTORE_KEY_ALIAS=aster-upload
AGENT_KEYSTORE_KEY_PASSWORD=...
```

CI 建议：

```bash
# 伪代码：secret 写入临时文件，构建后立即删除
install -m 600 /dev/stdin "$RUNNER_TEMP/aster-upload.jks" <<< "$KEYSTORE_BASE64"
export AGENT_KEYSTORE_STORE_FILE="$RUNNER_TEMP/aster-upload.jks"
export AGENT_KEYSTORE_STORE_PASSWORD="$KEYSTORE_PASSWORD"
export AGENT_KEYSTORE_KEY_ALIAS="$KEYSTORE_ALIAS"
export AGENT_KEYSTORE_KEY_PASSWORD="$KEY_PASSWORD"

./gradlew :app:bundleRelease -PversionCode="$VERSION_CODE" -PversionName="$VERSION_NAME"
```

- 使用 CI 的 masked/protected secret；不要 `echo` 密码或 keystore 内容。
- 构建日志中不要打印 `keystore.properties`。
- 上传前校验签名，失败则终止流水线：

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```

- 产物与 mapping 一起归档；AAB、mapping 的 SHA-256 写入发布记录。

## 5. Play App Signing

首次上传时在 Play Console 选择：

- **Let Google generate the app signing key**（推荐新应用）；或
- **Use the same key as the app signing key**（迁移已有应用时）。

上传密钥与 App Signing key 分离后：

- Play Console → Setup → App signing 可查看 App Signing 证书指纹。
- 本地 `apksigner verify --print-certs` 看到的是 upload key 指纹，不是最终安装包指纹；
  以 Play Console 的 App Signing 证书为准。
- 如果 upload key 丢失或泄露：Play Console → App signing → Request upload key reset。
  按 Google 流程生成新 upload key 并上传证书；不要创建新应用。
- App Signing key 由 Google 保管；如选择自管，必须离线备份并认识到丢失后无法更新应用。

## 6. 本地签名校验

```bash
# AAB（upload key）
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab

# APK（内测 sideload）
apksigner verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk

# 证书指纹
keytool -list -v -keystore ../keys/aster-upload.jks -alias aster-upload
```

当前构建使用 v2 + v3 APK 签名（`enableV1Signing=false`，minSdk 26 足够）。
Play 上传使用 AAB；v1 签名不再需要。

## 7. 失败排查

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 配置阶段提示 signing incomplete | 四字段缺失 | 补齐或移除 `keystore.properties` |
| 提示 keystore not found | `storeFile` 路径错误 | 改为相对仓库根或绝对路径 |
| `jarsigner` 报 unsigned | 未配置签名 | 配置 upload key；unsigned 包禁止上传 |
| Play 拒绝证书 | upload key 不匹配 | 使用已注册 upload key，或申请 reset |
| `apksigner` 报 v1 缺失 | 正常（target ≥ 24） | 不需要开启 v1 |
