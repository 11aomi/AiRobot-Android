package app.web.drjackycv.data.voice

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import app.web.drjackycv.domain.voice.VoiceAssistantRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class VoiceAssistantRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : VoiceAssistantRepository {
    private var textToSpeech: TextToSpeech? = null
    private var speechService: SpeechService? = null
    private var model: Model? = null

    private var recognizer: Recognizer? = null
    private val recognitionChannel = Channel<String>()
    private var isInitialized = false
    private var recognitionJob: Job? = null
    private var audioRecord: AudioRecord? = null

    companion object {
        private const val TAG = "VoiceAssistantRepo"
        private const val SAMPLE_RATE = 16000
        private const val BUFFER_SIZE = 4096
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    init {
        initializeTextToSpeech()
        initializeVosk()
    }

    private fun initializeTextToSpeech() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.CHINESE
                Log.d(TAG, "TTS初始化成功")
            }
        }
    }

    private fun initializeVosk() {
        // 设置日志级别
        LibVosk.setLogLevel(LogLevel.INFO)

        try {
            // 检查模型文件是否存在
            val modelPath = "vosk-model-small-cn"
            val modelDir = File(context.filesDir, modelPath)

            // 检查assets中的模型文件
            val assetFiles = context.assets.list(modelPath)
            if (assetFiles == null || assetFiles.isEmpty()) {
                throw IOException("assets目录中找不到模型文件，请确保模型文件已正确放置在assets/vosk-model-small-cn目录下")
            }

            Log.d(TAG, "assets中的模型文件: ${assetFiles.joinToString()}")

            // 如果目标目录存在，先删除它
            if (modelDir.exists()) {
                modelDir.deleteRecursively()
            }

            // 创建新的模型目录
            if (!modelDir.mkdirs()) {
                throw IOException("无法创建模型目录: ${modelDir.absolutePath}")
            }

            // 复制所有文件和目录
            copyAssetsRecursively(modelPath, modelDir)

            // 检查模型目录中的文件
            val modelFiles = modelDir.list()
            if (modelFiles == null || modelFiles.isEmpty()) {
                throw IOException("模型目录为空: ${modelDir.absolutePath}")
            }
            Log.d(TAG, "模型目录中的文件: ${modelFiles.joinToString()}")

            // 使用文件路径加载模型
            Log.d(TAG, "开始加载模型，路径: ${modelDir.absolutePath}")
            model = Model(modelDir.absolutePath)
            recognizer = Recognizer(model, 16000f)
            Log.d(TAG, "Vosk模型初始化成功")
        } catch (e: IOException) {
            Log.e(TAG, "Vosk模型初始化失败", e)
            throw IOException("语音识别模型加载失败: ${e.message}", e)
        }
    }

    private fun copyAssetsRecursively(assetPath: String, destDir: File) {
        try {
            val files = context.assets.list(assetPath)
            if (files != null && files.isNotEmpty()) {
                // 这是一个目录
                files.forEach { fileName ->
                    val newAssetPath = "$assetPath/$fileName"
                    val newDestFile = File(destDir, fileName)

                    if (context.assets.list(newAssetPath)?.isNotEmpty() == true) {
                        // 如果是目录，创建目录并递归复制
                        newDestFile.mkdirs()
                        copyAssetsRecursively(newAssetPath, newDestFile)
                    } else {
                        // 如果是文件，直接复制
                        context.assets.open(newAssetPath).use { input ->
                            FileOutputStream(newDestFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                        Log.d(TAG, "已复制文件: $newAssetPath -> ${newDestFile.absolutePath}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "复制文件失败: $assetPath", e)
            throw IOException("复制模型文件失败: $assetPath", e)
        }
    }

    override suspend fun startVoiceRecognition() {
        if (!isInitialized || model == null) {
            recognitionChannel.send("语音识别初始化失败")
            return
        }

        try {
            val recognizer = Recognizer(model, 16000.0f)

            speechService = SpeechService(recognizer, 16000.0f)
            speechService?.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String?) {
                    // 部分识别结果，可以忽略
                }

                override fun onResult(hypothesis: String?) {
                    hypothesis?.let {
                        if (it.isNotEmpty()) {
                            CoroutineScope(Dispatchers.IO).launch {
                                recognitionChannel.send(it)
                                Log.d(TAG, "检测到唤醒词: $it")
                            }
                        }
                    }
                }

                override fun onFinalResult(hypothesis: String?) {
                    // 最终识别结果，可以忽略，因为我们在onResult中已经处理了
                }

                override fun onError(exception: Exception?) {
                    Log.e(TAG, "识别错误: ${exception?.message}")
                    CoroutineScope(Dispatchers.IO).launch {
                        recognitionChannel.send("语音识别出错：${exception?.message}")
                    }
                }

                override fun onTimeout() {
                    Log.w(TAG, "识别超时")
                }
            })

            Log.i(TAG, "语音识别服务启动成功")

        } catch (e: Exception) {
            Log.e(TAG, "启动语音识别失败: ${e.message}")
            recognitionChannel.send("语音识别出错：${e.message}")
        }
    }

    override fun stopVoiceRecognition() {
        try {
            speechService?.stop()
            speechService = null
            Log.i(TAG, "语音识别服务已停止")
        } catch (e: Exception) {
            Log.e(TAG, "停止语音识别失败: ${e.message}")
        }
    }

    override suspend fun synthesizeSpeech(text: String) {
        suspendCoroutine { continuation ->
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    Log.i(TAG, "开始语音合成")
                }

                override fun onDone(utteranceId: String?) {
                    Log.i(TAG, "语音合成完成")
                    continuation.resume(Unit)
                }

                override fun onError(utteranceId: String?) {
                    Log.e(TAG, "语音合成错误")
                    continuation.resume(Unit)
                }
            })

            val params = hashMapOf<String, String>()
            params[TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID] = "messageId"

            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, params)
        }
    }

    override fun getRecognitionFlow(): Flow<String> = flow {
        for (text in recognitionChannel) {
            emit(text)
        }
    }

    override fun release() {
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            stopVoiceRecognition()
            model?.close()
            Log.i(TAG, "资源释放完成")
        } catch (e: Exception) {
            Log.e(TAG, "资源释放失败: ${e.message}")
        }
    }
}