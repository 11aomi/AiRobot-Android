package app.web.drjackycv.domain.chat.entity

/**
 * 主题设置实体类
 *
 * 包含应用主题的设置信息
 */
data class ThemeSetting(
    val dynamicTheme: DynamicTheme = DynamicTheme.OFF,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)