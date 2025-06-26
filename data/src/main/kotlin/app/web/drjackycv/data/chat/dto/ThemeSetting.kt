package app.web.drjackycv.data.chat.dto

import app.web.drjackycv.data.chat.model.DynamicTheme
import app.web.drjackycv.data.chat.model.ThemeMode

data class ThemeSetting(
    val dynamicTheme: DynamicTheme = DynamicTheme.OFF,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)