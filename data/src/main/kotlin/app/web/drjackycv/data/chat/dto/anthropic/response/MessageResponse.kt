package app.web.drjackycv.data.chat.dto.anthropic.response

import app.web.drjackycv.data.chat.dto.anthropic.common.MessageRole
import app.web.drjackycv.data.chat.dto.anthropic.common.TextContent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MessageResponse(
    @SerialName("id")
    val id: String,

    @SerialName("type")
    val type: String = "message",

    @SerialName("role")
    val role: MessageRole = MessageRole.ASSISTANT,

    @SerialName("content")
    val content: List<TextContent>,

    @SerialName("model")
    val model: String,

    @SerialName("stop_reason")
    val stopReason: StopReason? = null,

    @SerialName("stop_sequence")
    val stopSequence: String? = null,

    @SerialName("usage")
    val usage: Usage
)
