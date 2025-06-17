package app.web.drjackycv.domain.chat.entity

/**
 * 主题模式枚举
 *
 * 控制应用的明暗主题模式
 */
enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT;

    companion object {
        fun getByValue(value: Int) = entries.firstOrNull { it.ordinal == value }
    }
}