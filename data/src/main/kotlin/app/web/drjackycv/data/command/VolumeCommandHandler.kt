package app.web.drjackycv.data.command

import app.web.drjackycv.domain.command.*
import app.web.drjackycv.domain.usecase.volume.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 音量控制指令处理器
 * 使用UseCase来处理实际的音量控制逻辑
 */
@Singleton
class VolumeCommandHandler @Inject constructor(
    private val volumeUpUseCase: VolumeUpUseCase,
    private val volumeDownUseCase: VolumeDownUseCase,
    private val setVolumeUseCase: SetVolumeUseCase,
    private val getVolumeUseCase: GetVolumeUseCase,
    private val muteToggleUseCase: MuteToggleUseCase
) : CommandHandler<Command> {
    
    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        return withContext(Dispatchers.IO) {
            when (command.code.fullCode) {
                "F0201" -> handleVolumeUpCommand(command, input, context)
                "F0202" -> handleVolumeDownCommand(command, input, context)
                "F0203" -> handleMuteCommand(command, input, context)
                "F0205" -> handleSetVolumeCommand(command, input, context)
                "F0206" -> handleGetVolumeCommand(command, input, context)
                else -> CommandResult(false, "未知的音量控制指令: ${command.code.fullCode}")
            }
        }
    }
    
    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.FUNCTION && 
               command.code.id.startsWith("02") // F02xx系列为音量控制指令
    }
    
    private suspend fun handleVolumeUpCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理音量调高指令: $input")
            
            // 从输入中解析音量流类型（如果有的话）
            val streamType = parseStreamType(input)
            val showUI = context.systemState["showVolumeUI"] as? Boolean ?: true
            
            val result = volumeUpUseCase(streamType, showUI)
            
            if (result.success) {
                val response = generateVolumeResponse("调高", result.currentVolume, streamType)
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "currentVolume" to result.currentVolume,
                        "maxVolume" to result.maxVolume,
                        "streamType" to result.stream.description
                    ),
                    nextAction = NextAction.ContinueListening
                )
            } else {
                CommandResult(
                    success = false,
                    response = "调大音量失败：${result.errorMessage}",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理音量调高指令失败")
            CommandResult(
                success = false,
                response = "音量控制出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    private suspend fun handleVolumeDownCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理音量调低指令: $input")
            
            val streamType = parseStreamType(input)
            val showUI = context.systemState["showVolumeUI"] as? Boolean ?: true
            
            val result = volumeDownUseCase(streamType, showUI)
            
            if (result.success) {
                val response = generateVolumeResponse("调低", result.currentVolume, streamType)
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "currentVolume" to result.currentVolume,
                        "maxVolume" to result.maxVolume,
                        "streamType" to result.stream.description
                    ),
                    nextAction = NextAction.ContinueListening
                )
            } else {
                CommandResult(
                    success = false,
                    response = "调小音量失败：${result.errorMessage}",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理音量调低指令失败")
            CommandResult(
                success = false,
                response = "音量控制出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    private suspend fun handleMuteCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理静音指令: $input")
            
            val streamType = parseStreamType(input)
            val mute = input.contains("静音") || input.contains("关闭")
            
            val result = muteToggleUseCase(mute, streamType)
            
            if (result.success) {
                val action = if (mute) "静音" else "取消静音"
                val response = "${streamType.description}已${action}"
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "muted" to mute,
                        "streamType" to result.stream.description
                    ),
                    nextAction = NextAction.ContinueListening
                )
            } else {
                CommandResult(
                    success = false,
                    response = "静音控制失败：${result.errorMessage}",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理静音指令失败")
            CommandResult(
                success = false,
                response = "静音控制出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    private suspend fun handleSetVolumeCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理设置音量指令: $input")
            
            val streamType = parseStreamType(input)
            val targetVolume = parseVolumeLevel(input)
            val showUI = context.systemState["showVolumeUI"] as? Boolean ?: true
            
            if (targetVolume == null) {
                return CommandResult(
                    success = false,
                    response = "请指定音量大小，比如'设置音量为50%'",
                    shouldSpeak = true
                )
            }
            
            val result = setVolumeUseCase(targetVolume, streamType, showUI)
            
            if (result.success) {
                val response = "${streamType.description}已设置为${result.currentVolume}%"
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "currentVolume" to result.currentVolume,
                        "maxVolume" to result.maxVolume,
                        "streamType" to result.stream.description
                    ),
                    nextAction = NextAction.ContinueListening
                )
            } else {
                CommandResult(
                    success = false,
                    response = "设置音量失败：${result.errorMessage}",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理设置音量指令失败")
            CommandResult(
                success = false,
                response = "音量设置出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    private suspend fun handleGetVolumeCommand(
        command: Command, 
        input: String, 
        context: CommandContext
    ): CommandResult {
        return try {
            Timber.d("处理查询音量指令: $input")
            
            val streamType = parseStreamType(input)
            val result = getVolumeUseCase(streamType)
            
            if (result.success) {
                val response = "当前${streamType.description}为${result.currentVolume}%"
                CommandResult(
                    success = true,
                    response = response,
                    shouldSpeak = true,
                    additionalData = mapOf(
                        "currentVolume" to result.currentVolume,
                        "maxVolume" to result.maxVolume,
                        "streamType" to result.stream.description
                    ),
                    nextAction = NextAction.ContinueListening
                )
            } else {
                CommandResult(
                    success = false,
                    response = "查询音量失败：${result.errorMessage}",
                    shouldSpeak = true
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "处理查询音量指令失败")
            CommandResult(
                success = false,
                response = "音量查询出现错误，请稍后再试",
                shouldSpeak = true
            )
        }
    }
    
    /**
     * 从输入文本中解析音频流类型
     */
    private fun parseStreamType(input: String): AudioStreamType {
        return when {
            input.contains("通话") || input.contains("电话") -> AudioStreamType.VOICE_CALL
            input.contains("铃声") -> AudioStreamType.RING
            input.contains("闹钟") -> AudioStreamType.ALARM
            input.contains("通知") -> AudioStreamType.NOTIFICATION
            input.contains("系统") -> AudioStreamType.SYSTEM
            else -> AudioStreamType.MEDIA // 默认为媒体音量
        }
    }
    
    /**
     * 从输入文本中解析音量级别
     */
    private fun parseVolumeLevel(input: String): Int? {
        // 尝试提取百分比 "50%", "80%"
        val percentageRegex = """(\d+)%""".toRegex()
        percentageRegex.find(input)?.let { matchResult ->
            return matchResult.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
        }
        
        // 尝试提取数字 "设置音量为50", "音量调到80"
        val numberRegex = """(?:为|到|成)\s*(\d+)""".toRegex()
        numberRegex.find(input)?.let { matchResult ->
            return matchResult.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
        }
        
        // 尝试从常见描述中推断
        return when {
            input.contains("最大") || input.contains("最高") -> 100
            input.contains("最小") || input.contains("最低") -> 0
            input.contains("中等") || input.contains("一半") -> 50
            input.contains("很大") || input.contains("很高") -> 80
            input.contains("很小") || input.contains("很低") -> 20
            else -> null
        }
    }
    
    /**
     * 生成音量变化的响应文本
     */
    private fun generateVolumeResponse(action: String, currentVolume: Int, streamType: AudioStreamType): String {
        val volumeDescription = when {
            currentVolume >= 80 -> "很大"
            currentVolume >= 60 -> "较大"
            currentVolume >= 40 -> "中等"
            currentVolume >= 20 -> "较小"
            else -> "很小"
        }
        
        return "${streamType.description}已${action}，当前音量${volumeDescription}（${currentVolume}%）"
    }
} 