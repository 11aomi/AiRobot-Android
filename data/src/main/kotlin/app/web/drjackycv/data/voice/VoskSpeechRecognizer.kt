package app.web.drjackycv.data.voice

import android.content.Context
import app.web.drjackycv.domain.voice.RecognitionResult
import app.web.drjackycv.domain.voice.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VoskSpeechRecognizer @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechRecognizer {

    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var speechService: SpeechService? = null
    
    private var isInitializedFlag = false
    private var isListeningFlag = false
    
    private val recognitionChannel = Channel<RecognitionResult>(Channel.UNLIMITED)
    
    companion object {
        private const val TAG = "VoskSpeechRecognizer"
        private const val SAMPLE_RATE = 16000f
        private const val MODEL_NAME = "vosk-model-small-cn"
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            if (isInitializedFlag) {
                return Result.success(Unit)
            }
            
            Timber.d("初始化Vosk语音识别引擎")
            LibVosk.setLogLevel(LogLevel.INFO)
            
            // 初始化模型
            val modelResult = initializeModel()
            if (modelResult.isFailure) {
                return modelResult
            }
            
            // 创建识别器
            model?.let { m ->
                recognizer = Recognizer(m, SAMPLE_RATE)
                isInitializedFlag = true
                Timber.d("Vosk初始化成功")
                Result.success(Unit)
            } ?: Result.failure(Exception("模型初始化失败"))
            
        } catch (e: Exception) {
            Timber.e(e, "Vosk初始化失败")
            Result.failure(e)
        }
    }

    private fun initializeModel(): Result<Unit> {
        return try {
            val modelDir = File(context.filesDir, MODEL_NAME)
            
            if (!modelDir.exists()) {
                // 尝试从assets复制模型
                copyModelFromAssets(modelDir)
            }
            
            if (!modelDir.exists()) {
                return Result.failure(Exception("语音识别模型未找到"))
            }
            
            model = Model(modelDir.absolutePath)
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "模型初始化失败")
            Result.failure(e)
        }
    }

    private fun copyModelFromAssets(modelDir: File) {
        try {
            modelDir.mkdirs()
            context.assets.list(MODEL_NAME)?.forEach { fileName ->
                context.assets.open("$MODEL_NAME/$fileName").use { input ->
                    File(modelDir, fileName).outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        } catch (e: IOException) {
            Timber.e(e, "复制模型文件失败")
        }
    }

    override suspend fun startListening(): Result<Unit> {
        return try {
            if (!isInitializedFlag) {
                return Result.failure(Exception("语音识别未初始化"))
            }
            
            if (isListeningFlag) {
                return Result.success(Unit)
            }
            
            Timber.d("开始语音识别")
            
            // 重新创建识别器和服务
            recognizer = model?.let { Recognizer(it, SAMPLE_RATE) }
            speechService = recognizer?.let { SpeechService(it, SAMPLE_RATE) }
            
            speechService?.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String?) {
                    hypothesis?.let { parseAndEmitResult(it, false) }
                }

                override fun onResult(hypothesis: String?) {
                    hypothesis?.let { parseAndEmitResult(it, true) }
                }

                override fun onFinalResult(hypothesis: String?) {
                    hypothesis?.let { parseAndEmitResult(it, true) }
                }

                override fun onError(exception: Exception?) {
                    Timber.e(exception, "语音识别错误")
                    recognitionChannel.trySend(
                        RecognitionResult(
                            text = "识别错误: ${exception?.message}",
                            confidence = 0f,
                            isFinal = true
                        )
                    )
                }

                override fun onTimeout() {
                    Timber.d("语音识别超时")
                    recognitionChannel.trySend(
                        RecognitionResult(
                            text = "识别超时",
                            confidence = 0f,
                            isFinal = true
                        )
                    )
                }
            })
            
            isListeningFlag = true
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "启动语音识别失败")
            Result.failure(e)
        }
    }

    private fun parseAndEmitResult(jsonResult: String, isFinal: Boolean) {
        try {
            val text = when {
                jsonResult.contains("\"text\"") -> {
                    jsonResult.substringAfter("\"text\" : \"")
                        .substringBefore("\"")
                        .trim()
                }
                jsonResult.contains("\"partial\"") -> {
                    jsonResult.substringAfter("\"partial\" : \"")
                        .substringBefore("\"")
                        .trim()
                }
                else -> ""
            }
            
            if (text.isNotEmpty()) {
                val result = RecognitionResult(
                    text = text,
                    confidence = 0.8f, // Vosk不提供置信度，使用默认值
                    isFinal = isFinal
                )
                recognitionChannel.trySend(result)
            }
        } catch (e: Exception) {
            Timber.e(e, "解析识别结果失败")
        }
    }

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (!isListeningFlag) {
                return Result.success(Unit)
            }
            
            Timber.d("停止语音识别")
            speechService?.stop()
            speechService = null
            recognizer?.close()
            recognizer = null
            isListeningFlag = false
            
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "停止语音识别失败")
            Result.failure(e)
        }
    }

    override fun getRecognitionResults(): Flow<RecognitionResult> {
        return recognitionChannel.receiveAsFlow()
    }

    override fun isListening(): Boolean = isListeningFlag

    override fun isInitialized(): Boolean = isInitializedFlag

    override fun release() {
        try {
            // 使用runBlocking来调用suspend函数
            kotlinx.coroutines.runBlocking {
                stopListening()
            }
            model?.close()
            model = null
            recognizer = null
            isInitializedFlag = false
            recognitionChannel.close()
            Timber.d("Vosk资源已释放")
        } catch (e: Exception) {
            Timber.e(e, "释放Vosk资源失败")
        }
    }
} 