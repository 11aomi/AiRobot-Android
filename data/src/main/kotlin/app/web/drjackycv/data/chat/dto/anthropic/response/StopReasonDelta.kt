package app.web.drjackycv.data.chat.dto.anthropic.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
data class StopReasonDelta(

    @SerialName("stop_reason")
    val stopReason: StopReason,

    @SerialName("stop_sequence")
    val stopSequence: String? = null
) 