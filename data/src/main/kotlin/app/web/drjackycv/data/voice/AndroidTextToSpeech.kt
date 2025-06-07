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

    companion object {
        private const val TAG = "AndroidTTS"
        private const val UTTERANCE_ID = "voice_assistant_utterance"
    }

    override suspend fun initialize(): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            try {
                if (isInitializedFlag) {
                    continuation.resume(Result.success(Unit))
                    return@suspendCancellableCoroutine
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
                                setupUtteranceListener()

                                isInitializedFlag = true
                                Timber.d("TTS初始化成功")
                                continuation.resume(Result.success(Unit))
                            } catch (e: Exception) {
                                Timber.e(e, "TTS设置失败")
                                continuation.resume(Result.failure(e))
                            }
                        }
                        else -> {
                            val error = Exception("TTS初始化失败，状态码: $status")
                            Timber.e(error)
                            continuation.resume(Result.failure(error))
                        }
                    }
                }

                continuation.invokeOnCancellation {
                    textToSpeech?.shutdown()
                    textToSpeech = null
                }

            } catch (e: Exception) {
                Timber.e(e, "创建TTS实例失败")
                continuation.resume(Result.failure(e))
            }
        }
    }

    private fun setupUtteranceListener() {
        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                Timber.d("开始朗读: $utteranceId")
                isSpeakingFlag = true
            }

            override fun onDone(utteranceId: String?) {
                Timber.d("朗读完成: $utteranceId")
                isSpeakingFlag = false
            }

            override fun onError(utteranceId: String?) {
                Timber.e("朗读错误: $utteranceId")
                isSpeakingFlag = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Timber.e("朗读错误: $utteranceId, 错误码: $errorCode")
                isSpeakingFlag = false
            }
        })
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

                // 设置完成监听器
                val utteranceId = "${UTTERANCE_ID}_${System.currentTimeMillis()}"
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {
                        if (id == utteranceId) {
                            isSpeakingFlag = true
                        }
                    }

                    override fun onDone(id: String?) {
                        if (id == utteranceId) {
                            isSpeakingFlag = false
                            continuation.resume(Result.success(Unit))
                        }
                    }

                    override fun onError(id: String?) {
                        if (id == utteranceId) {
                            isSpeakingFlag = false
                            continuation.resume(Result.failure(Exception("TTS朗读失败")))
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId) {
                            isSpeakingFlag = false
                            continuation.resume(Result.failure(Exception("TTS朗读失败，错误码: $errorCode")))
                        }
                    }
                })

                // 开始朗读
                val result = textToSpeech?.speak(
                    text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    utteranceId
                )

                if (result != TextToSpeech.SUCCESS) {
                    continuation.resume(Result.failure(Exception("TTS朗读启动失败")))
                }

                continuation.invokeOnCancellation {
                    stop()
                }

            } catch (e: Exception) {
                Timber.e(e, "TTS朗读异常")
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
            stop()
            textToSpeech?.shutdown()
            textToSpeech = null
            isInitializedFlag = false
            isSpeakingFlag = false
            Timber.d("TTS资源已释放")
        } catch (e: Exception) {
            Timber.e(e, "释放TTS资源失败")
        }
    }
} 