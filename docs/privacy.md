# Aster Agent Privacy Policy

Effective date: 2026-11-28

Aster Agent is an open-source Android AI client. This policy explains what the app
does with your data in version 0.1.0.

## 1. Who operates the app

Aster Agent is distributed as source code and release builds by the
`nancunda/aster-agent` project. Version 0.1.0 has no developer-operated backend:
you choose and configure the model endpoint the app talks to.

## 2. Data sent to your model provider

When you send a message, the app sends the following over HTTPS to the
OpenAI-compatible endpoint you configure:

- your message;
- the recent conversation history needed to answer it;
- tool results needed to complete the request (for example a web page you asked
  the agent to fetch).

The endpoint receives your API key in the HTTP `Authorization` header. Your API
key is stored encrypted on this device using the Android Keystore and is not
included in the APK or sent anywhere except that endpoint. You are responsible
for the provider's terms, retention, and data-processing practices.

## 3. Web tools and third parties

If you approve a web tool, the app connects directly to the relevant third-party
site:

- `search_web` queries Bing's public search page;
- `fetch_url` requests the HTTPS URL shown in the approval card.

Those sites receive the request (including your IP address) under their own
privacy policies. Tool calls require explicit approval in the app.

## 4. Data stored on this device

- Conversations, messages, titles, and tool results are stored in a local Room
  database.
- Files created or edited by file tools are stored in the app's private
  `agent-workspace` directory.
- AI response reports (reason, note, short excerpt) are stored locally.
- Android cloud backup and device-to-device transfer are disabled for the app.

Clearing a conversation or all conversations deletes the corresponding local
rows. Uninstalling the app deletes its private data, subject to Android platform
behavior.

## 5. Analytics, ads, and tracking

Version 0.1.0 contains no advertising, analytics, crash-reporting SDK, or
developer-operated telemetry. Network requests are limited to the model endpoint
you configure, approved web tools, and links you open.

## 6. Children

Aster Agent is not directed to children. Do not use it to process children's
personal data.

## 7. Security

- Release builds do not contain a developer API key.
- API keys are encrypted with an Android Keystore key.
- Cleartext HTTP is disabled in release builds.
- File tools are restricted to the app workspace; command execution is limited
  to an allow-list and requires approval.

No method of transmission or storage is completely secure. Use a provider and
device you trust, and do not send sensitive personal data to a model.

## 8. Changes and contact

Material changes will be published in this repository with a new effective
date. For privacy questions or reports, open an issue at
<https://github.com/nancunda/aster-agent/issues> or use the repository's private
vulnerability reporting for security matters.

---

## 中文摘要

Aster Agent v0.1.0 没有开发者运营的后端。你在设置中配置 OpenAI 兼容的模型端点；
消息、所需历史和工具结果会通过 HTTPS 发送到该端点。API Key 使用 Android
Keystore 加密保存在本机，不包含在 APK 中。联网搜索/网页抓取需要你逐次批准，
第三方站点会按其隐私政策处理请求。对话、工作区文件和举报记录保存在本机；
云备份和换机迁移已关闭。清除会话/全部数据或卸载应用会删除本地数据。当前版本
不包含广告、分析或崩溃上报 SDK。
