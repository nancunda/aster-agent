package com.example.agent.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.architecture.KoArchitectureCreator.assertArchitecture
import com.lemonappdev.konsist.api.architecture.Layer
import org.junit.Test

class KonsistArchitectureTest {
    @Test
    fun `project layers have the expected dependency direction`() {
        Konsist.scopeFromProduction().assertArchitecture {
            val domain = Layer("Domain", "com.example.agent.domain..")
            val contract = Layer("Contract", "com.example.agent.contract..")
            val application = Layer("Application", "com.example.agent.application..")
            val observability = Layer("Observability", "com.example.agent.observability..")
            val chatApi = Layer("ChatApi", "com.example.agent.feature.chat.api..")
            val chatFake = Layer("ChatFake", "com.example.agent.feature.chat.fake..")
            val chatImpl = Layer("ChatImpl", "com.example.agent.feature.chat.impl..")
            val chatUi = Layer("ChatUi", "com.example.agent.feature.chat.ui..")
            val toolsApi = Layer("ToolsApi", "com.example.agent.feature.tools.api..")
            val toolsImpl = Layer("ToolsImpl", "com.example.agent.feature.tools.impl..")
            val llmFake = Layer("LlmFake", "com.example.agent.adapter.llm.fake..")
            val llmHttp = Layer("LlmHttp", "com.example.agent.adapter.llm.http..")
            val storageMemory = Layer("StorageMemory", "com.example.agent.adapter.storage.memory..")
            val storageRoom = Layer("StorageRoom", "com.example.agent.adapter.storage.room..")
            val app = Layer("App", "com.example.agent.app..")

            domain.doesNotDependOn(
                contract,
                application,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )
            contract.doesNotDependOn(
                domain,
                application,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            application.dependsOn(domain, contract, observability)
            application.doesNotDependOn(
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            chatApi.dependsOn(domain)
            chatApi.doesNotDependOn(
                contract,
                application,
                observability,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            chatFake.dependsOn(chatApi, domain)
            chatFake.doesNotDependOn(
                contract,
                application,
                observability,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            chatImpl.dependsOn(chatApi, application, domain, contract, observability)
            chatImpl.doesNotDependOn(
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            chatUi.dependsOn(chatApi, domain)
            chatUi.doesNotDependOn(
                contract,
                application,
                observability,
                chatImpl,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            toolsApi.doesNotDependOn(
                domain,
                contract,
                application,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            toolsImpl.dependsOn(toolsApi, application, domain)
            toolsImpl.doesNotDependOn(
                contract,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                llmFake,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            llmFake.dependsOn(application)
            llmFake.doesNotDependOn(
                domain,
                contract,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmHttp,
                storageMemory,
                storageRoom,
                app,
            )

            llmHttp.dependsOn(application)
            llmHttp.doesNotDependOn(
                domain,
                contract,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                storageMemory,
                storageRoom,
                app,
            )

            storageMemory.dependsOn(application, domain)
            storageMemory.doesNotDependOn(
                contract,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageRoom,
                app,
            )

            storageRoom.dependsOn(application, domain)
            storageRoom.doesNotDependOn(
                contract,
                observability,
                chatApi,
                chatImpl,
                chatUi,
                toolsApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageMemory,
                app,
            )

            app.dependsOn(
                chatImpl,
                chatUi,
                chatApi,
                toolsImpl,
                llmFake,
                llmHttp,
                storageRoom,
                observability,
                application,
                domain,
                contract,
            )
            // Fakes are an upper, test-only layer: production app code must not depend on them.
            app.doesNotDependOn(chatFake)
        }
    }
}
