package app.web.drjackycv.data.chat.dto

import app.web.drjackycv.data.chat.constants.ModelConstants.getDefaultAPIUrl
import app.web.drjackycv.domain.chat.entity.ApiType

data class Platform(
    val name: ApiType,
    val selected: Boolean = false,
    val enabled: Boolean = false,
    val apiUrl: String = getDefaultAPIUrl(name),
    val token: String? = null,
    val model: String? = null,
    val temperature: Float? = null,
    val topP: Float? = null,
    val systemPrompt: String? = null
)