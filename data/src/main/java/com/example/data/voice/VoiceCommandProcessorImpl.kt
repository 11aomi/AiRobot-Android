package com.example.data.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.domain.voice.VoiceCommandProcessor
import com.example.domain.voice.model.VoiceCommand
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class VoiceCommandProcessorImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : VoiceCommandProcessor {

    private var textToSpeech: TextToSpeech? = null
    private val wakeWord = "小豆"
    
    init {
        initializeTextToSpeech()
    }

    private fun initializeTextToSpeech() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.CHINESE
            }
        }
    }

    override fun processCommand(command: String): Flow<VoiceCommand> = flow {
        try {
            val response = when {
                command.contains("你好") || command.contains("在吗") -> {
                    "你好，我是小豆，有什么可以帮你的吗？"
                }
                command.contains("天气") -> {
                    "抱歉，我还不能查询天气信息"
                }
                command.contains("时间") -> {
                    "现在是${java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(System.currentTimeMillis())}"
                }
                command.contains("日期") -> {
                    "今天是${java.text.SimpleDateFormat("yyyy年MM月dd日", Locale.getDefault()).format(System.currentTimeMillis())}"
                }
                command.contains("再见") || command.contains("拜拜") -> {
                    "再见，有需要随时叫我"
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
        return text.trim().equals(wakeWord, ignoreCase = true)
    }

    override suspend fun synthesizeSpeech(text: String) {
        suspendCoroutine { continuation ->
            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
            textToSpeech?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    continuation.resume(Unit)
                }
                override fun onError(utteranceId: String?) {
                    continuation.resume(Unit)
                }
            })
        }
    }

    override fun startListening() {
        // 实现语音识别启动逻辑
    }

    override fun stopListening() {
        // 实现语音识别停止逻辑
    }

    fun shutdown() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
    }
}