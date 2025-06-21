package app.web.drjackycv.data.voice

import android.app.Application
import android.content.res.AssetManager
import android.util.Log
import android.content.Context
import app.web.drjackycv.domain.voice.RecognitionResult
import app.web.drjackycv.domain.voice.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 应用程序入口类，负责初始化本地库
 */
//class SherpaApplication : Application() {
//    companion object {
//        private const val TAG = "sherpa-onnx"
//    }
//
//    override fun onCreate() {
//        super.onCreate()
//
//        try {
//            // 加载本地库
//            NativeLibraryLoader.loadLibraries()
//            Log.i(TAG, "Native libraries loaded successfully")
//        } catch (e: Exception) {
//            Log.e(TAG, "Failed to load native libraries: ${e.message}")
//            e.printStackTrace()
//        }
//    }
//}

/**
 * 本地库加载器，负责加载所需的本地库
 */
object NativeLibraryLoader {
    private const val TAG = "NativeLibraryLoader"

    fun loadLibraries() {
        try {
            // Load libraries in order of dependency
            System.loadLibrary("onnxruntime")
            Log.i(TAG, "Successfully loaded onnxruntime library")

            System.loadLibrary("onnxruntime4j_jni")
            Log.i(TAG, "Successfully loaded onnxruntime4j_jni library")

            System.loadLibrary("sherpa-onnx-jni")
            Log.i(TAG, "Successfully loaded sherpa-onnx-jni library")
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "Failed to load native libraries: ${e.message}")
            throw e
        }
    }
}

/**
 * 音频特征提取配置
 */
data class FeatureConfig(
    var sampleRate: Int = 16000,
    var featureDim: Int = 80,
    var dither: Float = 0.0f
)

fun getFeatureConfig(sampleRate: Int, featureDim: Int): FeatureConfig {
    return FeatureConfig(sampleRate = sampleRate, featureDim = featureDim)
}

/**
 * 同音词替换配置
 */
data class HomophoneReplacerConfig(
    var filename: String = ""
)

/**
 * 离线语音识别流，用于处理音频数据
 */
class OfflineStream(var ptr: Long) {
    fun acceptWaveform(samples: FloatArray, sampleRate: Int) =
        acceptWaveform(ptr, samples, sampleRate)

    protected fun finalize() {
        if (ptr != 0L) {
            delete(ptr)
            ptr = 0
        }
    }

    fun release() = finalize()

    fun use(block: (OfflineStream) -> Unit) {
        try {
            block(this)
        } finally {
            release()
        }
    }

    private external fun acceptWaveform(ptr: Long, samples: FloatArray, sampleRate: Int)
    private external fun delete(ptr: Long)

    companion object {
        init {
            System.loadLibrary("sherpa-onnx-jni")
        }
    }
}

/**
 * 离线语音识别结果
 */
data class OfflineRecognizerResult(
    val text: String,
    val tokens: Array<String>,
    val timestamps: FloatArray,
    val lang: String,
    val emotion: String,
    val event: String,
)

/**
 * Transducer模型配置
 */
data class OfflineTransducerModelConfig(
    var encoder: String = "",
    var decoder: String = "",
    var joiner: String = "",
)

/**
 * Paraformer模型配置
 */
data class OfflineParaformerModelConfig(
    var model: String = "",
)

/**
 * NeMo Enc-Dec CTC模型配置
 */
data class OfflineNemoEncDecCtcModelConfig(
    var model: String = "",
)

/**
 * Dolphin模型配置
 */
data class OfflineDolphinModelConfig(
    var model: String = "",
)

/**
 * Whisper模型配置
 */
data class OfflineWhisperModelConfig(
    var encoder: String = "",
    var decoder: String = "",
    var language: String = "en", // Used with multilingual model
    var task: String = "transcribe", // transcribe or translate
    var tailPaddings: Int = 1000, // Padding added at the end of the samples
)

/**
 * FireRed ASR模型配置
 */
data class OfflineFireRedAsrModelConfig(
    var encoder: String = "",
    var decoder: String = "",
)

/**
 * Moonshine模型配置
 */
data class OfflineMoonshineModelConfig(
    var preprocessor: String = "",
    var encoder: String = "",
    var uncachedDecoder: String = "",
    var cachedDecoder: String = "",
)

/**
 * SenseVoice模型配置
 */
data class OfflineSenseVoiceModelConfig(
    var model: String = "",
    var language: String = "",
    var useInverseTextNormalization: Boolean = true,
)

/**
 * 离线模型总配置
 */
