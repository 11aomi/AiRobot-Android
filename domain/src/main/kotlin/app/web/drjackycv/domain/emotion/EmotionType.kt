package app.web.drjackycv.domain.emotion

/**
 * 机器人表情类型枚举
 * 与rivekit模块的ExampleAnimationType保持一致
 */
enum class EmotionType(
    val displayName: String,
    val description: String,
    val triggers: List<String> // 触发关键词
) {
    /**
     * 循环眨眼 - 默认状态
     */
    BLINK(
        displayName = "眨眼",
        description = "正常的循环眨眼状态，默认表情",
        triggers = listOf("待机", "正常", "默认", "眨眼")
    ),

    /**
     * 向左看 - 思考或查找状态
     */
    LOOK_LEFT(
        displayName = "向左看",
        description = "思考或查找状态，表示正在处理信息",
        triggers = listOf("思考", "查找", "搜索", "处理中", "分析")
    ),

    /**
     * 向右看 - 思考或查找状态
     */
    LOOK_RIGHT(
        displayName = "向右看",
        description = "思考或查找状态，表示正在处理信息",
        triggers = listOf("思考", "查找", "搜索", "处理中", "分析")
    ),

    /**
     * 满意 - 成功或愉快状态
     */
    SATISFIED(
        displayName = "满意",
        description = "成功或愉快状态，表示任务完成或感到满意",
        triggers = listOf("好的", "成功", "完成", "满意", "很好", "不错", "棒", "优秀", "正确", "对的")
    ),

    /**
     * 恐慌 - 错误或紧急状态
     */
    PANIC(
        displayName = "恐慌",
        description = "错误或紧急状态，表示出现问题或需要注意",
        triggers = listOf("错误", "失败", "危险", "紧急", "问题", "故障", "异常", "警告", "不行", "坏了")
    ),

    /**
     * 悲伤 - 遗憾或道歉状态
     */
    SAD(
        displayName = "悲伤",
        description = "遗憾或道歉状态，表示感到抱歉或失望",
        triggers = listOf("抱歉", "遗憾", "失望", "难过", "可惜", "不好意思", "对不起", "很遗憾")
    ),

    /**
     * 修复 - 维护或检查状态
     */
    REPAIR(
        displayName = "修复",
        description = "维护或检查状态，表示正在进行系统维护",
        triggers = listOf("维修", "修理", "检查", "故障", "维护", "升级", "更新", "修复")
    );

    /**
     * 检查文本是否包含该表情的触发关键词
     */
    fun matchesText(text: String): Boolean {
        val lowerText = text.lowercase()
        return triggers.any { trigger -> lowerText.contains(trigger.lowercase()) }
    }

    companion object {
        /**
         * 根据文本内容分析最合适的表情
         */
        fun analyzeEmotion(text: String): EmotionType {
            // 按优先级检查（错误和警告优先级最高）
            val priorities = listOf(PANIC, SAD, REPAIR, SATISFIED, LOOK_LEFT, LOOK_RIGHT)
            
            for (emotion in priorities) {
                if (emotion.matchesText(text)) {
                    return emotion
                }
            }
            
            // 默认返回眨眼表情
            return BLINK
        }

        /**
         * 获取问候时的表情
         */
        fun getGreetingEmotion(): EmotionType = SATISFIED

        /**
         * 获取思考时的表情
         */
        fun getThinkingEmotion(): EmotionType = if ((0..1).random() == 0) LOOK_LEFT else LOOK_RIGHT

        /**
         * 获取系统错误时的表情
         */
        fun getErrorEmotion(): EmotionType = PANIC
    }
} 