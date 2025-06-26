package app.web.drjackycv.data.chat.dto.anthropic.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
@SerialName("message_delta")
data class MessageDeltaResponseChunk(

    @SerialName("delta")
    val delta: StopReasonDelta,

    @SerialName("usage")
    val usage: UsageDelta
) : MessageResponseChunk()
