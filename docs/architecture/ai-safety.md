# AI 安全与隐私交互

- 日期：2026-11-28
- 状态：应用内入口已实现；后端上报与正式政策文本仍需外部材料

## 1. 首次启动披露

- `MainActivity` 读取 `agent_preferences.privacy_consent_v1`。
- 未同意时 `AgentApp` 在根层显示不可取消的 `PrivacyConsentDialog`，说明消息与最近历史会发送给第三方模型服务商。
- 用户必须点击 “Agree and continue” 才能使用；同意状态持久化在 SharedPreferences。
- 对话框内提供隐私政策链接；URL 目前是占位符 `res/values/strings.xml` 的 `chat_ui_privacy_policy_url`，上线前必须替换为托管 HTTPS 地址。

## 2. AI 回复举报

- 每条 assistant 消息的溢出菜单提供 “Report response”。
- 举报对话框包含原因（有害、色情、仇恨/骚扰、暴力、其他）与可选说明。
- 提交后写入 `filesDir/ai_content_reports.jsonl`，字段：时间、message id、原因、说明、最多 2000 字符的消息摘录。
- UI 立即显示确认；不上传网络，不阻塞用户。

**发布前必须完成**：把本地队列上报到开发者后端或支持渠道，并在隐私政策/Data Safety 中披露举报数据。当前本地队列只是可用的应用内入口，不能单独满足长期审核运营。

## 3. 数据删除

- Chat header 菜单 → “Clear conversation” → 二次确认。
- `ChatController.clearConversation()` 取消进行中的任务、清空 UI，并调用 `ConversationRepository.clear()` 删除 Room 中当前会话的全部消息。
- 会话列表支持逐个删除；Settings → “Clear all conversations” 删除全部会话并 `chatFeatures.clear()`。
- 删除会话时 `ChatFeatureProvider.release(id)` 只移除缓存，不取消正在运行的流式协程；该边界见 `docs/architecture/navigation.md`。

## 4. 网络与日志

- release 构建不注入 API key；`BuildConfig.LLM_API_KEY` 为空。
- `OpenAiHttpException` 保留最多 4 KiB body 供诊断，但 UI 只展示映射后的安全文案（401/403、429、5xx、网络错误）。
- 遥测只记录事件名、长度、工具名、错误类型/状态码，不记录消息正文、Authorization 或 error body。
- 备份与 data extraction 已通过 Manifest 规则排除。

## 5. 商店合规清单（代码之外）

- 托管隐私政策与 ToS，替换占位 URL。
- 完成 Data Safety 表单（消息、举报、崩溃日志若启用）。
- 完成 AI 生成内容政策申报与举报流程说明。
- 决定是否接入 Crashlytics/Sentry；接入后同步更新隐私政策与 Data Safety。
- 为举报队列准备后端接收、保留期和删除流程。
