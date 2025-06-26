package app.web.drjackycv.data.chat.dto.anthropic.request

import android.annotation.SuppressLint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
@Serializable
data class RequestMetadata(
    @SerialName("user_id")
    val userId: String? = null
)