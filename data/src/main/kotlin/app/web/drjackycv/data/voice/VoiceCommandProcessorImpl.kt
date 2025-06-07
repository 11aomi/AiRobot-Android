package app.web.drjackycv.data.voice

import android.content.Context
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceCommandProcessor
import app.web.drjackycv.domain.voice.VoiceAssistantRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

import app.web.drjackycv.data.voice.Constants

@Singleton
class VoiceCommandProcessorImpl @Inject constructor(
    private val voiceAssistantRepository: VoiceAssistantRepository
) : VoiceCommandProcessor {

    private var isWakeWordActive = false
    private var lastActivityTime = System.currentTimeMillis()
    private var silenceDetectionJob: Job? = null
    private val SILENCE_THRESHOLD = 5000L // 5秒无声音阈值
    
    init {
        initSilenceDetection()
    }
    
    private fun initSilenceDetection() {
        silenceDetectionJob?.cancel()
        silenceDetectionJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                delay(1000) // 每秒检查一次
                val currentTime = System.currentTimeMillis()
                if (isWakeWordActive && 
                    currentTime - lastActivityTime > SILENCE_THRESHOLD) {
                    // 超过5秒无活动，重置为未唤醒状态
                    isWakeWordActive = false
                    // 在协程中不能直接emit到flow
                    break
                }
            }
        }
    }

    override fun startListening() {
        voiceAssistantRepository.startVoiceRecognition()
        startSilenceDetection()
    }

    override fun stopListening() {
        voiceAssistantRepository.stopVoiceRecognition()
        stopSilenceDetection()
        resetWakeWordState()
    }

    override fun getRecognitionResults(): Flow<String> {
        return voiceAssistantRepository.startVoiceRecognition()
    }

    override fun processCommand(text: String): Flow<VoiceCommand> = flow {
        // 更新最后活动时间
        lastActivityTime = System.currentTimeMillis()
        
        // 检查是否包含唤醒词
        if (!isWakeWordActive && isWakeWordDetected(text)) {
            isWakeWordActive = true
            emit(VoiceCommand.WakeWordDetected(text))
            emit(VoiceCommand.Response("我在，请说"))
            return@flow
        }
        
        // 如果已经唤醒，处理命令
        if (isWakeWordActive) {
            // 这里应该实现实际的命令处理逻辑
            when {
                text.contains("你好") -> emit(VoiceCommand.Response("你好，我是${Constants.WAKE_WORD}，有什么可以帮助你的吗？"))
                text.contains("时间") -> {
                    val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    emit(VoiceCommand.Response("现在时间是 $currentTime"))
                }
                text.contains("天气") -> emit(VoiceCommand.Response("今天天气晴朗，温度25度"))
                text.contains("谢谢") -> emit(VoiceCommand.Response("不客气，随时为您服务"))
                else -> emit(VoiceCommand.Response("抱歉，我不太明白你的意思"))
            }
        }
    }.catch { e ->
        emit(VoiceCommand.Error(e.message ?: "Unknown error"))
    }

    override suspend fun synthesizeSpeech(text: String) {
        // 更新最后活动时间
        lastActivityTime = System.currentTimeMillis()
        voiceAssistantRepository.synthesizeSpeech(text)
    }

    override fun isWakeWordDetected(text: String): Boolean {
        // 检查完整的唤醒词
        if (Constants.WAKE_WORD_VARIANTS.any { variant ->
            text.lowercase().contains(variant.lowercase())
        }) {
            return true
        }
        
        // 检查部分唤醒词 - 可能需要更严格的匹配
        val words = text.lowercase().split(" ")
        return Constants.PARTIAL_WAKE_WORDS.any { partial ->
            words.any { word -> word == partial.lowercase() }
        }
    }

    override fun resetWakeWordState() {
        isWakeWordActive = false
    }

    override fun startSilenceDetection() {
        silenceDetectionJob?.cancel()
        silenceDetectionJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                delay(1000) // 每秒检查一次
                val currentTime = System.currentTimeMillis()
                if (isWakeWordActive && 
                    currentTime - lastActivityTime > SILENCE_THRESHOLD) {
                    // 超过5秒无活动，重置为未唤醒状态
                    isWakeWordActive = false
                    break
                }
            }
        }
    }

    override fun stopSilenceDetection() {
        silenceDetectionJob?.cancel()
        silenceDetectionJob = null
    }
}