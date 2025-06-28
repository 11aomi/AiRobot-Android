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
    private val audioBuffer = ArrayList<FloatArray>()
    private val minSamplesForRecognition = 2400 // 调整为0.15秒的音频(16000 * 0.15 = 2400)
    
    // 音频能量阈值，用于过滤噪音
    private val energyThreshold = 0.002f // 调整能量阈值，平衡灵敏度和稳定性
    private val nonZeroRatioThreshold = 0.1f // 调整非零比例阈值
    
    // 过滤常见的误识别结果
    private val ignoredResults = setOf(
        "嗯", "啊", "哦", "呃", "额"
    )
    
    // 最小有效文本长度
    private val minTextLength = 1
    
    // 上一次识别结果，用于避免重复
    private var lastRecognizedText = ""
    
    // 防止空输入
    private val minNonZeroSamples = 320 // 确保至少有320个非零样本

    companion object {
        private const val TAG = "SherpaRecognizer"
        private const val MODEL_DIR = "sherpa-onnx-paraformer-zh-small-2024-03-09"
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
                // 使用getFeatureConfig获取特征配置
                val featConfig = com.k2fsa.sherpa.onnx.getFeatureConfig(
                    sampleRate = sampleRateInHz, 
                    featureDim = featureDim
                ).apply {
                    dither = 0.0f // 不使用抖动
                }
                
                // 检查模型文件是否存在
                val modelFile = "$MODEL_DIR/model.int8.onnx"
                val tokensFile = "$MODEL_DIR/tokens.txt"
                
                try {
                    context.assets.open(modelFile).close()
                    context.assets.open(tokensFile).close()
                    Timber.d("模型文件检查通过: $modelFile, $tokensFile")
                } catch (e: Exception) {
                    Timber.e(e, "模型文件不存在或无法访问")
                    return Result.failure(Exception("语音识别模型未找到，请检查assets目录: ${e.message}", e))
                }
                
                // 创建自定义模型配置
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
                audioBuffer.clear()
                lastRecognizedText = ""
                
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

    override suspend fun startListening(): Result<Unit> {
        return try {
            if (!isInitializedFlag) {
                return Result.failure(Exception("语音识别未初始化"))
            }
            
            if (isListeningFlag) {
                return Result.success(Unit)
            }
            
            // 清空缓冲区
            audioBuffer.clear()
            lastRecognizedText = ""
            
            Timber.d("开始语音识别")
            isListeningFlag = true
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "启动语音识别失败")
            Result.failure(e)
        }
    }
    
    /**
     * 处理音频样本
     * 该方法需要在外部被调用，例如从AudioRecord中读取数据后调用
     */
    fun processAudioSamples(samples: FloatArray): String? {
        if (!isListeningFlag || offlineRecognizer == null) return null
        
        try {
            // 首先检查当前样本是否有足够的能量
            val currentEnergy = calculateEnergy(samples)
            if (currentEnergy < energyThreshold * 0.2) { // 预检测阈值
                // 当前样本能量太低，可能是静音，直接跳过处理
                return null
            }
            
            // 将样本添加到缓冲区
            audioBuffer.add(samples)
            
            // 计算当前缓冲区中的样本总数
            var totalSamples = 0
            for (sampleArray in audioBuffer) {
                totalSamples += sampleArray.size
            }
            
            // 如果样本数量不足，则继续收集
            if (totalSamples < minSamplesForRecognition) {
                return null
            }
            
            // 合并样本
            val mergedSamples = FloatArray(totalSamples)
            var offset = 0
            for (sampleArray in audioBuffer) {
                System.arraycopy(sampleArray, 0, mergedSamples, offset, sampleArray.size)
                offset += sampleArray.size
            }
            
            // 检查样本是否有效
            val validationResult = validateSamples(mergedSamples)
            if (!validationResult.isValid) {
                Timber.d("音频样本验证失败: ${validationResult.reason}")
                // 保留最后一个样本以保持连续性
                if (audioBuffer.size > 1) {
                    val lastSample = audioBuffer.last()
                    audioBuffer.clear()
                    audioBuffer.add(lastSample)
                }
                return null
            }
            
            Timber.d("处理 ${String.format("%.2f", totalSamples/sampleRateInHz.toFloat())} 秒的音频")
            
            // 使用Sherpa-ONNX进行识别
            val stream = offlineRecognizer!!.createStream()
            
            try {
                // 将音频样本送入流中
                stream.acceptWaveform(mergedSamples, sampleRateInHz)
                // 执行解码
                offlineRecognizer!!.decode(stream)
                // 获取结果
                val result = offlineRecognizer!!.getResult(stream)
                
                var text = result.text.trim()
                
                // 处理完后清空缓冲区，但保留最后一个样本以保持连续性
                if (audioBuffer.size > 1) {
                    val lastSample = audioBuffer.last()
                    audioBuffer.clear()
                    audioBuffer.add(lastSample)
                }
                
                // 过滤空白结果
                if (text.isBlank()) {
                    return null
                }
                
                // 只过滤极少数无意义短语和完全相同的重复结果
                if (ignoredResults.contains(text) || text == lastRecognizedText) {
                    return null
                }
                
                // 记录当前识别结果，避免重复
                lastRecognizedText = text
                
                Timber.d("识别结果: $text")
                // 发送识别结果
                val recognitionResult = RecognitionResult(
                    text = text,
                    confidence = 0.9f, // Sherpa-ONNX不直接提供置信度，使用默认值
                    isFinal = true
                )
                recognitionChannel.trySend(recognitionResult)
                return text
            } catch (e: Exception) {
                Timber.e(e, "Sherpa-ONNX识别异常: ${e.message}")
                // 保留最后一个样本以保持连续性
                if (audioBuffer.size > 1) {
                    val lastSample = audioBuffer.last()
                    audioBuffer.clear()
                    audioBuffer.add(lastSample)
                }
                return null
            } finally {
                // 确保释放资源
                stream.release()
            }
        } catch (e: Exception) {
            Timber.e(e, "调用Sherpa-ONNX识别器失败: ${e.message}")
            e.printStackTrace()
            
            // 发生异常时清空缓冲区
            audioBuffer.clear()
            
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
     * 验证音频样本是否有效
     */
    private fun validateSamples(samples: FloatArray): ValidationResult {
        if (samples.isEmpty()) {
            return ValidationResult(false, "样本为空")
        }
        
        // 检查是否全是0或接近0的值
        var nonZeroCount = 0
        var sum = 0.0f
        var maxAbs = 0.0f
        
        for (sample in samples) {
            val abs = Math.abs(sample)
            sum += abs
            if (abs > maxAbs) maxAbs = abs
            if (abs > 0.002f) { // 非零判断阈值
                nonZeroCount++
            }
        }
        
        // 如果非零值太少，或者平均能量太低，认为是无效样本
        val avgEnergy = sum / samples.size
        val nonZeroRatio = nonZeroCount.toFloat() / samples.size
        
        if (nonZeroCount < minNonZeroSamples) {
            return ValidationResult(false, "非零样本数量不足: $nonZeroCount < $minNonZeroSamples")
        }
        
        if (avgEnergy < energyThreshold) {
            return ValidationResult(false, "平均能量过低: $avgEnergy < $energyThreshold")
        }
        
        if (nonZeroRatio < nonZeroRatioThreshold) {
            return ValidationResult(false, "非零比例过低: $nonZeroRatio < $nonZeroRatioThreshold")
        }
        
        if (maxAbs < 0.01f) {
            return ValidationResult(false, "最大振幅过低: $maxAbs < 0.01")
        }
        
        return ValidationResult(true, "")
    }
    
    /**
     * 验证结果
     */
    private data class ValidationResult(
        val isValid: Boolean,
        val reason: String
    )

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (!isListeningFlag) {
                return Result.success(Unit)
            }
            
            // 清空缓冲区
            audioBuffer.clear()
            lastRecognizedText = ""
            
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
            audioBuffer.clear()
            lastRecognizedText = ""
            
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