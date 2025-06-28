package app.web.drjackycv.data.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.web.drjackycv.domain.voice.TextToSpeechManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class AndroidTextToSpeech @Inject constructor(
    @ApplicationContext private val context: Context
) : TextToSpeechManager {

    private var textToSpeech: TextToSpeech? = null
    private var isInitializedFlag = false
    private var isSpeakingFlag = false
    private var completionCallback: ((Result<Unit>) -> Unit)? = null

    companion object {
        private const val TAG = "AndroidTTS"
        private const val UTTERANCE_ID = "voice_assistant_utterance"
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            Timber.d("开始朗读: $utteranceId")
            isSpeakingFlag = true
        }

        override fun onDone(utteranceId: String?) {
            Timber.d("朗读完成: $utteranceId")
            isSpeakingFlag = false
            completionCallback?.invoke(Result.success(Unit))
            completionCallback = null
        }

        override fun onError(utteranceId: String?) {
            Timber.e("朗读错误: $utteranceId")
            isSpeakingFlag = false
            completionCallback?.invoke(Result.failure(Exception("TTS朗读失败")))
            completionCallback = null
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            Timber.e("朗读错误: $utteranceId, 错误码: $errorCode")
            isSpeakingFlag = false
            completionCallback?.invoke(Result.failure(Exception("TTS朗读失败，错误码: $errorCode")))
            completionCallback = null
        }
    }

    override suspend fun initialize(): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            try {
                // 如果已经初始化，直接返回成功
                if (isInitializedFlag && textToSpeech != null) {
                    Timber.d("TTS已初始化，跳过重复初始化")
                    continuation.resume(Result.success(Unit))
                    return@suspendCancellableCoroutine
                }
                
                // 如果有旧的实例，先释放
                synchronized(this) {
                    textToSpeech?.let {
                        try {
                            it.setOnUtteranceProgressListener(null)
                            it.shutdown()
                            Timber.d("释放旧的TTS实例")
                        } catch (e: Exception) {
                            Timber.e(e, "释放旧的TTS实例失败")
                        }
                        textToSpeech = null
                    }
                }

                Timber.d("初始化TTS引擎")

                textToSpeech = TextToSpeech(context) { status ->
                    when (status) {
                        TextToSpeech.SUCCESS -> {
                            try {
                                // 设置中文语言
                                val result = textToSpeech?.setLanguage(Locale.CHINESE)
                                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                                    Timber.w("中文不支持，尝试使用英文")
                                    textToSpeech?.setLanguage(Locale.ENGLISH)
                                }

                                // 设置语音参数
                                textToSpeech?.setSpeechRate(1.0f)
                                textToSpeech?.setPitch(1.0f)

                                // 设置监听器
                                textToSpeech?.setOnUtteranceProgressListener(utteranceListener)

                                isInitializedFlag = true
                                Timber.d("TTS初始化成功")
                                continuation.resume(Result.success(Unit))
                            } catch (e: Exception) {
                                Timber.e(e, "TTS设置失败")
                                isInitializedFlag = false
                                continuation.resume(Result.failure(e))
                            }
                        }
                        else -> {
                            val error = Exception("TTS初始化失败，状态码: $status")
                            Timber.e(error)
                            isInitializedFlag = false
                            continuation.resume(Result.failure(error))
                        }
                    }
                }

                continuation.invokeOnCancellation {
                    Timber.d("TTS初始化被取消")
                    synchronized(this) {
                        textToSpeech?.shutdown()
                        textToSpeech = null
                        isInitializedFlag = false
                    }
                }

            } catch (e: Exception) {
                Timber.e(e, "创建TTS实例失败")
                isInitializedFlag = false
                continuation.resume(Result.failure(e))
            }
        }
    }


    override suspend fun speak(text: String): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            try {
                if (!isInitializedFlag) {
                    continuation.resume(Result.failure(Exception("TTS未初始化")))
                    return@suspendCancellableCoroutine
                }

                if (text.isEmpty()) {
                    continuation.resume(Result.success(Unit))
                    return@suspendCancellableCoroutine
                }

                Timber.d("开始朗读: $text")

                // 设置完成回调
                completionCallback = { result ->
                    continuation.resume(result)
                }

                // 使用全局utteranceId
                val utteranceId = "${UTTERANCE_ID}_${System.currentTimeMillis()}"
                
                // 开始朗读
                val result = textToSpeech?.speak(
                    text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    utteranceId
                )

                if (result != TextToSpeech.SUCCESS) {
                    completionCallback = null
                    continuation.resume(Result.failure(Exception("TTS朗读启动失败")))
                }

                continuation.invokeOnCancellation {
                    stop()
                    completionCallback = null
                }

            } catch (e: Exception) {
                Timber.e(e, "TTS朗读异常")
                completionCallback = null
                continuation.resume(Result.failure(e))
            }
        }
    }

    override fun stop() {
        try {
            textToSpeech?.stop()
            isSpeakingFlag = false
            Timber.d("TTS停止朗读")
        } catch (e: Exception) {
            Timber.e(e, "停止TTS失败")
        }
    }

    override fun isSpeaking(): Boolean = isSpeakingFlag

    override fun isInitialized(): Boolean = isInitializedFlag

    override fun setSpeechRate(rate: Float) {
        try {
            textToSpeech?.setSpeechRate(rate.coerceIn(0.1f, 3.0f))
            Timber.d("设置语速: $rate")
        } catch (e: Exception) {
            Timber.e(e, "设置语速失败")
        }
    }

    override fun setVolume(volume: Float) {
        // Android TTS不直接支持音量设置，可以通过AudioManager实现
        Timber.d("设置音量: $volume (当前实现未支持)")
    }

    override fun release() {
        try {
            Timber.d("开始释放TTS资源")
            
            // 先停止朗读
            stop()
            
            // 确保回调不会被触发
            completionCallback = null
            
            // 释放TextToSpeech实例
            synchronized(this) {
                try {
                    if (textToSpeech != null) {
                        textToSpeech?.setOnUtteranceProgressListener(null)
                        textToSpeech?.shutdown()
                        textToSpeech = null
                        Timber.d("TTS引擎已关闭")
                    }
                } catch (e: Exception) {
                    Timber.e(e, "关闭TTS引擎失败")
                }
            }
            
            // 重置状态
            isInitializedFlag = false
            isSpeakingFlag = false
            
            Timber.d("TTS资源已完全释放")
        } catch (e: Exception) {
            Timber.e(e, "释放TTS资源失败")
            // 即使失败也要重置状态标志
            isInitializedFlag = false
            isSpeakingFlag = false
            textToSpeech = null
        }
    }
} 