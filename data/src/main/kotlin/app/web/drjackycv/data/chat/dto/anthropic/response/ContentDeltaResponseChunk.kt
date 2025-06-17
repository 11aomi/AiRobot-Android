package app.web.drjackycv.data.chat.dto.anthropic.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
@SerialName("content_block_delta")
data class ContentDeltaResponseChunk(

    @SerialName("index")
    val index: Int,

    @SerialName("delta")
    val delta: ContentBlock
) : MessageResponseChunk() 