data class OfflineModelConfig(
    var transducer: OfflineTransducerModelConfig = OfflineTransducerModelConfig(),
    var paraformer: OfflineParaformerModelConfig = OfflineParaformerModelConfig(),
    var whisper: OfflineWhisperModelConfig = OfflineWhisperModelConfig(),
    var fireRedAsr: OfflineFireRedAsrModelConfig = OfflineFireRedAsrModelConfig(),
    var moonshine: OfflineMoonshineModelConfig = OfflineMoonshineModelConfig(),
    var nemo: OfflineNemoEncDecCtcModelConfig = OfflineNemoEncDecCtcModelConfig(),
    var senseVoice: OfflineSenseVoiceModelConfig = OfflineSenseVoiceModelConfig(),
    var dolphin: OfflineDolphinModelConfig = OfflineDolphinModelConfig(),
    var teleSpeech: String = "",
    var numThreads: Int = 1,
    var debug: Boolean = false,
    var provider: String = "cpu",
    var modelType: String = "",
    var tokens: String = "",
    var modelingUnit: String = "",
    var bpeVocab: String = "",
)

/**
 * 离线识别器配置
 */
data class OfflineRecognizerConfig(
    var featConfig: FeatureConfig = FeatureConfig(),
    var modelConfig: OfflineModelConfig = OfflineModelConfig(),
    // var lmConfig: OfflineLMConfig(), // TODO(fangjun): enable it
    var hr: HomophoneReplacerConfig = HomophoneReplacerConfig(),
    var decodingMethod: String = "greedy_search",
    var maxActivePaths: Int = 4,
    var hotwordsFile: String = "",
    var hotwordsScore: Float = 1.5f,
    var ruleFsts: String = "",
    var ruleFars: String = "",
    var blankPenalty: Float = 0.0f,
)

/**
 * 离线语音识别器
 */
class OfflineRecognizer(
    assetManager: AssetManager? = null,
    config: OfflineRecognizerConfig,
) {
    private var ptr: Long

    init {
        ptr = if (assetManager != null) {
            newFromAsset(assetManager, config)
        } else {
            newFromFile(config)
        }
    }

    protected fun finalize() {
        if (ptr != 0L) {
            delete(ptr)
            ptr = 0
        }
    }

    fun release() = finalize()

    fun createStream(): OfflineStream {
        val p = createStream(ptr)
        return OfflineStream(p)
    }

    fun getResult(stream: OfflineStream): OfflineRecognizerResult {
        val objArray = getResult(stream.ptr)

        val text = objArray[0] as String
        val tokens = objArray[1] as Array<String>
        val timestamps = objArray[2] as FloatArray
        val lang = objArray[3] as String
        val emotion = objArray[4] as String
        val event = objArray[5] as String
        return OfflineRecognizerResult(
            text = text,
            tokens = tokens,
            timestamps = timestamps,
            lang = lang,
            emotion = emotion,
            event = event
        )
    }

    fun decode(stream: OfflineStream) = decode(ptr, stream.ptr)

    private external fun delete(ptr: Long)

    private external fun createStream(ptr: Long): Long

    private external fun newFromAsset(
        assetManager: AssetManager,
        config: OfflineRecognizerConfig,
    ): Long

    private external fun newFromFile(
        config: OfflineRecognizerConfig,
    ): Long

    private external fun decode(ptr: Long, streamPtr: Long)

    private external fun getResult(streamPtr: Long): Array<Any>

    companion object {
        // Library is loaded in NativeLibraryLoader
    }
}

/*
Please see
https://k2-fsa.github.io/sherpa/onnx/pretrained_models/index.html
for a list of pre-trained models.

We only add a few here. Please change the following code
to add your own. (It should be straightforward to add a new model
by following the code)

@param type

0 - csukuangfj/sherpa-onnx-paraformer-zh-2023-09-14 (Chinese)
    https://k2-fsa.github.io/sherpa/onnx/pretrained_models/offline-paraformer/paraformer-models.html#csukuangfj-sherpa-onnx-paraformer-zh-2023-09-14-chinese
    int8

1 - icefall-asr-multidataset-pruned_transducer_stateless7-2023-05-04 (English)
    https://k2-fsa.github.io/sherpa/onnx/pretrained_models/offline-transducer/zipformer-transducer-models.html#icefall-asr-multidataset-pruned-transducer-stateless7-2023-05-04-english
    encoder int8, decoder/joiner float32

2 - sherpa-onnx-whisper-tiny.en
    https://k2-fsa.github.io/sherpa/onnx/pretrained_models/whisper/tiny.en.html#tiny-en
    encoder int8, decoder int8

3 - sherpa-onnx-whisper-base.en
    https://k2-fsa.github.io/sherpa/onnx/pretrained_models/whisper/tiny.en.html#tiny-en
    encoder int8, decoder int8

4 - pkufool/icefall-asr-zipformer-wenetspeech-20230615 (Chinese)
    https://k2-fsa.github.io/sherpa/onnx/pretrained_models/offline-transducer/zipformer-transducer-models.html#pkufool-icefall-asr-zipformer-wenetspeech-20230615-chinese
    encoder/joiner int8, decoder fp32

 */
