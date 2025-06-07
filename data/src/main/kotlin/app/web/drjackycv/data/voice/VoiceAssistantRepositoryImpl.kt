package app.web.drjackycv.data.voice

import android.content.Context
import android.media.AudioFormat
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.delay
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.*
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
    
    private var isSpeakingFlag = false
    private var isListeningFlag = false
    private var hasRecordPermissionFlag = false

    private val recognitionChannel = Channel<String>()
    private var recognitionJob: Job? = null

    private var isWakeWordDetected = false
    private var lastSoundTime = 0L
    private val SILENCE_TIMEOUT = 5000L // 5秒静音超时
    private val WAKE_WORD = "小宝"

    companion object {
        private const val TAG = "VoiceAssistantRepo"
        private const val SAMPLE_RATE = 16000
        private const val BUFFER_SIZE = 4096
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    init {
        initializeTTS()
        initializeVosk()
    }

    private fun initializeTTS() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.CHINESE
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeakingFlag = true
                        Log.d(TAG, "开始语音合成")
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeakingFlag = false
                        Log.d(TAG, "语音合成完成")
                    }

                    override fun onError(utteranceId: String?) {
                        isSpeakingFlag = false
                        Log.e(TAG, "语音合成错误")
                    }
                })
                Log.d(TAG, "TTS初始化成功")
            }
        }
    }

    private fun initializeVosk() {
        try {
            // 设置日志级别
            LibVosk.setLogLevel(LogLevel.INFO)
            
            // 确保在初始化新实例前释放旧资源
            releaseVoskResources()
            
            // 检查模型文件是否存在
            val modelPath = "vosk-model-small-cn"
            val modelDir = File(context.filesDir, modelPath)
            
            // 如果目标目录不存在，创建它
            if (!modelDir.exists()) {
                if (!modelDir.mkdirs()) {
                    Log.w(TAG, "无法创建模型目录，尝试使用外部存储")
                    // 尝试使用外部存储
                    val externalDir = context.getExternalFilesDir(null)
                    if (externalDir != null) {
                        val externalModelDir = File(externalDir, modelPath)
                        if (!externalModelDir.exists()) {
                            externalModelDir.mkdirs()
                        }
                        // 使用外部存储路径
                        copyAssetsRecursively(modelPath, externalModelDir)
                        model = Model(externalModelDir.absolutePath)
                        recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
                        Log.d(TAG, "使用外部存储初始化Vosk模型成功")
                        return
                    }
                }
            }
            
            // 正常初始化流程
            copyAssetsRecursively(modelPath, modelDir)
            model = Model(modelDir.absolutePath)
            recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
            Log.d(TAG, "Vosk模型初始化成功")
            
        } catch (e: Exception) {
            Log.e(TAG, "Vosk模型初始化失败", e)
            // 尝试使用备用方法初始化
            try {
                initializeVoskFallback()
            } catch (fallbackEx: Exception) {
                Log.e(TAG, "Vosk备用初始化也失败", fallbackEx)
                throw IOException("语音识别模型加载失败: ${e.message}", e)
            }
        }
    }

    private fun initializeVoskFallback() {
        // 备用初始化方法，尝试使用应用内置资源
        val assetManager = context.assets
        val cacheDir = context.cacheDir
        val modelDir = File(cacheDir, "vosk-model")
        
        if (!modelDir.exists()) {
            modelDir.mkdirs()
        }
        
        // 直接从assets复制到缓存目录
        val modelFiles = assetManager.list("vosk-model-small-cn")
        if (modelFiles != null && modelFiles.isNotEmpty()) {
            for (file in modelFiles) {
                val inputStream = assetManager.open("vosk-model-small-cn/$file")
                val outputFile = File(modelDir, file)
                val outputStream = FileOutputStream(outputFile)
                
                val buffer = ByteArray(1024)
                var read: Int
                while (inputStream.read(buffer).also { read = it } != -1) {
                    outputStream.write(buffer, 0, read)
                }
                
                inputStream.close()
                outputStream.flush()
                outputStream.close()
            }
        }
        
        // 使用缓存目录初始化
        model = Model(modelDir.absolutePath)
        recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
        Log.d(TAG, "使用备用方法初始化Vosk模型成功")
    }

    private fun releaseVoskResources() {
        try {
            speechService?.stop()
            speechService = null
            recognizer?.close()
            recognizer = null
            model?.close()
            model = null
            isListeningFlag = false
            Log.d(TAG, "Vosk资源释放完成")
        } catch (e: Exception) {
            Log.e(TAG, "释放Vosk资源时出错", e)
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

    override fun startVoiceRecognition(): Flow<String> = flow {
        if (!hasRecordPermissionFlag) {
            emit("需要录音权限才能使用语音功能")
            return@flow
        }

        try {
            // 确保在开始新的识别前释放资源
            stopVoiceRecognition()
            
            // 重新初始化识别器
            if (model == null || recognizer == null) {
                initializeVosk()
            }
            
            isListeningFlag = true
            lastSoundTime = System.currentTimeMillis()
            
            // 创建新的识别器实例
            recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
            speechService = SpeechService(recognizer, SAMPLE_RATE.toFloat())
            
            // 使用Channel来处理识别结果
            val resultChannel = Channel<String>(Channel.CONFLATED)
            
            speechService?.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String?) {
                    lastSoundTime = System.currentTimeMillis()
                    hypothesis?.let { jsonStr ->
                        if (jsonStr.contains("\"partial\"")) {
                            val partialText = jsonStr
                                .substringAfter("\"partial\" : \"")
                                .substringBefore("\"")
                                .trim()
                            
                            if (partialText.isNotEmpty()) {
                                Log.d(TAG, "部分识别结果: $partialText")
                            }
                        }
                    }
                }

                override fun onResult(hypothesis: String?) {
                    lastSoundTime = System.currentTimeMillis()
                    hypothesis?.let { jsonStr ->
                        if (jsonStr.contains("\"text\"")) {
                            val text = jsonStr
                                .substringAfter("\"text\" : \"")
                                .substringBefore("\"")
                                .trim()
                            
                            if (text.isNotEmpty()) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    if (!isWakeWordDetected) {
                                        if (text.contains(WAKE_WORD)) {
                                            isWakeWordDetected = true
                                            resultChannel.send("已唤醒：$text")
                                        }
                                    } else {
                                        resultChannel.send(text)
                                    }
                                }
                            }
                        }
                    }
                }

                override fun onFinalResult(hypothesis: String?) {
                    // 最终结果已在onResult中处理
                }

                override fun onError(exception: Exception?) {
                    Log.e(TAG, "识别错误: ${exception?.message}")
                    CoroutineScope(Dispatchers.IO).launch {
                        resultChannel.send("语音识别出错：${exception?.message}")
                        stopVoiceRecognition()
                    }
                }

                override fun onTimeout() {
                    Log.w(TAG, "识别超时")
                    isListeningFlag = false
                    CoroutineScope(Dispatchers.IO).launch {
                        resultChannel.send("识别超时，请重试")
                        stopVoiceRecognition()
                    }
                }
            })

            // 启动静音检测
            val silenceJob = CoroutineScope(Dispatchers.IO).launch {
                while (isListeningFlag) {
                    delay(1000)
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastSoundTime > SILENCE_TIMEOUT && !isSpeakingFlag) {
                        isWakeWordDetected = false
                        resultChannel.send("静音超时，请重新唤醒")
                        lastSoundTime = currentTime
                    }
                }
            }

            try {
                // 收集识别结果
                for (result in resultChannel) {
                    emit(result)
                    if (!isListeningFlag) {
                        break
                    }
                }
            } finally {
                silenceJob.cancel()
                resultChannel.close()
            }
            
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) {
                Log.e(TAG, "启动语音识别失败", e)
                emit("语音识别初始化失败：${e.message}")
            }
            stopVoiceRecognition()
        }
    }

    override fun stopVoiceRecognition() {
        try {
            isListeningFlag = false
            isWakeWordDetected = false
            speechService?.stop()
            speechService = null
            recognizer?.close()
            recognizer = null
            Log.i(TAG, "语音识别服务已停止")
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) {
                Log.e(TAG, "停止语音识别失败: ${e.message}")
            }
        }
    }

    override suspend fun synthesizeSpeech(text: String) {
        suspendCancellableCoroutine { continuation ->
            val listener = object : UtteranceProgressListener() {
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
            }

            textToSpeech?.setOnUtteranceProgressListener(listener)

            val params = hashMapOf<String, String>()
            params[TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID] = "messageId"

            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, params)
        }
    }

    override fun isSpeaking(): Boolean = isSpeakingFlag

    override fun isListening(): Boolean = isListeningFlag

    override fun hasRecordPermission(): Boolean {
        return hasRecordPermissionFlag
    }

    override fun setRecordPermission(hasPermission: Boolean) {
        hasRecordPermissionFlag = hasPermission
        Log.d(TAG, "录音权限状态更新: $hasPermission")
    }

    override fun release() {
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            releaseVoskResources()
            Log.i(TAG, "资源释放完成")
        } catch (e: Exception) {
            Log.e(TAG, "资源释放失败: ${e.message}")
        }
    }
}