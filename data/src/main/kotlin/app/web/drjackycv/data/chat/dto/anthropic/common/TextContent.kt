package app.web.drjackycv.data.chat.dto.anthropic.common

import android.annotation.SuppressLint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
@SerialName("text")
data class TextContent(

    @SerialName("text")
    val text: String
) : MessageContent()