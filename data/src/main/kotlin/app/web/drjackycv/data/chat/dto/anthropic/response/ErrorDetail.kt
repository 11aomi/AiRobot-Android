package app.web.drjackycv.data.chat.dto.anthropic.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
data class ErrorDetail(

    @SerialName("type")
    val type: String,

    @SerialName("message")
    val message: String
) 