package com.example.agent.contract

public data class SendMessageRequest(
    val conversationId: String,
    val message: String,
)

public data class SendMessageResponse(
    val conversationId: String,
    val message: String,
)

public sealed interface ChatError {
    public data class InvalidMessage(
        val reason: String,
    ) : ChatError

    public data class GatewayUnavailable(
        val reason: String,
    ) : ChatError

    public data class Cancelled(
        val reason: String,
    ) : ChatError
}
