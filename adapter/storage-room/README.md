# :adapter:storage-room

Room/SQLite 实现的 `ConversationRepository`，把 `Conversation` / `Message` 持久化到本地数据库。

- 数据库版本：**1**
- 数据库文件名：`agent.db`（由 `AgentDatabase.create(context)` 创建）
- Schema 导出：开启（`exportSchema = true`），JSON 已提交到本模块 `schemas/`

## 模块结构

| 文件 | 说明 |
| --- | --- |
| `AgentDatabase.kt` | `@Database(version = 1, exportSchema = true)`，暴露 `conversationDao()` |
| `ConversationEntity.kt` | 表 `conversations`，`id` 为主键 |
| `MessageEntity.kt` | 表 `messages`，`id` 为主键；`conversationId` 外键（`ON DELETE CASCADE`）；`role` 以 `MessageRole.name` 字符串存储；`sequence` 为 `Long` |
| `ConversationWithMessages.kt` | `@Embedded` + `@Relation` 的会话聚合查询结果 |
| `ConversationDao.kt` | 会话读取（suspend / `Flow`）、事务追加、删除/清空与测试计数 |
| `RoomConversationRepository.kt` | 实现 `com.example.agent.application.ConversationRepository`，Entity ↔ Domain 映射 |

## 行为约定

- `load(id)`：会话不存在时返回 `Conversation(id, emptyList())`，不会隐式插入行。
- `append(id, message)`：
  - 在同一事务中先 `INSERT OR IGNORE` 会话行，再插入消息，因此不会重复插入 conversation；
  - `sequence = 当前 conversation 的 MAX(sequence) + 1`（从 `0` 开始），并发调用由 Room 事务串行化；
  - 调用方传入的 `MessageEntity.sequence` 会被覆盖。
- 读取时按 `sequence` 升序排序后再映射为领域 `Message`（`@Relation` 本身不保证顺序）。
- `role` 严格用 `MessageRole.valueOf(role)` 还原；库中只应存在四个枚举名。
- `MessageEntity.id` 是全局主键。重复追加相同 `MessageId` 会触发约束异常；`MessageId` 应由上层保证唯一。

### 表结构（v1）

```text
conversations(id TEXT PRIMARY KEY)

messages(
  id TEXT PRIMARY KEY,
  conversationId TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
  role TEXT NOT NULL,
  content TEXT NOT NULL,
  sequence INTEGER NOT NULL
)
INDEX index_messages_conversationId_sequence ON messages(conversationId, sequence)
```

`sequence` 只用于持久化排序，不是领域模型的一部分。

## Schema 与迁移

Schema 路径：

```text
adapter/storage-room/schemas/com.example.agent.adapter.storage.room.AgentDatabase/1.json
```

由模块 `build.gradle.kts` 中的 KSP 参数生成：

```kotlin
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
```

**schema JSON 必须提交**，用于 review 表结构变化、生成迁移测试和定位 identity hash。修改实体后：

1. 提升 `AgentDatabase` 的 `version`；
2. 新增 `Migration(oldVersion, newVersion)` 并注册到 `Room.databaseBuilder(...).addMigrations(...)`；
3. 重新构建，提交新版本 schema JSON（保留旧版本 JSON，不要删除）；
4. 用 `androidx.room:room-testing` 的 `MigrationTestHelper` 增加迁移测试。`androidTest` 的 assets 已指向 `schemas/` 目录；
5. 生产代码不要使用 `fallbackToDestructiveMigration()`。

当前只有 version 1，没有迁移。

## 测试

`src/androidTest` 中的 `RoomConversationRepositoryTest` 使用 `Room.inMemoryDatabaseBuilder`，覆盖：

- 不存在的会话 `load` 返回空会话且不创建行；
- 连续 `append` 后读取顺序正确、`sequence` 为 0..n-1、conversation 行不重复；
- 多个 conversation 数据互相隔离；
- `clearAll()` 清空会话与消息。

本机验证命令：

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME='D:\Android\Sdk'

.\gradlew.bat :adapter:storage-room:assembleDebug --console=plain
.\gradlew.bat :adapter:storage-room:compileDebugAndroidTestKotlin --console=plain
# 有设备/模拟器时：
.\gradlew.bat :adapter:storage-room:connectedDebugAndroidTest --console=plain
```

本次环境 `adb devices` 无已连接设备，因此 instrumentation 测试只做了编译验证，未实际运行；也未启动模拟器。

## 构建兼容性

- Room `2.8.5` + KSP `2.3.14` + Kotlin `2.3.21` + AGP `8.13.2`：已验证 `kspDebugKotlin` 与 `compileDebugAndroidTestKotlin` 通过，不需要 KAPT 回退。
- KSP 生成 Room 实现与 schema；不需要额外 `androidx.room` Gradle 插件。
