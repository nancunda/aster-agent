# 实机验证记录

- 日期：2026-11-28
- 设备：Xiaomi `M2012K11AC`，Android 13 / API 33
- 连接：`adb devices` 可见，`transport_id` 正常
- 测试方式：instrumentation（MIUI 禁止 `adb shell input` 注入事件）

## 1. 真实 LLM API（宿主机）

Provider：硅基流动 `https://api.siliconflow.cn/v1`  
Model：`XingChenAGI/Xing4.1-Preview`

非流式：

```text
HTTP 200
finish_reason = stop
usage = prompt 9 / completion 335 / total 344
```

流式：

```text
content chunks = 9
[DONE] = true
joined = "Hello! It's great to meet you."
```

说明：该模型会先返回 `delta.reasoning_content`，再返回 `delta.content`。Adapter 只消费 `content`，符合当前 UI 需求。

## 2. 实机 UI + 真实 API + Room

测试：`RealChatInstrumentedTest`（2 个用例）

```text
Starting 2 tests on M2012K11AC - 13
Finished 2 tests on M2012K11AC - 13
BUILD SUCCESSFUL in 38s
```

验证内容：

- 普通多轮：Compose 输入 → 真实 API 流式完成 → Room 有非空 ASSISTANT 消息。
- 工具审批：输入 “What time is it? Use the get_current_time tool.” → 审批卡片 → Approve → 工具执行 → Room 有 TOOL 消息。
- 无 `ERROR` 横幅。
- UI 亮色/暗色均已在设备截屏检查：空状态、Header、suggestion chips、输入栏、主题切换正常。

安全：测试使用本地 `local.properties` 的 Key；Key 未提交。该测试默认跳过，必须显式传：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest `
  "-Pandroid.testInstrumentationRunnerArguments.class=com.example.agent.app.RealChatInstrumentedTest" `
  "-Pandroid.testInstrumentationRunnerArguments.realLlm=true"
```

## 3. Room instrumentation

```text
Starting 5 tests on M2012K11AC - 13
Finished 5 tests on M2012K11AC - 13
BUILD SUCCESSFUL in 23s
```

覆盖：append/load 顺序、空会话、多 conversation 隔离等。

## 4. 已知限制

- MIUI 的 `adb shell input` 被 `INJECT_EVENTS` 权限拦截；实机自动化必须用 instrumentation/Compose Test。
- Debug APK 含 BuildConfig Key，不能分发。
- 真实 API 测试默认跳过，避免 CI 依赖外部网络与密钥。
- 当前只验证单轮消息；多轮历史/工具调用/审批未实现。
