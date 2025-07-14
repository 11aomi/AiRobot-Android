package app.web.drjackycv.data.command

import app.web.drjackycv.domain.command.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 相机指令处理器
 * 按照音量调节的方式实现，但不依赖UseCase
 */
@Singleton
class CameraCommandHandler @Inject constructor() : CommandHandler<Command> {
    
    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        return withContext(Dispatchers.IO) {
            when (command.code.fullCode) {
                "F0109" -> handleCameraCommand(command, input, context)
                "F0110" -> handleVisionCameraCommand(command, input, context)
                "F0111" -> handleStopVisionCameraCommand(command, input, context)
                else -> CommandResult(false, "未知的相机指令: ${command.code.fullCode}")
            }
        }
    }
    
    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.FUNCTION && 
               command.code.id in listOf("0109", "0110", "0111")
    }
    
    private suspend fun handleCameraCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理相机指令: $input")
            
            // 从输入中解析相机动作（打开/关闭/拍照等）
            val action = parseCameraAction(input)
            val showPreview = context.systemState["showCameraPreview"] as? Boolean ?: true
            
            // 模拟相机操作结果
            val success = true // 假设操作成功
            val cameraState = when (action) {
                "open" -> "opened"
                "close" -> "closed"
                "capture" -> "capturing"
                "record" -> "recording"
                "preview" -> "previewing"
                else -> "ready"
            }
            
            if (success) {
                val response = generateCameraResponse(action, cameraState)
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "cameraState" to cameraState,
                        "action" to action,
                        "previewEnabled" to showPreview
                    ),
                    nextAction = NextAction.ExecuteFunction("camera", mapOf("action" to action))
                )
            } else {
                CommandResult(
                    success = false,
                    response = "相机操作失败",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理相机指令失败")
            CommandResult(
                success = false,
                response = "相机控制出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    private suspend fun handleVisionCameraCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理视觉识别指令: $input")
            
            // 从输入中解析视觉识别类型（人脸识别/物体识别等）
            val visionType = parseVisionType(input)
            val enableRealtime = context.systemState["enableRealtimeVision"] as? Boolean ?: false
            
            // 模拟视觉识别启动结果
            val success = true // 假设操作成功
            val detectionEnabled = true
            
            if (success) {
                val response = generateVisionResponse(visionType, detectionEnabled)
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "visionType" to visionType,
                        "detectionEnabled" to detectionEnabled,
                        "realtimeMode" to enableRealtime
                    ),
                    nextAction = NextAction.ExecuteFunction("startVisionDetection", mapOf(
                        "visionType" to visionType,
                        "realtime" to enableRealtime
                    ))
                )
            } else {
                CommandResult(
                    success = false,
                    response = "视觉识别启动失败",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理视觉识别指令失败")
            CommandResult(
                success = false,
                response = "视觉识别出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    /**
     * 解析相机动作
     */
    private fun parseCameraAction(input: String): String {
        val normalizedInput = input.lowercase()
        return when {
            normalizedInput.contains("打开") || normalizedInput.contains("启动") -> "open"
            normalizedInput.contains("关闭") || normalizedInput.contains("停止") -> "close"
            normalizedInput.contains("拍照") || normalizedInput.contains("拍摄") -> "capture"
            normalizedInput.contains("录像") || normalizedInput.contains("录制") -> "record"
            normalizedInput.contains("预览") -> "preview"
            else -> "open" // 默认打开相机
        }
    }
    
    /**
     * 解析视觉识别类型
     */
    private fun parseVisionType(input: String): String {
        val normalizedInput = input.lowercase()
        return when {
            normalizedInput.contains("人脸") || normalizedInput.contains("脸部") -> "face"
            normalizedInput.contains("物体") || normalizedInput.contains("对象") -> "object"
            normalizedInput.contains("文字") || normalizedInput.contains("文本") -> "text"
            normalizedInput.contains("手势") -> "gesture"
            normalizedInput.contains("二维码") || normalizedInput.contains("条码") -> "qrcode"
            else -> "face" // 默认人脸识别
        }
    }
    
    /**
     * 生成相机响应
     */
    private fun generateCameraResponse(action: String, cameraState: String): String {
        return when (action) {
            "open" -> when (cameraState) {
                "opened" -> "相机已打开，准备就绪"
                "opening" -> "正在打开相机，请稍等..."
                else -> "相机启动中"
            }
            "close" -> "相机已关闭"
            "capture" -> "正在拍照，请保持稳定"
            "record" -> "开始录制视频"
            "preview" -> "相机预览已启动"
            else -> "相机操作已执行"
        }
    }
    
    /**
     * 处理关闭视觉识别指令
     */
    private suspend fun handleStopVisionCameraCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理关闭视觉识别指令: $input")
            
            // 从输入中解析要关闭的视觉识别类型
            val stopType = parseStopVisionType(input)
            val isImmediate = input.contains("立即") || input.contains("马上") || input.contains("现在")
            
            // 模拟关闭视觉识别结果
            val success = true // 假设操作成功
            val detectionStopped = true
            
            if (success) {
                val response = generateStopVisionResponse(stopType, detectionStopped)
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "stopType" to stopType,
                        "detectionStopped" to detectionStopped,
                        "isImmediate" to isImmediate
                    ),
                    nextAction = NextAction.ExecuteFunction("stopVisionDetection", mapOf(
                        "stopType" to stopType,
                        "isImmediate" to isImmediate
                    ))
                )
            } else {
                CommandResult(
                    success = false,
                    response = "关闭视觉识别失败",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理关闭视觉识别指令失败")
            CommandResult(
                success = false,
                response = "关闭视觉识别出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    /**
     * 解析要关闭的视觉识别类型
     */
    private fun parseStopVisionType(input: String): String {
        val normalizedInput = input.lowercase()
        return when {
            normalizedInput.contains("人脸") || normalizedInput.contains("脸部") -> "face"
            normalizedInput.contains("物体") || normalizedInput.contains("对象") -> "object"
            normalizedInput.contains("文字") || normalizedInput.contains("文本") -> "text"
            normalizedInput.contains("手势") -> "gesture"
            normalizedInput.contains("二维码") || normalizedInput.contains("条码") -> "qrcode"
            else -> "all" // 默认关闭所有检测
        }
    }
    
    /**
     * 生成关闭视觉识别响应
     */
    private fun generateStopVisionResponse(stopType: String, detectionStopped: Boolean): String {
        val typeDesc = when (stopType) {
            "face" -> "人脸识别"
            "object" -> "物体识别"
            "text" -> "文字识别"
            "gesture" -> "手势识别"
            "qrcode" -> "二维码识别"
            "all" -> "视觉检测"
            else -> "视觉检测"
        }
        
        return if (detectionStopped) {
            "已关闭${typeDesc}功能"
        } else {
            "正在关闭${typeDesc}功能..."
        }
    }
    
    /**
     * 生成视觉识别响应
     */
    private fun generateVisionResponse(visionType: String, detectionEnabled: Boolean): String {
        val typeDesc = when (visionType) {
            "face" -> "人脸识别"
            "object" -> "物体识别"
            "text" -> "文字识别"
            "gesture" -> "手势识别"
            "qrcode" -> "二维码识别"
            else -> "人脸识别"
        }
        
        return if (detectionEnabled) {
            "已启动${typeDesc}，正在分析画面..."
        } else {
            "正在初始化${typeDesc}功能..."
        }
    }
} 