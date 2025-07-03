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
    
    // 流式处理相关参数
    private val audioBuffer = ArrayList<FloatArray>()
    private val maxBufferSize = 160000 // 最大缓冲3秒音频 (16000 * 3)
    private val streamChunkSize = 3200 // 每次处理0.2秒音频 (16000 * 0.2)
    
    // VAD (Voice Activity Detection) 相关参数 - 进一步降低阈值
    private val vadEnergyThreshold = 0.0001f // VAD能量阈值（大幅降低）
    private val vadSilenceThreshold = 16000 // 静音检测：1秒 (16000 samples)
    private val vadMinSpeechDuration = 1600 // 最小语音持续时间：0.1秒（再次降低）
    
    // 流式识别状态
    private var isVoiceDetected = false // 是否检测到语音
    private var silenceSampleCount = 0 // 连续静音样本数
    private var speechSampleCount = 0 // 连续语音样本数
    private var currentStream: OfflineStream? = null // 当前识别流
    private var accumulatedText = "" // 累积的识别文本
    
    // 自适应阈值调整
    private var continuousSilenceCount = 0
    private val maxContinuousSilence = 30 // 连续30次静音后降低阈值
    private var adaptiveEnergyThreshold = vadEnergyThreshold
    
    // 过滤常见的误识别结果
    private val ignoredResults = setOf(
        "嗯", "啊", "哦", "呃", "额", ""
    )
    
    // 上一次识别结果，用于避免重复
    private var lastRecognizedText = ""

    companion object {
        private const val TAG = "SherpaRecognizer"
        private const val MODEL_DIR = "sherpa-onnx-paraformer-zh-small-2024-03-09"
        
        // 静态库可用性标志
        @JvmStatic
        private var isLibraryAvailable: Boolean? = null
        
        /**
         * 检查Sherpa-ONNX库是否可用
         * 这个方法会缓存结果，避免重复检查
         */
        @JvmStatic
        private fun checkLibraryAvailability(): Boolean {
            if (isLibraryAvailable != null) {
                return isLibraryAvailable!!
            }
            
            val cpuAbi = android.os.Build.SUPPORTED_ABIS[0]
            Timber.d("当前设备CPU架构: $cpuAbi")
            
            try {
                Timber.d("尝试加载Sherpa-ONNX库...")
                
                // 尝试加载核心库
                System.loadLibrary("onnxruntime")
                Timber.d("✅ onnxruntime库加载成功")
                
                // 尝试加载JNI桥接库（可选）
                try {
                    System.loadLibrary("onnxruntime4j_jni")
                    Timber.d("✅ onnxruntime4j_jni库加载成功")
                } catch (e: UnsatisfiedLinkError) {
                    Timber.w("⚠️ onnxruntime4j_jni库加载失败，但继续: ${e.message}")
                }
                
                // 尝试加载Sherpa-ONNX主库
                System.loadLibrary("sherpa-onnx-jni")
                Timber.d("✅ sherpa-onnx-jni库加载成功")
                
                // 验证类是否可用
                Class.forName("com.k2fsa.sherpa.onnx.OfflineRecognizer")
                Timber.d("✅ Sherpa-ONNX类验证成功")
                
                isLibraryAvailable = true
                Timber.i("🎉 Sherpa-ONNX库完全可用 (架构: $cpuAbi)")
                return true
                
            } catch (e: UnsatisfiedLinkError) {
                Timber.w("⚠️ Sherpa-ONNX库加载失败: ${e.message}")
                Timber.w("ℹ️ 这通常发生在模拟器或不支持的架构上 (当前架构: $cpuAbi)")
                isLibraryAvailable = false
                return false
            } catch (e: ClassNotFoundException) {
                Timber.w("⚠️ Sherpa-ONNX类验证失败: ${e.message}")
                isLibraryAvailable = false
                return false
            } catch (e: Exception) {
                Timber.e(e, "❌ 检查Sherpa-ONNX库可用性时发生未知异常")
                isLibraryAvailable = false
                return false
            }
        }
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            if (isInitializedFlag) {
                return Result.success(Unit)
            }
            
            // 首先检查Sherpa库是否可用
            if (!checkLibraryAvailability()) {
                Timber.w("⚠️ Sherpa-ONNX库不可用，跳过语音识别初始化")
                Timber.w("ℹ️ 这通常发生在模拟器或不支持的架构上")
                return Result.failure(Exception("Sherpa-ONNX库不可用，当前架构可能不支持"))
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
                
                // 创建自定义模型配置
                val modelConfig = OfflineModelConfig().apply {
                    // 使用Paraformer模型
                    paraformer = OfflineParaformerModelConfig().apply {
                        model = "$MODEL_DIR/model.int8.onnx"
                    }
                    tokens = "$MODEL_DIR/tokens.txt"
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
                Timber.d("✅ Sherpa-ONNX初始化成功")
                Result.success(Unit)
            } catch (e: Exception) {
                Timber.e(e, "❌ Sherpa-ONNX初始化失败: ${e.message}")
                e.printStackTrace()
                Result.failure(e)
            }
            
        } catch (e: Exception) {
            Timber.e(e, "❌ Sherpa-ONNX初始化失败: ${e.message}")
            e.printStackTrace()
            Result.failure(e)
        }
    }

    override suspend fun startListening(): Result<Unit> {
        return try {
            // 检查Sherpa库是否可用
            if (!checkLibraryAvailability()) {
                return Result.failure(Exception("Sherpa-ONNX库不可用，无法启动语音识别"))
            }
            
            if (!isInitializedFlag) {
                return Result.failure(Exception("语音识别未初始化"))
            }
            
            if (isListeningFlag) {
                return Result.success(Unit)
            }
            
            // 重置流式处理状态
            audioBuffer.clear()
            lastRecognizedText = ""
            accumulatedText = ""
            isVoiceDetected = false
            silenceSampleCount = 0
            speechSampleCount = 0
            currentStream?.release()
            currentStream = null
            
            // 重置自适应阈值
            continuousSilenceCount = 0
            adaptiveEnergyThreshold = vadEnergyThreshold
            
            Timber.d("🎤 开始流式语音识别")
            Timber.d("📊 VAD参数配置:")
            Timber.d("   - VAD能量阈值: ${String.format("%.6f", vadEnergyThreshold)}")
            Timber.d("   - 最小语音持续时长: $vadMinSpeechDuration 样本 (${vadMinSpeechDuration/sampleRateInHz.toFloat()}秒)")
            Timber.d("   - 静音检测阈值: $vadSilenceThreshold 样本 (${vadSilenceThreshold/sampleRateInHz.toFloat()}秒)")
            Timber.d("   - 采样率: $sampleRateInHz Hz")
            Timber.d("   - 最大缓冲区大小: $maxBufferSize 样本 (${maxBufferSize/sampleRateInHz.toFloat()}秒)")
            isListeningFlag = true
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "启动语音识别失败")
            Result.failure(e)
        }
    }
    
    /**
     * 流式处理音频样本，支持VAD和长时间识别
     */
    fun processAudioSamples(samples: FloatArray): String? {
        if (!isListeningFlag || offlineRecognizer == null) {
            Timber.w("processAudioSamples: 不处理音频 - isListening=$isListeningFlag, recognizer=${offlineRecognizer != null}")
            return null
        }
        
        try {
            // 详细的音频样本信息
            val maxAmp = samples.maxOfOrNull { kotlin.math.abs(it) } ?: 0f
            val nonZeroCount = samples.count { it != 0f }
            val avgValue = samples.average().toFloat()
            
            Timber.d("🎵 收到音频样本: 数量=${samples.size}, 非零=${nonZeroCount}, 最大振幅=${String.format("%.6f", maxAmp)}, 平均值=${String.format("%.6f", avgValue)}")
            
            // 检查音频样本是否有效
            if (samples.isEmpty()) {
                Timber.w("⚠️ 收到空音频样本")
                return null
            }
            
            if (maxAmp == 0f) {
                Timber.w("⚠️ 音频样本全为零值")
                return null
            }
            
            // 将新样本添加到缓冲区
            audioBuffer.add(samples)
            
            // 控制缓冲区大小，避免内存溢出
            var totalSamples = audioBuffer.sumOf { it.size }
            while (totalSamples > maxBufferSize && audioBuffer.isNotEmpty()) {
                val removedSamples = audioBuffer.removeAt(0)
                totalSamples -= removedSamples.size
                Timber.d("缓冲区溢出，移除最早的 ${removedSamples.size} 个样本")
            }
            
            // 计算当前样本的能量
            val currentEnergy = calculateEnergy(samples)
            val isSpeech = currentEnergy > adaptiveEnergyThreshold
            
            // 详细的能量分析日志
            Timber.d("🔊 能量分析: 当前能量=${String.format("%.6f", currentEnergy)}, 自适应阈值=${String.format("%.6f", adaptiveEnergyThreshold)}, 检测为语音=$isSpeech")
            if (adaptiveEnergyThreshold != vadEnergyThreshold) {
                Timber.d("📉 阈值已调整: 原始=${String.format("%.6f", vadEnergyThreshold)} -> 当前=${String.format("%.6f", adaptiveEnergyThreshold)}")
            }
            Timber.d("📊 VAD状态: isVoiceDetected=$isVoiceDetected, 语音样本数=$speechSampleCount, 静音样本数=$silenceSampleCount")
            Timber.d("📈 样本详情: 数量=${samples.size}, 非零=${samples.count { it != 0f }}, 最大振幅=${samples.maxOfOrNull { kotlin.math.abs(it) }?.let { String.format("%.6f", it) } ?: "0"}")
            
            // VAD 状态机处理
            if (isSpeech) {
                // 检测到语音
                val previousCount = speechSampleCount
                speechSampleCount += samples.size
                silenceSampleCount = 0
                continuousSilenceCount = 0 // 重置连续静音计数
                
                Timber.d("🎵 检测到语音！样本计数: $previousCount -> $speechSampleCount (+${samples.size}), 需要达到: $vadMinSpeechDuration")
                
                if (!isVoiceDetected) {
                    // 语音开始检测
                    if (speechSampleCount >= vadMinSpeechDuration) {
                        isVoiceDetected = true
                        silenceSampleCount = 0
                        speechSampleCount = 0
                        
                        // 创建新的识别流
                        currentStream?.release()
                        currentStream = offlineRecognizer!!.createStream()
                        accumulatedText = ""
                        
                        Timber.d("🎯 检测到语音开始！创建新的识别流")
                        
                        // 将缓冲区中的音频送入识别流
                        val mergedSamples = mergeBufferedSamples()
                        if (mergedSamples.isNotEmpty()) {
                            Timber.d("📤 向识别流发送缓冲区音频: ${mergedSamples.size} 个样本")
                            currentStream?.acceptWaveform(mergedSamples, sampleRateInHz)
                        } else {
                            Timber.w("⚠️ 缓冲区为空，无法发送音频到识别流")
                        }
                    } else {
                        val progressPercent = (speechSampleCount * 100 / vadMinSpeechDuration).coerceAtMost(100)
                        Timber.d("⏳ 语音样本积累中: $speechSampleCount / $vadMinSpeechDuration ($progressPercent%)")
                    }
                } else {
                    // 语音持续中，继续向识别流发送数据
                    Timber.d("🔄 向识别流发送持续语音: ${samples.size} 个样本")
                    currentStream?.acceptWaveform(samples, sampleRateInHz)
                    
                    // 定期获取部分识别结果（用于实时反馈）
                    if (speechSampleCount % streamChunkSize == 0) {
                        val partialResult = getPartialResult()
                        if (partialResult.isNotEmpty() && partialResult != accumulatedText) {
                            Timber.d("📝 部分识别结果: '$partialResult'")
                            accumulatedText = partialResult
                        }
                    }
                }
            } else {
                // 检测到静音
                Timber.d("🔇 检测到静音 - 当前能量(${String.format("%.6f", currentEnergy)}) <= 阈值(${String.format("%.6f", adaptiveEnergyThreshold)})")
                speechSampleCount = 0
                
                // 自适应阈值调整
                continuousSilenceCount++
                if (continuousSilenceCount >= maxContinuousSilence && adaptiveEnergyThreshold > vadEnergyThreshold * 0.1f) {
                    adaptiveEnergyThreshold *= 0.8f // 降低阈值20%
                    continuousSilenceCount = 0 // 重置计数
                    Timber.d("🔧 自适应调整: 连续静音过多，降低能量阈值到 ${String.format("%.6f", adaptiveEnergyThreshold)}")
                }
                
                if (isVoiceDetected) {
                    silenceSampleCount += samples.size
                    
                    // 继续向识别流发送静音数据（保持流的连续性）
                    Timber.d("🔇 发送静音数据到识别流: ${samples.size} 个样本，累计静音: $silenceSampleCount / $vadSilenceThreshold")
                    currentStream?.acceptWaveform(samples, sampleRateInHz)
                    
                    // 检测静音持续时间
                    if (silenceSampleCount >= vadSilenceThreshold) {
                        Timber.d("🏁 静音持续足够长，开始获取最终识别结果...")
                        
                        // 语音结束，获取最终识别结果
                        val finalResult = getFinalResult()
                        
                        // 重置VAD状态
                        isVoiceDetected = false
                        silenceSampleCount = 0
                        speechSampleCount = 0
                        currentStream?.release()
                        currentStream = null
                        accumulatedText = ""
                        
                        Timber.d("🎯 检测到语音结束！最终识别结果: '$finalResult'")
                        
                        // 清理部分缓冲区，保留最近的音频用于下次识别
                        keepRecentSamples()
                        
                        if (finalResult.isNotEmpty() && finalResult != lastRecognizedText) {
                            lastRecognizedText = finalResult
                            Timber.d("✅ 返回新的识别结果: '$finalResult'")
                            return finalResult
                        } else {
                            Timber.d("❌ 识别结果为空或重复，不返回结果")
                        }
                    }
                } else {
                    Timber.d("💤 静音状态但未在识别语音，忽略")
                }
            }
            
            return null // 继续处理，暂无最终结果
            
        } catch (e: Exception) {
            Timber.e(e, "处理音频样本时发生错误: ${e.message}")
            // 重置状态，准备重新开始
            resetVADState()
            return null
        }
    }
    
    /**
     * 合并缓冲区中的所有音频样本
     */
    private fun mergeBufferedSamples(): FloatArray {
        val totalSamples = audioBuffer.sumOf { it.size }
        if (totalSamples == 0) return FloatArray(0)
        
        val mergedSamples = FloatArray(totalSamples)
        var offset = 0
        for (sampleArray in audioBuffer) {
            System.arraycopy(sampleArray, 0, mergedSamples, offset, sampleArray.size)
            offset += sampleArray.size
        }
        return mergedSamples
    }
    
    /**
     * 获取部分识别结果（用于实时反馈）
     */
    private fun getPartialResult(): String {
        return try {
            currentStream?.let { stream ->
                // 注意：Sherpa-ONNX的离线模式可能不支持部分结果
                // 这里可能需要根据实际API调整
                val result = offlineRecognizer!!.getResult(stream)
                result.text.trim()
            } ?: ""
        } catch (e: Exception) {
            Timber.e(e, "获取部分识别结果失败")
            ""
        }
    }
    
    /**
     * 获取最终识别结果
     */
    private fun getFinalResult(): String {
        return try {
            currentStream?.let { stream ->
                Timber.d("🔍 开始获取最终识别结果...")
                
                // 执行解码
                Timber.d("🔄 执行Sherpa-ONNX解码...")
                offlineRecognizer!!.decode(stream)
                
                // 获取最终结果
                Timber.d("📥 获取识别结果...")
                val result = offlineRecognizer!!.getResult(stream)
                val text = result.text.trim()
                
                Timber.d("📋 Sherpa-ONNX原始识别结果: '$text' (长度: ${text.length})")
                
                // 过滤无效结果
                if (text.isEmpty()) {
                    Timber.d("⚠️ 识别结果为空")
                    return ""
                } else if (ignoredResults.contains(text)) {
                    Timber.d("🚫 过滤无效识别结果: '$text' (在忽略列表中)")
                    return ""
                } else {
                    Timber.d("✅ 有效识别结果: '$text'")
                }
                
                text
            } ?: run {
                Timber.w("⚠️ 当前识别流为空，无法获取结果")
                ""
            }
        } catch (e: Exception) {
            Timber.e(e, "❌ 获取最终识别结果失败: ${e.message}")
            ""
        }
    }
    
    /**
     * 保留最近的音频样本用于下次识别
     */
    private fun keepRecentSamples() {
        // 保留最后0.5秒的音频样本
        val keepSamples = 8000 // 0.5秒
        var currentSamples = audioBuffer.sumOf { it.size }
        
        while (currentSamples > keepSamples && audioBuffer.isNotEmpty()) {
            val removedSamples = audioBuffer.removeAt(0)
            currentSamples -= removedSamples.size
        }
        
        Timber.d("清理缓冲区，保留 ${audioBuffer.sumOf { it.size }} 个样本")
    }
    
    /**
     * 重置VAD状态
     */
    private fun resetVADState() {
        isVoiceDetected = false
        silenceSampleCount = 0
        speechSampleCount = 0
        currentStream?.release()
        currentStream = null
        accumulatedText = ""
        
        // 重置自适应阈值
        continuousSilenceCount = 0
        adaptiveEnergyThreshold = vadEnergyThreshold
        
        Timber.d("重置VAD状态和自适应阈值")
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
            val abs = kotlin.math.abs(sample)
            sum += abs
            if (abs > maxAbs) maxAbs = abs
            if (abs > 0.0001f) { // 降低非零判断阈值
                nonZeroCount++
            }
        }
        
        // 如果非零值太少，或者平均能量太低，认为是无效样本
        val avgEnergy = sum / samples.size
        val nonZeroRatio = nonZeroCount.toFloat() / samples.size
        
        // 添加详细的调试信息
        Timber.d("音频样本验证 - 样本数: ${samples.size}, 非零数: $nonZeroCount, 平均能量: $avgEnergy, 非零比例: $nonZeroRatio, 最大振幅: $maxAbs")
        
        // 使用更宽松的验证标准（适用于流式处理）
        val minNonZeroSamples = 10 // 最少10个非零样本
        val minEnergyThreshold = 0.00001f // 很低的能量阈值
        val minNonZeroRatio = 0.01f // 1%的非零比例
        
        if (nonZeroCount < minNonZeroSamples) {
            return ValidationResult(false, "非零样本数量不足: $nonZeroCount < $minNonZeroSamples")
        }
        
        if (avgEnergy < minEnergyThreshold) {
            return ValidationResult(false, "平均能量过低: $avgEnergy < $minEnergyThreshold")
        }
        
        if (nonZeroRatio < minNonZeroRatio) {
            return ValidationResult(false, "非零比例过低: $nonZeroRatio < $minNonZeroRatio")
        }
        
        if (maxAbs < 0.001f) { // 大幅降低最大振幅要求
            return ValidationResult(false, "最大振幅过低: $maxAbs < 0.001")
        }
        
        Timber.d("音频样本验证通过")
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
            
            // 如果当前正在识别语音，先获取最终结果
            if (isVoiceDetected && currentStream != null) {
                Timber.d("停止监听时检测到未完成的语音识别，获取最终结果")
                val finalResult = getFinalResult()
                if (finalResult.isNotEmpty()) {
                    Timber.d("停止监听时获得最终结果: $finalResult")
                    // 可以选择是否要返回这个结果
                }
            }
            
            // 重置所有状态
            resetVADState()
            audioBuffer.clear()
            lastRecognizedText = ""
            
            Timber.d("停止流式语音识别")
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
            
            // 重置VAD状态
            resetVADState()
            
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
                if (!recognitionChannel.isClosedForSend) {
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
            Timber.e(e, "释放Sherpa-ONNX资源失败: ${e.message}")
        }
    }
} 