package app.web.drjackycv.domain.chat.entity

/**
 * 动态主题枚举
 *
 * 控制是否启用动态颜色功能
 */
enum class DynamicTheme {
    ON,
    OFF;

    companion object {
        fun getByValue(value: Int) = entries.firstOrNull { it.ordinal == value }
    }
}