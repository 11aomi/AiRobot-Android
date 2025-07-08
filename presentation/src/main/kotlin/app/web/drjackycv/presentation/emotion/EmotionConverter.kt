package app.web.drjackycv.presentation.emotion

import app.web.drjackycv.domain.emotion.EmotionType
import com.devbrackets.rive.components.ExampleAnimationType

/**
 * 表情转换器
 * 
 * 负责将domain层的EmotionType转换为rivekit的ExampleAnimationType
 */
object EmotionConverter {
    
    /**
     * 将domain层的EmotionType转换为rivekit的ExampleAnimationType
     * 
     * @param emotionType domain层的表情类型
     * @return rivekit的表情动画类型
     */
    fun toRiveAnimationType(emotionType: EmotionType): ExampleAnimationType {
        return when (emotionType) {
            EmotionType.BLINK -> ExampleAnimationType.Blink
            EmotionType.LOOK_LEFT -> ExampleAnimationType.LookLeft
            EmotionType.LOOK_RIGHT -> ExampleAnimationType.LookRight
            EmotionType.SATISFIED -> ExampleAnimationType.Satisfied
            EmotionType.PANIC -> ExampleAnimationType.Panic
            EmotionType.SAD -> ExampleAnimationType.Sad
            EmotionType.REPAIR -> ExampleAnimationType.Repair
        }
    }
    
    /**
     * 从rivekit的ExampleAnimationType转换为domain层的EmotionType
     * 
     * @param riveAnimationType rivekit的表情动画类型
     * @return domain层的表情类型
     */
    fun fromRiveAnimationType(riveAnimationType: ExampleAnimationType): EmotionType {
        return when (riveAnimationType) {
            ExampleAnimationType.Blink -> EmotionType.BLINK
            ExampleAnimationType.LookLeft -> EmotionType.LOOK_LEFT
            ExampleAnimationType.LookRight -> EmotionType.LOOK_RIGHT
            ExampleAnimationType.Satisfied -> EmotionType.SATISFIED
            ExampleAnimationType.Panic -> EmotionType.PANIC
            ExampleAnimationType.Sad -> EmotionType.SAD
            ExampleAnimationType.Repair -> EmotionType.REPAIR
        }
    }
} 