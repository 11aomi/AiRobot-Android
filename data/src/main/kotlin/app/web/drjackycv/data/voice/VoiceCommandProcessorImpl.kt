package app.web.drjackycv.data.voice

import android.content.Context
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceCommandProcessor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

import app.web.drjackycv.data.voice.Constants

class VoiceCommandProcessorImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val voiceAssistantRepository: VoiceAssistantRepositoryImpl
) : VoiceCommandProcessor {

    private val wakeWord = Constants.WAKE_WORD_VARIANTS
    private var isAwake = false
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun processCommand(command: String): Flow<VoiceCommand> = flow {
        try {
            if (isWakeWord(command)) {
                isAwake = true
                emit(VoiceCommand.Response("你好，我是小宝，有什么可以帮你的吗？"))
                return@flow
            }

            if (!isAwake) {
                return@flow
            }

            val response = when {
                command.contains("你好") || command.contains("在吗") -> {
                    "你好，我是小宝，有什么可以帮你的吗？"
                }

                command.contains("天气") -> {
                    "抱歉，我还不能查询天气信息"
                }

                command.contains("时间") -> {
                    "现在是${SimpleDateFormat("HH:mm", Locale.getDefault()).format(System.currentTimeMillis())}"
                }

                command.contains("日期") -> {
                    "今天是${
                        SimpleDateFormat(
                            "yyyy年MM月dd日",
                            Locale.getDefault()
                        ).format(System.currentTimeMillis())
                    }"
                }

                command.contains("再见") || command.contains("拜拜") -> {
                    isAwake = false
                    "再见，有需要随时叫我"
                }

                command.isEmpty() -> {
                    return@flow
                }

                else -> {
                    "抱歉，我还不能理解这个指令"
                }
            }
            emit(VoiceCommand.Response(response))
        } catch (e: Exception) {
            emit(VoiceCommand.Error("处理命令时出错：${e.message}"))
        }
    }

    override fun isWakeWord(text: String): Boolean {
        //return text.trim().equals(wakeWord, ignoreCase = true)
        return wakeWord.any { it.equals(text.trim(), ignoreCase = true) }
    }

    override suspend fun synthesizeSpeech(text: String) {
        voiceAssistantRepository.synthesizeSpeech(text)
    }

    override fun startListening() {
        scope.launch {
            try {
                voiceAssistantRepository.startVoiceRecognition()
            } catch (e: Exception) {
                // 处理错误
            }
        }
    }

    override fun stopListening() {
        voiceAssistantRepository.stopVoiceRecognition()
        isAwake = false
    }

    fun release() {
        scope.cancel()
        voiceAssistantRepository.release()
        isAwake = false
    }
}