fun getOfflineModelConfig(type: Int): OfflineModelConfig? {
    when (type) {
        0 -> {
            val modelDir = "sherpa-onnx-paraformer-zh-2023-09-14"
            return OfflineModelConfig(
                paraformer = OfflineParaformerModelConfig(
                    model = "$modelDir/model.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "paraformer",
            )
        }

        1 -> {
            val modelDir = "icefall-asr-multidataset-pruned_transducer_stateless7-2023-05-04"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder-epoch-30-avg-4.int8.onnx",
                    decoder = "$modelDir/decoder-epoch-30-avg-4.onnx",
                    joiner = "$modelDir/joiner-epoch-30-avg-4.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }

        2 -> {
            val modelDir = "sherpa-onnx-whisper-tiny.en"
            return OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = "$modelDir/tiny.en-encoder.int8.onnx",
                    decoder = "$modelDir/tiny.en-decoder.int8.onnx",
                ),
                tokens = "$modelDir/tiny.en-tokens.txt",
                modelType = "whisper",
            )
        }

        3 -> {
            val modelDir = "sherpa-onnx-whisper-base.en"
            return OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = "$modelDir/base.en-encoder.int8.onnx",
                    decoder = "$modelDir/base.en-decoder.int8.onnx",
                ),
                tokens = "$modelDir/base.en-tokens.txt",
                modelType = "whisper",
            )
        }


        4 -> {
            val modelDir = "icefall-asr-zipformer-wenetspeech-20230615"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder-epoch-12-avg-4.int8.onnx",
                    decoder = "$modelDir/decoder-epoch-12-avg-4.onnx",
                    joiner = "$modelDir/joiner-epoch-12-avg-4.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }

        5 -> {
            val modelDir = "sherpa-onnx-zipformer-multi-zh-hans-2023-9-2"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder-epoch-20-avg-1.int8.onnx",
                    decoder = "$modelDir/decoder-epoch-20-avg-1.onnx",
                    joiner = "$modelDir/joiner-epoch-20-avg-1.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }

        6 -> {
            val modelDir = "sherpa-onnx-nemo-ctc-en-citrinet-512"
            return OfflineModelConfig(
                nemo = OfflineNemoEncDecCtcModelConfig(
                    model = "$modelDir/model.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
            )
        }

        7 -> {
            val modelDir = "sherpa-onnx-nemo-fast-conformer-ctc-be-de-en-es-fr-hr-it-pl-ru-uk-20k"
            return OfflineModelConfig(
                nemo = OfflineNemoEncDecCtcModelConfig(
                    model = "$modelDir/model.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
            )
        }

        8 -> {
            val modelDir = "sherpa-onnx-nemo-fast-conformer-ctc-en-24500"
            return OfflineModelConfig(
                nemo = OfflineNemoEncDecCtcModelConfig(
                    model = "$modelDir/model.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
            )
        }

        9 -> {
            val modelDir = "sherpa-onnx-nemo-fast-conformer-ctc-en-de-es-fr-14288"
            return OfflineModelConfig(
                nemo = OfflineNemoEncDecCtcModelConfig(
                    model = "$modelDir/model.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
            )
        }

        10 -> {
            val modelDir = "sherpa-onnx-nemo-fast-conformer-ctc-es-1424"
            return OfflineModelConfig(
                nemo = OfflineNemoEncDecCtcModelConfig(
                    model = "$modelDir/model.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
            )
        }

        11 -> {
            val modelDir = "sherpa-onnx-telespeech-ctc-int8-zh-2024-06-04"
            return OfflineModelConfig(
                teleSpeech = "$modelDir/model.int8.onnx",
                tokens = "$modelDir/tokens.txt",
                modelType = "telespeech_ctc",
            )
        }

        12 -> {
            val modelDir = "sherpa-onnx-zipformer-thai-2024-06-20"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder-epoch-12-avg-5.int8.onnx",
                    decoder = "$modelDir/decoder-epoch-12-avg-5.onnx",
                    joiner = "$modelDir/joiner-epoch-12-avg-5.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }

        13 -> {
            val modelDir = "sherpa-onnx-zipformer-korean-2024-06-24"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder-epoch-99-avg-1.int8.onnx",
                    decoder = "$modelDir/decoder-epoch-99-avg-1.onnx",
                    joiner = "$modelDir/joiner-epoch-99-avg-1.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }

        14 -> {
            val modelDir = "sherpa-onnx-paraformer-zh-small-2024-03-09"
            return OfflineModelConfig(
                paraformer = OfflineParaformerModelConfig(
                    model = "$modelDir/model.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "paraformer",
            )
        }

        15 -> {
            val modelDir = "sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17"
            return OfflineModelConfig(
                senseVoice = OfflineSenseVoiceModelConfig(
                    model = "$modelDir/model.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
            )
        }

        16 -> {
            val modelDir = "sherpa-onnx-zipformer-ja-reazonspeech-2024-08-01"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder-epoch-99-avg-1.int8.onnx",
                    decoder = "$modelDir/decoder-epoch-99-avg-1.onnx",
                    joiner = "$modelDir/joiner-epoch-99-avg-1.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }

        17 -> {
            val modelDir = "sherpa-onnx-zipformer-ru-2024-09-18"
            return OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = "$modelDir/encoder.int8.onnx",
                    decoder = "$modelDir/decoder.onnx",
                    joiner = "$modelDir/joiner.int8.onnx",
                ),
                tokens = "$modelDir/tokens.txt",
                modelType = "transducer",
            )
        }
    }
    return null
}

/**
 * 使用Sherpa-ONNX实现的语音识别器
 */
@Singleton
class SherpaRecognizer @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechRecognizer {

    private var offlineRecognizer: OfflineRecognizer? = null
    private var isInitializedFlag = false
    private var isListeningFlag = false
    
    private val recognitionChannel = Channel<RecognitionResult>(Channel.UNLIMITED)
    
    // 音频处理相关参数
    private val sampleRateInHz = 16000
    private val featureDim = 80
    private var samplesBuffer = arrayListOf<FloatArray>()
    
    // 语音活动检测相关参数
    private var silenceCounter = 0
    private var speechCounter = 0
    private val silenceThreshold = 0.002f
    private val silenceFrames = 5 // 连续静音帧数，约0.5秒
    private val minSpeechFrames = 3 // 最少需要有0.3秒的语音才进行识别
    private var hasSpeech = false // 标记是否检测到有效语音
    private var startFrame = 0 // 记录当前语音片段的起始帧
    
    companion object {
        private const val TAG = "SherpaRecognizer"
        private const val MODEL_TYPE = 14 // 使用中文小型Paraformer模型
        private const val MODEL_DIR = "sherpa-onnx-paraformer-zh-small-2024-03-09"
        
        // 静态初始化块，确保库在类加载时就被加载
        init {
            try {
                System.loadLibrary("onnxruntime")
                System.loadLibrary("onnxruntime4j_jni")
                System.loadLibrary("sherpa-onnx-jni")
                Timber.d("Sherpa-ONNX本地库加载成功")
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "加载本地库失败")
            }
        }
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            if (isInitializedFlag) {
                return Result.success(Unit)
            }
            
            Timber.d("初始化Sherpa-ONNX语音识别引擎")
            
            // 创建配置
            val config = createRecognizerConfig()
            
            try {
                // 初始化识别器
                offlineRecognizer = OfflineRecognizer(
                    assetManager = context.assets,
                    config = config
                )
                
                isInitializedFlag = true
                Timber.d("Sherpa-ONNX初始化成功")
                Result.success(Unit)
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "Sherpa-ONNX本地库链接失败: ${e.message}")
                Result.failure(e)
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Sherpa-ONNX初始化失败")
            Result.failure(e)
        }
    }
    
    private fun createRecognizerConfig(): OfflineRecognizerConfig {
        val modelConfig = OfflineModelConfig(
            paraformer = OfflineParaformerModelConfig(
                model = "$MODEL_DIR/model.int8.onnx"
            ),
            tokens = "$MODEL_DIR/tokens.txt",
            modelType = "paraformer"
        )
        
        val featConfig = FeatureConfig(
            sampleRate = sampleRateInHz,
            featureDim = featureDim
        )
        
        return OfflineRecognizerConfig(
            featConfig = featConfig,
            modelConfig = modelConfig
        )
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
            
            // 重置状态和缓冲区
            resetState()
            
            isListeningFlag = true
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "启动语音识别失败")
            Result.failure(e)
        }
    }
    
    private fun resetState() {
        samplesBuffer.clear()
        silenceCounter = 0
        speechCounter = 0
        hasSpeech = false
        startFrame = 0
    }
    
    /**
     * 处理音频样本
     * 该方法需要在外部被调用，例如从AudioRecord中读取数据后调用
     */
    fun processAudioSamples(samples: FloatArray) {
        if (!isListeningFlag) return
        
        samplesBuffer.add(samples)
        
        // 检测是否为静音
        var energy = 0.0f
        for (sample in samples) {
            energy += sample * sample
        }
        energy /= samples.size
        
        if (energy < silenceThreshold) {
            silenceCounter++
            // 如果已经检测到语音，并且静音足够长，则进行识别
            if (hasSpeech && silenceCounter >= silenceFrames && speechCounter >= minSpeechFrames) {
                Timber.d("检测到语音结束，开始识别。语音帧数: $speechCounter, 静音帧数: $silenceCounter")
                
                // 计算当前语音片段的结束帧
                val endFrame = samplesBuffer.size
                
                // 提取当前语音片段进行识别
                recognizeAudioSegment(startFrame, endFrame)
                
                // 保留最后0.5秒的数据，其他的都可以清除
                val framesToKeep = 5.coerceAtMost(samplesBuffer.size)
                if (framesToKeep > 0) {
                    samplesBuffer = ArrayList(samplesBuffer.takeLast(framesToKeep))
                } else {
                    samplesBuffer.clear()
                }
                
                // 重置计数器和标记
                silenceCounter = 0
                speechCounter = 0
                hasSpeech = false
                startFrame = 0
            }
        } else {
            // 检测到语音
            if (!hasSpeech) {
                // 记录新语音片段的起始位置
                startFrame = maxOf(0, samplesBuffer.size - 5) // 包含语音开始前的0.5秒
                Timber.d("检测到语音，起始帧: $startFrame, 能量: $energy")
            }
            silenceCounter = 0
            speechCounter++
            if (speechCounter >= 2) { // 至少需要0.2秒才认为是有效语音
                hasSpeech = true
            }
        }
    }
    
    private fun recognizeAudioSegment(startFrame: Int, endFrame: Int) {
        try {
            if (startFrame >= endFrame || startFrame < 0 || endFrame > samplesBuffer.size) {
                Timber.e("无效的帧范围: $startFrame 到 $endFrame (缓冲区大小: ${samplesBuffer.size})")
                return
            }

            // 计算指定范围内的总样本数
            var totalSamples = 0
            for (i in startFrame until endFrame) {
                totalSamples += samplesBuffer[i].size
            }

            if (totalSamples == 0) {
                Timber.e("没有样本可处理")
                return
            }

            // 创建样本数组并填充数据
            val samples = FloatArray(totalSamples)
            var currentIndex = 0

            for (i in startFrame until endFrame) {
                val currentFrame = samplesBuffer[i]
                System.arraycopy(currentFrame, 0, samples, currentIndex, currentFrame.size)
                currentIndex += currentFrame.size
            }

            Timber.d("处理 ${String.format("%.2f", totalSamples/sampleRateInHz.toFloat())} 秒的音频")

            // 创建流并进行识别
            offlineRecognizer?.let { recognizer ->
                val stream = recognizer.createStream()
                stream.acceptWaveform(samples, sampleRateInHz)
                recognizer.decode(stream)
                val result = recognizer.getResult(stream)
                stream.release()
                
                if (result.text.isNotBlank()) {
                    // 发送识别结果
                    val recognitionResult = RecognitionResult(
                        text = result.text,
                        confidence = 0.9f, // Sherpa-ONNX不直接提供置信度，使用默认值
                        isFinal = true
                    )
                    recognitionChannel.trySend(recognitionResult)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "识别音频段失败")
        }
    }

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (!isListeningFlag) {
                return Result.success(Unit)
            }
            
            Timber.d("停止语音识别")
            
            // 如果有未处理的语音，进行最后一次识别
            if (samplesBuffer.isNotEmpty() && hasSpeech && speechCounter >= minSpeechFrames) {
                Timber.d("录音结束时进行最后一次识别。语音帧数: $speechCounter")
                recognizeAudioSegment(startFrame, samplesBuffer.size)
            }
            
            resetState()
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
            resetState()
            offlineRecognizer?.release()
            offlineRecognizer = null
            isInitializedFlag = false
            isListeningFlag = false
            recognitionChannel.close()
            Timber.d("Sherpa-ONNX资源已释放")
        } catch (e: Exception) {
            Timber.e(e, "释放Sherpa-ONNX资源失败")
        }
    }
} 