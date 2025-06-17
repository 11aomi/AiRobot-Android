package app.web.drjackycv.data.chat.dto.anthropic.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
@SerialName("content_block_stop")
data class ContentStopResponseChunk(

    @SerialName("index")
    val index: Int
) : MessageResponseChunk() 