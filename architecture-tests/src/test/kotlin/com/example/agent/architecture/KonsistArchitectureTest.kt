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
            val chatImpl = Layer("ChatImpl", "com.example.agent.feature.chat.impl..")
            val toolsApi = Layer("ToolsApi", "com.example.agent.feature.tools.api..")
            val toolsImpl = Layer("ToolsImpl", "com.example.agent.feature.tools.impl..")
            val llm = Layer("LlmAdapter", "com.example.agent.adapter.llm..")
            val storage = Layer("StorageAdapter", "com.example.agent.adapter.storage..")
            val app = Layer("App", "com.example.agent.app..")

            domain.doesNotDependOn(
                contract,
                application,
                observability,
                chatApi,
                chatImpl,
                toolsApi,
                toolsImpl,
                llm,
                storage,
                app,
            )
            contract.doesNotDependOn(
                domain,
                application,
                observability,
                chatApi,
                chatImpl,
                toolsApi,
                toolsImpl,
                llm,
                storage,
                app,
            )

            application.dependsOn(domain, contract, observability)
            application.doesNotDependOn(chatApi, chatImpl, toolsApi, toolsImpl, llm, storage, app)

            chatApi.dependsOn(domain)
            chatApi.doesNotDependOn(
                contract,
                application,
                observability,
                chatImpl,
                toolsApi,
                toolsImpl,
                llm,
                storage,
                app,
            )

            chatImpl.dependsOn(chatApi, application, domain, contract, observability)
            chatImpl.doesNotDependOn(toolsApi, toolsImpl, llm, storage, app)

            toolsApi.doesNotDependOn(
                domain,
                contract,
                application,
                observability,
                chatApi,
                chatImpl,
                toolsImpl,
                llm,
                storage,
                app,
            )

            toolsImpl.dependsOn(toolsApi)
            toolsImpl.doesNotDependOn(
                domain,
                contract,
                application,
                observability,
                chatApi,
                chatImpl,
                llm,
                storage,
                app,
            )

            llm.dependsOn(application)
            llm.doesNotDependOn(
                domain,
                contract,
                observability,
                chatApi,
                chatImpl,
                toolsApi,
                toolsImpl,
                storage,
                app,
            )

            storage.dependsOn(application, domain)
            storage.doesNotDependOn(
                contract,
                observability,
                chatApi,
                chatImpl,
                toolsApi,
                toolsImpl,
                llm,
                app,
            )

            app.dependsOn(chatImpl, toolsImpl, llm, storage, observability, application, domain, contract)
        }
    }
}
