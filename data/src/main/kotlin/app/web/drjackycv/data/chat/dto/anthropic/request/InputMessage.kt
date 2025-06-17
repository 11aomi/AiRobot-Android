package app.web.drjackycv.data.chat.dto.anthropic.request

import android.annotation.SuppressLint
import app.web.drjackycv.data.chat.dto.anthropic.common.MessageContent
import app.web.drjackycv.data.chat.dto.anthropic.common.MessageRole
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
data class InputMessage(
    @SerialName("role")
    val role: MessageRole,

    @SerialName("content")
    val content: List<MessageContent>
)