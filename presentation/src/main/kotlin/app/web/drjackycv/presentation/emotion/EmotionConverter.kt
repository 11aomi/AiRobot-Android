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
            EmotionType.SCARED -> ExampleAnimationType.Scared
            EmotionType.SLEEPY -> ExampleAnimationType.Sleepy
            EmotionType.SHY -> ExampleAnimationType.Shy
            EmotionType.SAD_NEW -> ExampleAnimationType.SadNew
            EmotionType.REPAIR -> ExampleAnimationType.Repair
            EmotionType.SATISFIED -> ExampleAnimationType.Satisfied
            EmotionType.PANIC -> ExampleAnimationType.Panic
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
            ExampleAnimationType.Scared -> EmotionType.SCARED
            ExampleAnimationType.Sleepy -> EmotionType.SLEEPY
            ExampleAnimationType.Shy -> EmotionType.SHY
            ExampleAnimationType.SadNew -> EmotionType.SAD_NEW
            ExampleAnimationType.Repair -> EmotionType.REPAIR
            ExampleAnimationType.Satisfied -> EmotionType.SATISFIED
            ExampleAnimationType.Panic -> EmotionType.PANIC
        }
    }
} 