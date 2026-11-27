# App 集成计划（三个并行模块完成后）

- 前置：`feat/llm-http`、`feat/storage-room`、`feat/chat-ui` 三个分支完成并合并。
- 目标：`:app` 从 fake/in-memory/Activity 切换到真实 adapter + Compose UI，同时保持门禁绿。

## 1. 合并顺序

1. `feat/llm-http`（独立 JVM 模块）
2. `feat/storage-room`（独立 Android library）
3. `feat/chat-ui`（独立 Android library）
4. 主线程 `feat/app-integration`

每个分支合并前 rebase `master`，并检查 `git diff --stat master...<branch>` 只包含自己的模块。

## 2. app 依赖

```kotlin
implementation(project(":adapter:llm-http"))
implementation(project(":adapter:storage-room"))
implementation(project(":feature:chat:ui"))

implementation(platform(libs.androidx.compose.bom))
implementation(libs.androidx.compose.ui)
implementation(libs.androidx.compose.material3)
implementation(libs.androidx.activity.compose)
implementation(libs.androidx.lifecycle.runtime.compose)
```

## 3. 组合根

```kotlin
val llm = if (BuildConfig.LLM_BASE_URL.isNotBlank()) {
    OpenAiCompatibleLlmGateway(
        baseUrl = BuildConfig.LLM_BASE_URL,
        apiKey = BuildConfig.LLM_API_KEY,
        model = BuildConfig.LLM_MODEL,
    )
} else {
    FakeLlmGateway()
}

val database = AgentDatabase.create(applicationContext)
val conversations = RoomConversationRepository(database)

val useCase = SendMessageUseCase(llm, conversations, telemetry, ids, time)
val chat = ChatController(useCase, lifecycleScope, telemetry, time)
```

密钥只从本地 `local.properties`/环境注入，不提交。

## 4. UI

```kotlin
setContent {
    MaterialTheme {
        val state by chat.state.collectAsStateWithLifecycle()
        ChatScreen(
            state = state,
            onSend = chat::send,
            onCancel = chat::cancel,
        )
    }
}
```

- `MainActivity` 改为 `ComponentActivity`。
- 保留 instrumentation smoke test。
- 如果 Compose 集成失败，保留 Activity fallback，但不要删除新模块。

## 5. 门禁更新

- `:app:assertModuleGraph` 增加：
  - `:app -> :feature:.*:ui`
  - `:feature:.*:ui -> :feature:.*:api`
- `architecture-tests` 增加层：
  - `LlmHttp` `com.example.agent.adapter.llm.http..`
  - `StorageRoom` `com.example.agent.adapter.storage.room..`
  - `ChatUi` `com.example.agent.feature.chat.ui..`
- 规则：UI 不依赖 adapter/impl；adapter 不依赖 feature/app；storage-room 不依赖 UI。
- 如 `buildHealth` 报告 unused/transitive，按建议修正，不关闭规则。

## 6. 验证

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat check
.\gradlew.bat buildHealth
.\gradlew.bat :app:connectedDebugAndroidTest
.\tools\dev\ci-check.ps1
```

## 7. 回滚

- 若真实 LLM 配置缺失：回退 `FakeLlmGateway`。
- 若 Room/KSP 阻塞：回退 `InMemoryConversationRepository`，保留 `adapter:storage-room` 分支。
- 若 Compose 阻塞：回退 Activity UI，保留 `feature:chat:ui` 分支。
