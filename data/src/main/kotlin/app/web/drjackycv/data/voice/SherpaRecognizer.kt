package app.web.drjackycv.data.voice

import android.content.Context
import android.util.Log
import app.web.drjackycv.domain.voice.RecognitionResult
import app.web.drjackycv.domain.voice.SpeechRecognizer
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineParaformerModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizerResult
import com.k2fsa.sherpa.onnx.OfflineStream
import com.k2fsa.sherpa.onnx.getFeatureConfig
import com.k2fsa.sherpa.onnx.NativeLibraryLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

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
    
    // 缓存音频样本，确保有足够的数据进行识别
    private var samplesBuffer = ArrayList<FloatArray>()
    
    // Paraformer模型相关参数
    private val windowSize = 7  // lfr_m
    private val windowShift = 6  // lfr_n
    
    // 静音检测相关参数
    private val silenceThreshold = 0.001f // 降低静音阈值，使其更敏感0.002f-0.001f
    private val silenceFrames = 5 // 连续静音帧数，约0.5秒
    private val minSpeechFrames = 3 // 最少需要有0.3秒的语音才进行识别
    private var hasSpeech = false // 标记是否检测到有效语音
    private var silenceCounter = 0 // 连续静音帧计数
    private var speechCounter = 0 // 连续语音帧计数
    private var startFrame = 0 // 记录当前语音片段的起始帧
    private var forceRecognition = false // 用于强制触发识别
    
    // VAD相关参数
    private val vadEnergyThreshold = 0.001f // VAD能量阈值，超过此值视为有语音0.002f-0.001f
    private val minVadFrames = 2 // 最少需要检测到连续的VAD帧数才启动识别
    private var vadFramesCounter = 0 // 连续VAD帧计数
    private val maxSilenceFramesBeforeReset = 20 // 最大静音帧数，超过此值重置VAD状态
    
    // 上一次识别结果，用于避免重复
    private var lastText = ""
    private var idx = 0
    
    // CMVN参数
    private var negMean: FloatArray? = null
    private var invStd: FloatArray? = null

    companion object {
        private const val TAG = "SherpaRecognizer"
        private const val MODEL_DIR = "sherpa-onnx-paraformer-zh-2023-09-14" // 使用小模型
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            // 如果已经成功初始化，直接返回成功
            if (isInitializedFlag && offlineRecognizer != null) {
                Timber.d("Sherpa-ONNX已经初始化，跳过重复初始化")
                return Result.success(Unit)
            }
            
            // 如果之前尝试过初始化但失败了，需要先释放旧资源
            if (offlineRecognizer != null) {
                Timber.d("检测到之前的初始化未完全成功，先释放资源")
                try {
                    offlineRecognizer?.release()
                    offlineRecognizer = null
                } catch (e: Exception) {
                    Timber.e(e, "释放旧资源失败: ${e.message}")
                }
            }
            
            Timber.d("初始化Sherpa-ONNX语音识别引擎")
            
            try {
                // 加载本地库
                try {
                    NativeLibraryLoader.loadLibraries()
                    Timber.d("成功加载Sherpa-ONNX本地库")
                } catch (e: Exception) {
                    Timber.e(e, "加载Sherpa-ONNX本地库失败: ${e.message}")
                    return Result.failure(Exception("加载语音识别库失败: ${e.message}", e))
                }
                
                // 检查模型文件是否存在
                val modelFile = "$MODEL_DIR/model.int8.onnx"
                val tokensFile = "$MODEL_DIR/tokens.txt"
                val mvnFile = "$MODEL_DIR/am.mvn"
                
                try {
                    context.assets.open(modelFile).close()
                    context.assets.open(tokensFile).close()
                    context.assets.open(mvnFile).close()
                    Timber.d("模型文件检查通过: $modelFile, $tokensFile, $mvnFile")
                } catch (e: Exception) {
                    Timber.e(e, "模型文件不存在或无法访问")
                    return Result.failure(Exception("语音识别模型未找到，请检查assets目录: ${e.message}", e))
                }
                
                // 加载CMVN参数
                loadCmvn(mvnFile)
                
                // 创建特征配置（使用与test-paraformer-onnx.py相同的方式）
                val featConfig = getFeatureConfig(sampleRate = sampleRateInHz, featureDim = featureDim).apply {
                    dither = 0.0f // 不使用抖动，与test-paraformer-onnx.py一致
                }
                
                // 创建模型配置
                val modelConfig = OfflineModelConfig().apply {
                    // 使用Paraformer模型
                    paraformer = OfflineParaformerModelConfig().apply {
                        model = modelFile
                    }
                    tokens = tokensFile
                    modelType = "paraformer"
                    provider = "cpu" // 使用CPU运行模型
                    numThreads = 2 // 使用2个线程
                }
                
                // 创建识别器配置
                val config = OfflineRecognizerConfig().apply {
                    this.featConfig = featConfig
                    this.modelConfig = modelConfig
                    this.decodingMethod = "greedy_search" // 使用贪婪搜索解码
                }
                
                // 初始化识别器
                offlineRecognizer = OfflineRecognizer(
                    assetManager = context.assets,
                    config = config
                )
                
                // 清空缓冲区
                samplesBuffer.clear()
                lastText = ""
                idx = 0
                
                // 重置语音检测相关变量
                resetDetectionState()
                
                isInitializedFlag = true
                Timber.d("Sherpa-ONNX初始化成功")
                Result.success(Unit)
            } catch (e: Exception) {
                Timber.e(e, "Sherpa-ONNX初始化失败: ${e.message}")
                e.printStackTrace()
                
                // 确保失败时清理资源
                try {
                    offlineRecognizer?.release()
                } catch (ex: Exception) {
                    Timber.e(ex, "清理失败的初始化资源时出错")
                }
                offlineRecognizer = null
                isInitializedFlag = false
                
                Result.failure(e)
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Sherpa-ONNX初始化失败: ${e.message}")
            e.printStackTrace()
            isInitializedFlag = false
            Result.failure(e)
        }
    }

    /**
     * 加载CMVN参数，与test-paraformer-onnx.py中的load_cmvn函数对应
     */
    private fun loadCmvn(mvnFile: String) {
        try {
            var negMeanLoaded: FloatArray? = null
            var invStdLoaded: FloatArray? = null
            
            context.assets.open(mvnFile).bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    if (!line.startsWith("<LearnRateCoef>")) {
                        return@forEachLine
                    }
                    
                    val values = line.split(" ").drop(3).dropLast(1)
                    val floatValues = values.map { it.toFloat() }.toFloatArray()
                    
                    if (negMeanLoaded == null) {
                        negMeanLoaded = floatValues
                    } else {
                        invStdLoaded = floatValues
                    }
                }
            }
            
            negMean = negMeanLoaded
            invStd = invStdLoaded
            
            Timber.d("CMVN参数加载成功，negMean大小: ${negMean?.size}, invStd大小: ${invStd?.size}")
        } catch (e: Exception) {
            Timber.e(e, "加载CMVN参数失败: ${e.message}")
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
            
            // 清空缓冲区
            samplesBuffer.clear()
            lastText = ""
            idx = 0
            
            // 重置语音检测相关变量
            resetDetectionState()
            
            Timber.d("开始语音识别")
            isListeningFlag = true
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "启动语音识别失败")
            Result.failure(e)
        }
    }
    
    /**
     * 重置语音检测相关状态
     */
    private fun resetDetectionState() {
        silenceCounter = 0
        speechCounter = 0
        hasSpeech = false
        startFrame = 0
        forceRecognition = false
        vadFramesCounter = 0
    }
    
    /**
     * 处理音频样本
     * 该方法需要在外部被调用，例如从AudioRecord中读取数据后调用
     */
    override fun processAudioSamples(samples: FloatArray): String? {
        if (!isListeningFlag || offlineRecognizer == null) return null
        
        try {
            // 计算当前样本的能量
            val energy = calculateEnergy(samples)
            
            // VAD：判断是否有语音活动
            val hasVoiceActivity = checkVoiceActivity(energy)
            
            // 只有检测到语音活动时才添加样本到缓冲区并进行后续处理
            if (hasVoiceActivity) {
                // 添加样本到缓冲区
                samplesBuffer.add(samples)
                
                // 每10帧（约1秒）记录一次日志
                if (samplesBuffer.size % 10 == 0) {
                    Timber.d("Frame: ${samplesBuffer.size}, Energy: $energy, Speech: $hasSpeech, SilenceCounter: $silenceCounter, SpeechCounter: $speechCounter")
                }
                
                // 静音检测逻辑
                return processVoiceDetection(energy)
            } else {
                // 如果没有检测到语音活动，但已经开始收集语音了，
                // 需要继续累计静音帧，以便正确结束语音段
                if (hasSpeech) {
                    samplesBuffer.add(samples)
                    return processVoiceDetection(energy)
                }
                
                // 长时间没有语音活动，重置检测状态
                if (silenceCounter > maxSilenceFramesBeforeReset && hasSpeech) {
                    Timber.d("长时间没有语音活动，重置检测状态")
                    resetDetectionState()
                }
            }
            
            return null
        } catch (e: Exception) {
            Timber.e(e, "处理音频样本异常: ${e.message}")
            e.printStackTrace()
            return null
        }
    }
    
    /**
     * 计算音频样本的能量
     */
    private fun calculateEnergy(samples: FloatArray): Float {
        if (samples.isEmpty()) return 0f
        
        var sum = 0.0f
        for (sample in samples) {
            sum += sample * sample
        }
        return sum / samples.size
    }
    
    /**
     * 检查是否有语音活动 (VAD)
     */
    private fun checkVoiceActivity(energy: Float): Boolean {
        // 简单的VAD：基于能量阈值判断
        val hasActivity = energy > vadEnergyThreshold
        
        if (hasActivity) {
            vadFramesCounter++
            // 只有连续检测到minVadFrames帧以上的语音才认为有语音活动
            if (vadFramesCounter >= minVadFrames) {
                return true
            }
        } else {
            // 重置VAD帧计数
            if (vadFramesCounter > 0) {
                vadFramesCounter--
            }
        }
        
        return false
    }
    
    /**
     * 处理语音检测逻辑
     */
    private fun processVoiceDetection(energy: Float): String? {
        // 静音检测逻辑
        if (energy < silenceThreshold) {
            silenceCounter++
            // 如果已经检测到语音，并且静音足够长，则进行识别
            if (hasSpeech && (silenceCounter >= silenceFrames || forceRecognition) && speechCounter >= minSpeechFrames) {
                Timber.i("检测到语音结束，进行识别。语音帧数: $speechCounter, 静音帧数: $silenceCounter")
                
                // 计算当前语音片段的结束帧
                val endFrame = samplesBuffer.size
                
                // 提取当前语音片段进行识别
                val text = runRecognition(startFrame, endFrame)
                
                if (text.isNotBlank()) {
                    lastText = text
                    
                    // 发送识别结果
                    val recognitionResult = RecognitionResult(
                        text = text,
                        confidence = 0.9f, // Sherpa-ONNX不直接提供置信度，使用默认值
                        isFinal = true
                    )
                    recognitionChannel.trySend(recognitionResult)
                    
                    idx += 1
                    
                    // 返回识别结果
                    Timber.d("识别结果: $text")
                }
                
                // 保留最后0.5秒的数据，其他的都可以清除
                val bufferSize = samplesBuffer.size
                val framesToKeep = (sampleRateInHz / bufferSize / 2).coerceAtMost(samplesBuffer.size)
                if (framesToKeep > 0) {
                    samplesBuffer = ArrayList(samplesBuffer.takeLast(framesToKeep))
                } else {
                    samplesBuffer.clear()
                }
                
                // 重置计数器和标记
                resetDetectionState()
                
                Timber.i("识别完成，缓冲区大小: ${samplesBuffer.size}")
                
                return text
            }
        } else {
            // 检测到语音
            if (!hasSpeech) {
                // 记录新语音片段的起始位置
                startFrame = maxOf(0, samplesBuffer.size - 5) // 包含语音开始前的0.5秒
                Timber.i("检测到语音，起始帧: $startFrame, 能量: $energy")
            }
            silenceCounter = 0
            speechCounter++
            if (speechCounter >= 2) { // 至少需要0.2秒才认为是有效语音
                hasSpeech = true
            }
        }
        
        return null
    }
    
    /**
     * 运行语音识别
     * 根据test-paraformer-onnx.py中的处理方式进行音频特征提取和识别
     */
    private fun runRecognition(startFrame: Int, endFrame: Int): String {
        if (startFrame >= endFrame || startFrame < 0 || endFrame > samplesBuffer.size) {
            Timber.e("无效的帧范围: $startFrame 到 $endFrame (缓冲区大小: ${samplesBuffer.size})")
            return ""
        }

        // 计算指定范围内的总样本数
        var totalSamples = 0
        for (i in startFrame until endFrame) {
            totalSamples += samplesBuffer[i].size
        }

        if (totalSamples == 0) {
            Timber.e("没有样本可处理")
            return ""
        }

        // 创建样本数组并填充数据
        val samples = FloatArray(totalSamples)
        var currentIndex = 0

        for (i in startFrame until endFrame) {
            val currentFrame = samplesBuffer[i]
            System.arraycopy(currentFrame, 0, samples, currentIndex, currentFrame.size)
            currentIndex += currentFrame.size
        }

        Timber.i("处理 ${String.format("%.2f", totalSamples/sampleRateInHz.toFloat())} 秒的音频")

        try {
            // 创建流并进行识别
            val stream = offlineRecognizer!!.createStream()
            
            // 按照test-paraformer-onnx.py中的方式处理音频
            // 注意：在Android中，我们直接使用OfflineStream的acceptWaveform方法
            // 它内部已经实现了test-paraformer-onnx.py中的特征提取过程
            stream.acceptWaveform(samples, sampleRateInHz)
            
            offlineRecognizer!!.decode(stream)
            val result = offlineRecognizer!!.getResult(stream)
            stream.release()

            return result.text
        } catch (e: Exception) {
            Timber.e(e, "语音识别处理失败: ${e.message}")
            e.printStackTrace()
            return ""
        }
    }

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (!isListeningFlag) {
                return Result.success(Unit)
            }
            
            // 如果有未处理的语音，进行最后一次识别
            if (samplesBuffer.isNotEmpty() && hasSpeech && speechCounter >= minSpeechFrames) {
                Timber.i("录音结束，进行最后一次识别。语音帧数: $speechCounter")
                val text = runRecognition(startFrame, samplesBuffer.size)
                if (text.isNotBlank()) {
                    // 发送识别结果
                    val recognitionResult = RecognitionResult(
                        text = text,
                        confidence = 0.9f,
                        isFinal = true
                    )
                    recognitionChannel.trySend(recognitionResult)
                }
            }
            
            // 清空缓冲区
            samplesBuffer.clear()
            lastText = ""
            
            // 重置语音检测相关变量
            resetDetectionState()
            
            Timber.d("停止语音识别")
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
            Timber.d("开始释放Sherpa-ONNX资源")
            
            // 确保不再接收新的音频
            isListeningFlag = false
            
            // 清空缓冲区
            samplesBuffer.clear()
            lastText = ""
            
            // 释放离线识别器
            try {
                if (offlineRecognizer != null) {
                    offlineRecognizer?.release()
                    offlineRecognizer = null
                    Timber.d("Sherpa-ONNX离线识别器已释放")
                }
            } catch (e: Exception) {
                Timber.e(e, "释放Sherpa-ONNX离线识别器失败: ${e.message}")
            }
            
            // 关闭通道
            try {
                if (!recognitionChannel.isClosedForSend && !recognitionChannel.isClosedForReceive) {
                    recognitionChannel.close()
                    Timber.d("识别结果通道已关闭")
                }
            } catch (e: Exception) {
                Timber.e(e, "关闭识别结果通道失败: ${e.message}")
            }
            
            // 重置初始化标志
            isInitializedFlag = false
            
            Timber.d("Sherpa-ONNX资源释放完成")
        } catch (e: Exception) {
            Timber.e(e, "释放Sherpa-ONNX资源时出错: ${e.message}")
            // 即使出错，也要重置标志
            isInitializedFlag = false
            offlineRecognizer = null
        }
    }
} 