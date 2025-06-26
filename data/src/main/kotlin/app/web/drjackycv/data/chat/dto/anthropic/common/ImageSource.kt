package app.web.drjackycv.data.chat.dto.anthropic.common

import android.annotation.SuppressLint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
data class ImageSource(
    @SerialName("type")
    val type: ImageSourceType,

    @SerialName("media_type")
    val mediaType: MediaType,

    @SerialName("data")
    val data: String
)
