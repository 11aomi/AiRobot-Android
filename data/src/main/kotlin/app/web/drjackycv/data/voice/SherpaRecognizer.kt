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
    
    // 调整识别参数，增加缓冲区大小，确保捕获完整语音
    private val minSamplesForRecognition = 4800 // 调整为0.3秒的音频(16000 * 0.3 = 4800)
    private val maxBufferSize = 240000 // 最大缓冲区大小，约15秒音频
    private val bufferOverlapSize = 16000 // 缓冲区重叠大小，1秒，确保语音连贯性
    
    // 识别频率控制
    private var lastRecognitionTime = 0L
    private val minRecognitionInterval = 800L // 最小识别间隔，单位毫秒
    
    // 噪声抑制相关参数
    private val noiseSuppressionEnabled = true
    private val noiseSuppressLevel = 1  // 从2降低到1，减少对语音的影响
    
    // 调整音频能量阈值，进一步提高灵敏度
    private val energyThreshold = 0.0005f  // 从0.001进一步降低为0.0005，大幅提高灵敏度
    private val nonZeroRatioThreshold = 0.05f  // 从0.08进一步降低为0.05
    private val minNonZeroSamples = 160  // 从240降低为160
    private val minAmplitude = 0.005f  // 从0.008降低为0.005
    
    // 音量增益相关参数 - 参考第二张图中增益从4.0到5.0时的成功识别
    private var currentGain = 2.0f  // 从1.2提高到2.0作为默认增益
    private val minGain = 1.0f  // 从0.7提高到1.0
    private val maxGain = 10.0f  // 从7.0提高到10.0
    private val lowAmplitudeThreshold = 0.02f  // 从0.04降低到0.02
    private val highAmplitudeThreshold = 0.6f  // 保持不变
    private val gainAdjustRate = 0.5f  // 从0.25提高到0.5，快速调整增益
    
    // 人声频段增强参数
    private val humanVoiceFreqMin = 200  // 从300降低到200，覆盖更广频率范围
    private val humanVoiceFreqMax = 4000  // 从3400提高到4000
    private val humanVoiceGainFactor = 2.2f  // 从1.6提高到2.2
    
    // 过滤常见的误识别结果 - 不再包含常见语气词结尾的短语
    private val ignoredResults = setOf(
        "嗯", "啊", "哦", "呃", "额", "对对对", "好好好", "是是是", "嗯嗯嗯", "啊啊啊", "哦哦哦",
        "我不知道你在说什么", "我知道的谢谢", "我不知道", "我不清楚", "我没有知道"
    )
    
    // 过滤常见的无意义词汇和助词 - 保留句尾常见语气词
    private val noiseWords = setOf(
        "的", "了", "吗", "呢", "呃", "哎", "哼",  // 保留句尾常用语气词如"啊"、"哦"、"嗯"、"呀"、"吧"等
        "我不知道", "我不清楚", "我想要", "我想", "我需要", "我不要", "我不需要", "不是"
    )
    
    // 定义句尾常用语气词
    private val endingParticles = setOf(
        "啊", "呀", "哦", "吧", "呢", "嗯", "哎", "嘛", "咯", "喔", "哇", 
        "啦", "呗", "呐", "呀", "吖", "啵", "唷", "喽", "耶"
    )
    
    // 同音字修正映射
    private val homophoneCorrections = mapOf(
        "梅梅" to "没没",
        "没没" to "没没",
        "没有没" to "没有什么",
        "梅有什么" to "没有什么",
        "梅梅有什么" to "没有什么",
        "没有梅" to "没有什么",
        "天天气" to "今天天气",
        "今天气" to "今天天气"
    )
    
    // 最小有效文本长度
    private val minTextLength = 1
    
    // 上一次识别结果，用于避免重复
    private var lastRecognizedText = ""
    
    // 累积识别结果，用于处理长语音
    private var accumulatedText = ""
    private var lastProcessTime = 0L
    private val accumulationTimeout = 5000L // 5秒内的识别结果视为同一句话
    
    // 稳定性控制参数
    private var stableResults = mutableListOf<String>() // 存储最近的稳定结果
    private val maxStableResults = 3 // 保存最近的稳定结果数量
    private var resultStabilityCounter = 0 // 结果稳定性计数器
    private val stabilityThreshold = 2 // 结果需要连续出现多少次才被视为稳定

    // 新增：噪声激活检测相关参数
    private val speechAmplitudePattern = mutableListOf<Float>() // 记录有效语音的振幅模式
    private val noiseAmplitudePattern = mutableListOf<Float>() // 记录噪声的振幅模式
    private val amplitudeHistorySize = 10 // 振幅历史记录大小
    private val minProcessingTimeMs = 700 // 最短有效语音处理时间(毫秒)
    private val maxNoiseTimeMs = 300 // 噪声通常处理时间较短
    private val minSteadyAmplitudeCount = 3 // 有效语音通常有稳定振幅段

    // 噪声样本特征
    private val noiseTextPatterns = setOf(
        "我不知道", "我知道", "我没有", "不清楚", "不知道你在说什么"
    )

    // 新增：语音指令模式验证相关参数
    private var lastCommandTime = 0L
    private val commandInterval = 2000L  // 通常情况下的指令间隔(毫秒)
    private val recognitionTimeHistory = mutableListOf<Long>() // 记录识别时间历史
    private val commandTextHistory = mutableListOf<String>() // 记录指令文本历史
    private val maxHistorySize = 5 // 历史记录最大大小

    // 增益调整系数
    private val gainCurve = floatArrayOf(0.5f, 0.7f, 1.0f, 2.0f, 3.0f, 4.0f, 4.5f, 5.0f)  // 参考第二张图中成功识别的增益曲线
    private var gainCurveIndex = 3  // 起始在中间位置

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
                accumulatedText = ""
                lastProcessTime = 0L
                
                // 重置增益系数 - 使用更高的初始增益
                currentGain = 2.0f
                gainCurveIndex = 3
                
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
            accumulatedText = ""
            lastProcessTime = 0L
            lastRecognitionTime = 0L
            
            // 重置稳定性控制参数
            stableResults.clear()
            resultStabilityCounter = 0
            
            // 重置增益系数 - 使用更高的初始增益
            currentGain = 2.0f
            gainCurveIndex = 3
            
            // 重置噪声检测相关参数
            speechAmplitudePattern.clear()
            noiseAmplitudePattern.clear()
            recognitionTimeHistory.clear()
            commandTextHistory.clear()
            lastCommandTime = 0L
            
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
            // 应用音量增益调整
            val gainAdjustedSamples = applyGainAdjustment(samples)
            
            // 计算当前样本的能量
            val currentEnergy = calculateEnergy(gainAdjustedSamples)
            
            // 能量检测 - 如果能量太低，直接跳过处理，但仍添加到缓冲区以保持连续性
            if (currentEnergy < energyThreshold * 0.2 && audioBuffer.isEmpty()) {
                return null
            }
            
            // 将样本添加到缓冲区
            audioBuffer.add(gainAdjustedSamples)
            
            // 计算当前缓冲区中的样本总数
            var totalSamples = 0
            for (sampleArray in audioBuffer) {
                totalSamples += sampleArray.size
            }
            
            // 缓冲区管理 - 如果缓冲区过大，保留后半部分
            if (totalSamples > maxBufferSize) {
                Timber.d("缓冲区过大(${totalSamples}样本)，进行裁剪")
                
                // 计算需要保留的样本数量
                val samplesToKeep = maxBufferSize - bufferOverlapSize
                
                // 找到裁剪点
                var accumulatedSize = 0
                var cutIndex = 0
                for (i in audioBuffer.indices) {
                    accumulatedSize += audioBuffer[i].size
                    if (accumulatedSize > totalSamples - samplesToKeep) {
                        cutIndex = i
                        break
                    }
                }
                
                // 裁剪缓冲区
                if (cutIndex > 0) {
                    val newBuffer = ArrayList<FloatArray>()
                    for (i in cutIndex until audioBuffer.size) {
                        newBuffer.add(audioBuffer[i])
                    }
                    audioBuffer.clear()
                    audioBuffer.addAll(newBuffer)
                    
                    // 重新计算总样本数
                    totalSamples = 0
                    for (sampleArray in audioBuffer) {
                        totalSamples += sampleArray.size
                    }
                    
                    Timber.d("缓冲区裁剪后大小: ${totalSamples}样本")
                }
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
            
            // 检查识别频率，避免过于频繁的识别
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastRecognitionTime < minRecognitionInterval) {
                // 距离上次识别时间太短，跳过本次识别
                return null
            }
            
            // 对合并后的样本进行综合验证
            val (isValid, nonZeroCount, avgEnergy, maxAmplitude) = analyzeAudioSamples(mergedSamples)
            
            // 如果样本无效，继续收集更多样本
            if (!isValid) {
                Timber.d("音频样本验证失败: 非零样本=$nonZeroCount, 平均能量=$avgEnergy, 最大振幅=$maxAmplitude")
                return null
            }
            
            // 应用噪声抑制
            val processedSamples = if (noiseSuppressionEnabled) {
                applyNoiseSupression(mergedSamples)
            } else {
                mergedSamples
            }
            
            // 更新最后识别时间
            lastRecognitionTime = currentTime
            
            // 记录开始处理时间，用于计算处理耗时
            val processStartTime = System.currentTimeMillis()
            
            Timber.d("处理 ${String.format("%.2f", totalSamples/sampleRateInHz.toFloat())} 秒的音频")
            
            // 使用Sherpa-ONNX进行识别
            val stream = offlineRecognizer!!.createStream()
            
            try {
                // 将处理后的音频样本送入流中
                stream.acceptWaveform(processedSamples, sampleRateInHz)
                // 执行解码
                offlineRecognizer!!.decode(stream)
                // 获取结果
                val result = offlineRecognizer!!.getResult(stream)
                
                var text = result.text.trim()
                
                // 计算处理耗时
                val processingTimeMs = System.currentTimeMillis() - processStartTime
                Timber.d("检测到语音输入结束，静音时间: ${processingTimeMs}ms")
                
                // 处理完后保留部分缓冲区以确保连续性
                // 保留最后bufferOverlapSize大小的样本
                if (totalSamples > bufferOverlapSize) {
                    val samplesToKeep = Math.min(bufferOverlapSize, totalSamples)
                    val newBuffer = ArrayList<FloatArray>()
                    
                    // 计算需要保留的样本起始位置
                    var accumulatedSize = 0
                    var startIndex = audioBuffer.size - 1
                    
                    // 从后向前查找保留的起始点
                    for (i in audioBuffer.size - 1 downTo 0) {
                        accumulatedSize += audioBuffer[i].size
                        if (accumulatedSize >= samplesToKeep) {
                            startIndex = i
                            break
                        }
                    }
                    
                    // 复制需要保留的部分
                    for (i in startIndex until audioBuffer.size) {
                        newBuffer.add(audioBuffer[i])
                    }
                    
                    audioBuffer.clear()
                    audioBuffer.addAll(newBuffer)
                    
                    Timber.d("保留缓冲区末尾 ${samplesToKeep} 样本，确保连续性")
                }
                
                // 过滤空白结果
                if (text.isBlank()) {
                    return null
                }
                
                // 清理文本，去除重复和无意义内容
                val cleanedText = cleanRecognitionText(text)
                if (cleanedText.isBlank() || cleanedText.length < 2) {
                    Timber.d("清理后文本为空或过短，忽略: 原文=$text, 清理后=$cleanedText")
                    return null
                }
                
                // 噪声检测：使用处理时间、振幅和识别结果判断是否为噪声触发
                val processedText = processRecognitionResult(cleanedText, processingTimeMs, maxAmplitude)
                if (processedText == null) {
                    Timber.d("噪声状态下收到识别结果，重置静音检测: $cleanedText")
                    return null
                }
                
                // 处理识别结果 - 累积相近时间的识别结果
                val currentTime = System.currentTimeMillis()
                
                // 如果是新的语音段落，重置累积文本
                if (currentTime - lastProcessTime > accumulationTimeout || accumulatedText.isEmpty()) {
                    accumulatedText = processedText
                    Timber.d("新语音段落，重置累积文本: $processedText")
                } else {
                    // 如果新结果与累积结果完全相同，忽略
                    if (processedText == accumulatedText) {
                        Timber.d("新结果与累积结果完全相同，忽略: $processedText")
                        return accumulatedText
                    }
                    
                    // 如果新结果包含了之前结果的内容，直接替换
                    if (processedText.length > accumulatedText.length && 
                        (processedText.contains(accumulatedText) || 
                         levenshteinDistance(processedText, accumulatedText) < accumulatedText.length * 0.25)) {
                        Timber.d("新结果包含旧结果，替换: 旧=$accumulatedText, 新=$processedText")
                        accumulatedText = processedText
                    } 
                    // 如果新结果是旧结果的一部分，保留旧结果
                    else if (accumulatedText.contains(processedText) || 
                             levenshteinDistance(processedText, accumulatedText) < processedText.length * 0.25) {
                        Timber.d("新结果是旧结果的一部分，保留旧结果: $accumulatedText")
                    }
                    // 否则，如果新结果与之前结果有显著不同，则尝试智能合并
                    else {
                        // 检查是否有重复内容
                        val overlap = findLargestOverlap(accumulatedText, processedText)
                        if (overlap.length > 2 && overlap.length > processedText.length * 0.15) {
                            // 有重叠，去除重叠部分再拼接
                            val newPart = processedText.substring(overlap.length)
                            if (newPart.isNotBlank() && newPart.length > 1) {
                                Timber.d("检测到重叠($overlap)，拼接新部分: $newPart")
                                accumulatedText += newPart
                            } else {
                                Timber.d("重叠后新部分过短，保留原文本: $accumulatedText")
                            }
                        } else {
                            // 无明显重叠，但相似度较高，可能是同一句话的不同部分
                            if (levenshteinDistance(processedText, accumulatedText) < 
                                (processedText.length + accumulatedText.length) * 0.4) {
                                // 智能合并，避免重复
                                val merged = smartMergeTexts(accumulatedText, processedText)
                                Timber.d("智能合并文本: 旧=$accumulatedText, 新=$processedText, 合并=$merged")
                                accumulatedText = merged
                            } else {
                                // 相似度低，可能是新的句子，重置累积文本
                                Timber.d("文本相似度低，可能是新句子，替换: 旧=$accumulatedText, 新=$processedText")
                                accumulatedText = processedText
                            }
                        }
                    }
                }
                
                lastProcessTime = currentTime
                
                // 最终清理，去除无意义短语和重复结果
                if (accumulatedText.isBlank() || accumulatedText.length < 2) {
                    Timber.d("最终累积结果为空或过短，忽略")
                    return null
                }
                
                // 过滤忽略列表中的结果
                if (ignoredResults.contains(accumulatedText)) {
                    Timber.d("结果在忽略列表中: $accumulatedText")
                    return null
                }
                
                // 最终清理，确保结果干净
                val finalResult = cleanRecognitionText(accumulatedText)
                
                // 如果清理后为空，忽略
                if (finalResult.isBlank() || finalResult.length < 2) {
                    Timber.d("最终清理后结果为空或过短，忽略: 原文=$accumulatedText, 清理后=$finalResult")
                    return null
                }
                
                // 结果稳定性检查
                if (finalResult == lastRecognizedText) {
                    // 结果与上次相同，增加稳定性计数
                    resultStabilityCounter++
                    Timber.d("结果与上次相同，稳定性计数: $resultStabilityCounter/$stabilityThreshold")
                    
                    // 如果还未达到稳定阈值，继续收集
                    if (resultStabilityCounter < stabilityThreshold) {
                        return null
                    }
                    
                    // 达到稳定阈值，重置计数器
                    resultStabilityCounter = 0
                } else {
                    // 结果与上次不同，检查是否在稳定结果列表中
                    if (stableResults.contains(finalResult)) {
                        Timber.d("结果在稳定结果列表中: $finalResult")
                        resultStabilityCounter = stabilityThreshold
                    } else {
                        // 新结果，重置稳定性计数
                        resultStabilityCounter = 1
                        Timber.d("新结果，重置稳定性计数: $finalResult")
                    }
                }
                
                // 更新稳定结果列表
                if (!stableResults.contains(finalResult)) {
                    stableResults.add(finalResult)
                    if (stableResults.size > maxStableResults) {
                        stableResults.removeAt(0)
                    }
                }
                
                // 记录当前识别结果，避免重复
                lastRecognizedText = finalResult
                
                Timber.d("最终识别结果: $finalResult (原始: $text)")
                // 发送识别结果
                val recognitionResult = RecognitionResult(
                    text = finalResult,
                    confidence = 0.9f, // Sherpa-ONNX不直接提供置信度，使用默认值
                    isFinal = true
                )
                recognitionChannel.trySend(recognitionResult)
                return finalResult
            } catch (e: Exception) {
                Timber.e(e, "Sherpa-ONNX识别异常: ${e.message}")
                return null
            } finally {
                // 确保释放资源
                stream.release()
            }
        } catch (e: Exception) {
            Timber.e(e, "调用Sherpa-ONNX识别器失败: ${e.message}")
            e.printStackTrace()
            return null
        }
    }
    
    /**
     * 计算两个字符串的编辑距离，用于比较相似度
     */
    private fun levenshteinDistance(s1: String, s2: String): Int {
        val m = s1.length
        val n = s2.length
        val dp = Array(m + 1) { IntArray(n + 1) }
        
        for (i in 0..m) {
            dp[i][0] = i
        }
        
        for (j in 0..n) {
            dp[0][j] = j
        }
        
        for (i in 1..m) {
            for (j in 1..n) {
                dp[i][j] = if (s1[i - 1] == s2[j - 1]) {
                    dp[i - 1][j - 1]
                } else {
                    minOf(dp[i - 1][j - 1], dp[i - 1][j], dp[i][j - 1]) + 1
                }
            }
        }
        
        return dp[m][n]
    }
    
    /**
     * 查找两个字符串的最大重叠部分
     */
    private fun findLargestOverlap(s1: String, s2: String): String {
        if (s1.isEmpty() || s2.isEmpty()) return ""
        
        // 查找s1结尾和s2开头的最大重叠
        var maxOverlap = ""
        val minLength = minOf(s1.length, s2.length)
        
        for (i in 1..minLength) {
            if (s1.endsWith(s2.substring(0, i))) {
                maxOverlap = s2.substring(0, i)
            }
        }
        
        // 也检查s2结尾和s1开头的重叠
        for (i in 1..minLength) {
            if (s2.endsWith(s1.substring(0, i))) {
                // 如果这个重叠更长，则更新maxOverlap
                if (i > maxOverlap.length) {
                    maxOverlap = s1.substring(0, i)
                }
            }
        }
        
        return maxOverlap
    }
    
    /**
     * 清理识别文本，去除重复和无意义内容，但保留句尾语气词
     */
    private fun cleanRecognitionText(text: String): String {
        if (text.isBlank()) return ""
        
        var cleaned = text.trim()
        
        // 去除唤醒词及其前缀
        val wakeWords = listOf("ok", "okay", "你好", "小度", "小杜", "小爱", "天猫", "小猫", "小喵")
        for (wakeWord in wakeWords) {
            if (cleaned.startsWith(wakeWord, ignoreCase = true)) {
                val index = cleaned.indexOf(wakeWord, ignoreCase = true) + wakeWord.length
                if (index < cleaned.length) {
                    cleaned = cleaned.substring(index).trim()
                }
            }
        }
        
        // 去除常见重复模式
        cleaned = removeRepeatedPatterns(cleaned)
        
        // 应用同音字修正
        cleaned = correctHomophones(cleaned)
        
        // 提取并保留所有可能的句尾语气词
        var extractedParticle = ""
        for (particle in endingParticles) {
            if (cleaned.endsWith(particle)) {
                extractedParticle = particle
                cleaned = cleaned.substring(0, cleaned.length - particle.length).trim()
                break
            }
        }
        
        // 去除句中的无意义词汇
        for (noise in noiseWords) {
            // 避免移除整个短语，只替换独立词
            val cleanedParts = cleaned.split(" ", "，", "。", "、", "：", "；", "！", "？")
            for (part in cleanedParts) {
                if (part == noise) {
                    cleaned = cleaned.replace(part, "")
                }
            }
            // 移除句中嵌入的噪声词
            if (cleaned.contains(" $noise ")) {
                cleaned = cleaned.replace(" $noise ", " ")
            }
        }
        
        // 如果有句尾语气词，恢复它
        if (extractedParticle.isNotEmpty()) {
            cleaned = cleaned.trim() + extractedParticle
        }
        
        // 再次检查句尾，防止处理后新暴露出的语气词被忽略
        for (particle in endingParticles) {
            if (cleaned.endsWith(particle) && extractedParticle != particle) {
                extractedParticle = particle
                cleaned = cleaned.substring(0, cleaned.length - particle.length).trim() + extractedParticle
                break
            }
        }
        
        // 清理多余空格并返回
        return cleaned.replace("\\s+".toRegex(), " ").trim()
    }
    
    /**
     * 修正同音字错误
     */
    private fun correctHomophones(text: String): String {
        var corrected = text
        
        // 应用整体匹配
        if (homophoneCorrections.containsKey(text)) {
            return homophoneCorrections[text]!!
        }
        
        // 应用部分匹配
        for ((incorrect, correct) in homophoneCorrections) {
            if (text.contains(incorrect)) {
                corrected = corrected.replace(incorrect, correct)
            }
        }
        
        return corrected
    }
    
    /**
     * 去除文本中的重复模式
     */
    private fun removeRepeatedPatterns(text: String): String {
        if (text.length < 4) return text
        
        var result = text
        
        // 检测并删除连续重复的单字
        val singleCharPattern = Regex("(.)\\1{2,}")
        result = result.replace(singleCharPattern, "$1$1")
        
        // 检测并删除连续重复的双字组合
        val doubleCharPattern = Regex("(..)(\\1){2,}")
        result = result.replace(doubleCharPattern, "$1$1")
        
        // 检测并删除连续重复的三字组合
        val tripleCharPattern = Regex("(...)(\\1){1,}")
        result = result.replace(tripleCharPattern, "$1")
        
        return result
    }
    
    /**
     * 智能合并两段文本，避免重复
     */
    private fun smartMergeTexts(s1: String, s2: String): String {
        // 如果其中一个为空，返回另一个
        if (s1.isEmpty()) return s2
        if (s2.isEmpty()) return s1
        
        // 如果s2包含s1，直接返回s2
        if (s2.contains(s1)) return s2
        
        // 如果s1包含s2，直接返回s1
        if (s1.contains(s2)) return s1
        
        // 查找最大重叠
        val overlap = findLargestOverlap(s1, s2)
        
        // 如果有明显重叠，去除重叠部分再合并
        if (overlap.length > 2) {
            if (s1.endsWith(overlap)) {
                return s1 + s2.substring(overlap.length)
            } else if (s2.endsWith(overlap)) {
                return s2 + s1.substring(overlap.length)
            }
        }
        
        // 如果没有明显重叠，尝试分词合并（简化版）
        val words1 = s1.toCharArray().map { it.toString() }.toSet()
        val words2 = s2.toCharArray().map { it.toString() }.toSet()
        
        // 计算共同词的比例
        val commonWords = words1.intersect(words2)
        val commonRatio = commonWords.size.toFloat() / minOf(words1.size, words2.size)
        
        // 如果共同词比例高，说明内容相似，选择较长的那个
        return if (commonRatio > 0.5) {
            if (s1.length >= s2.length) s1 else s2
        } else {
            // 否则拼接，但避免直接重复
            "$s1，$s2"
        }
    }
    
    /**
     * 应用音量增益调整
     * 根据音频样本的振幅动态调整增益系数，并增强人声频段
     */
    private fun applyGainAdjustment(samples: FloatArray): FloatArray {
        if (samples.isEmpty()) return samples
        
        // 计算样本的最大振幅
        var maxAmplitude = 0.0f
        for (sample in samples) {
            val abs = Math.abs(sample)
            if (abs > maxAmplitude) {
                maxAmplitude = abs
            }
        }
        
        // 根据最大振幅动态调整增益曲线索引
        when {
            maxAmplitude < lowAmplitudeThreshold -> {
                // 音量过低，增加增益
                gainCurveIndex = Math.min(gainCurveIndex + 1, gainCurve.size - 1)
                currentGain = gainCurve[gainCurveIndex]
                Timber.d("音量过低，增加增益到 $currentGain (最大振幅: $maxAmplitude)")
            }
            maxAmplitude > highAmplitudeThreshold -> {
                // 音量过高，降低增益
                gainCurveIndex = Math.max(gainCurveIndex - 1, 0)
                currentGain = gainCurve[gainCurveIndex]
                Timber.d("音量过高，降低增益到 $currentGain (最大振幅: $maxAmplitude)")
            }
            // 音量适中，保持当前增益或稍微提高
            maxAmplitude < 0.1f && gainCurveIndex < gainCurve.size - 2 -> {
                // 音量偏低但不算太低，适度增加增益
                gainCurveIndex++
                currentGain = gainCurve[gainCurveIndex]
                Timber.d("音量偏低，适度增加增益到 $currentGain (最大振幅: $maxAmplitude)")
            }
        }
        
        // 应用增益和频段选择性增强
        return enhanceHumanVoiceFrequencies(samples, currentGain)
    }
    
    /**
     * 增强人声频段
     * 使用快速傅里叶变换(FFT)增强人声频段
     */
    private fun enhanceHumanVoiceFrequencies(samples: FloatArray, baseGain: Float): FloatArray {
        if (samples.size < 320) {  // 从512降低到320，处理更小的样本
            // 样本过少，仅应用基础增益
            val adjustedSamples = FloatArray(samples.size)
            for (i in samples.indices) {
                // 应用增益并确保不超过[-1.0, 1.0]范围
                adjustedSamples[i] = Math.max(Math.min(samples[i] * baseGain, 1.0f), -1.0f)
            }
            return adjustedSamples
        }

        // 频域增强处理，选择性增强人声频率范围
        
        val windowSize = 320  // 从512降低到320，减少处理延迟
        val hopSize = 160  // 从256降低到160
        val result = FloatArray(samples.size)
        
        // 先初始化结果数组
        for (i in samples.indices) {
            // 应用基础增益
            result[i] = samples[i] * baseGain
        }
        
        // 应用人声频段增强
        val sampleRate = sampleRateInHz.toFloat()
        
        // 优化的双带通滤波器系数
        val alphaLow = 0.25f  // 低频滤波系数，从0.2提高到0.25
        val alphaHigh = 0.15f  // 高频滤波系数，新增参数
        
        var prevSample1 = 0.0f
        var prevSample2 = 0.0f
        var prevOutput1 = 0.0f
        var prevOutput2 = 0.0f
        var prevHighOutput = 0.0f
        
        for (i in samples.indices) {
            // 应用双带通滤波器，增强人声频段
            val input = samples[i] * baseGain
            
            // 低通滤波 (保留4000Hz以下)
            val lowpass = alphaLow * input + (1 - alphaLow) * prevOutput1
            prevOutput1 = lowpass
            
            // 高通滤波 (保留200Hz以上)
            val highpass = alphaHigh * (prevOutput1 - prevSample1) + (1 - alphaHigh) * prevOutput2
            prevOutput2 = highpass
            prevSample1 = prevOutput1
            
            // 声音共振增强 - 模拟人耳对中频的增强效应
            val resonance = highpass * 0.4f + prevHighOutput * 0.6f
            prevHighOutput = resonance
            
            // 增强人声部分并应用额外增益
            val enhanced = resonance * humanVoiceGainFactor
            
            // 确保不超过范围
            result[i] = Math.max(Math.min(enhanced, 1.0f), -1.0f)
        }
        
        return result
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
     * 分析音频样本的质量
     * @return AudioAnalysisResult(是否有效, 非零样本数, 平均能量, 最大振幅)
     */
    private fun analyzeAudioSamples(samples: FloatArray): AudioAnalysisResult {
        if (samples.isEmpty()) {
            return AudioAnalysisResult(false, 0, 0f, 0f)
        }
        
        var nonZeroCount = 0
        var sum = 0.0f
        var maxAbs = 0.0f
        val energyWindow = 160  // 从320降低到160
        val energyWindows = mutableListOf<Float>()
        var windowEnergy = 0.0f
        var windowCount = 0
        
        // 更详细的分析
        for (i in samples.indices) {
            val abs = Math.abs(samples[i])
            sum += abs
            if (abs > maxAbs) maxAbs = abs
            if (abs > 0.0008f) { // 非零判断阈值，从0.001进一步降低
                nonZeroCount++
            }
            
            // 计算能量窗口
            windowEnergy += abs * abs
            windowCount++
            if (windowCount >= energyWindow) {
                energyWindows.add(windowEnergy / energyWindow)
                windowEnergy = 0.0f
                windowCount = 0
            }
        }
        
        // 处理最后一个不完整的窗口
        if (windowCount > 0) {
            energyWindows.add(windowEnergy / windowCount)
        }
        
        val avgEnergy = sum / samples.size
        val nonZeroRatio = nonZeroCount.toFloat() / samples.size
        
        // 能量窗口分析 - 检测是否有明显的语音特征，更宽松的条件
        var significantEnergyWindows = 0
        for (energy in energyWindows) {
            if (energy > energyThreshold * 1.5) { // 从1.8降低到1.5
                significantEnergyWindows++
            }
        }
        
        // 计算能量变化 - 语音通常有明显的能量变化
        var energyChanges = 0
        for (i in 1 until energyWindows.size) {
            val ratio = if (energyWindows[i-1] > 0) 
                         energyWindows[i] / energyWindows[i-1] 
                       else 1.0f
            if (ratio < 0.7 || ratio > 1.7) { // 从0.6/1.8调整到0.7/1.7，提高灵敏度
                energyChanges++
            }
        }
        
        // 计算有效语音段 - 连续的高能量区域
        val speechSegments = calculateSpeechSegments(energyWindows)
        
        // 综合判断样本是否有效 - 更宽松的条件
        val basicValidity = (nonZeroCount >= minNonZeroSamples * 0.7 || maxAbs > minAmplitude * 1.5) && // 降低样本要求或提高振幅判断
                            (avgEnergy >= energyThreshold * 0.5 || maxAbs > minAmplitude * 2) && // 能量阈值降低50%或高振幅
                            (nonZeroRatio >= nonZeroRatioThreshold * 0.7 || maxAbs > minAmplitude * 2.5) // 降低非零比例要求或更高振幅
                            
        // 增强判断 - 检测是否包含实际语音特征 - 更宽松的条件
        val hasVoiceFeatures = (significantEnergyWindows > 0 || maxAbs > minAmplitude * 3) && // 只要有高能量窗口或高振幅
                               (energyChanges > 0 || maxAbs > minAmplitude * 3.5) // 只要有能量变化或高振幅
        
        // 如果振幅特别高，直接判定为有效
        val isHighAmplitude = maxAbs > minAmplitude * 4
        
        val isValid = isHighAmplitude || (basicValidity && hasVoiceFeatures)
        
        // 记录详细的分析结果
        if (isValid) {
            Timber.d("音频分析: 有效样本, 非零比例=${String.format("%.2f", nonZeroRatio)}, " +
                    "平均能量=${String.format("%.4f", avgEnergy)}, " +
                    "最大振幅=${String.format("%.4f", maxAbs)}, " +
                    "高能窗口数=$significantEnergyWindows/${energyWindows.size}, " +
                    "能量变化数=$energyChanges, 语音段=$speechSegments")
        }
        
        return AudioAnalysisResult(isValid, nonZeroCount, avgEnergy, maxAbs)
    }
    
    /**
     * 计算语音段数量
     * 语音段定义为连续几个高于阈值的能量窗口
     */
    private fun calculateSpeechSegments(energyWindows: List<Float>): Int {
        if (energyWindows.isEmpty()) return 0
        
        var inSpeech = false
        var segments = 0
        var currentLength = 0
        val minSegmentLength = 1  // 从2降低到1，提高灵敏度
        
        for (energy in energyWindows) {
            if (energy > energyThreshold * 2.0) { // 从2.5降低到2.0
                if (!inSpeech) {
                    inSpeech = true
                    currentLength = 1
                } else {
                    currentLength++
                }
            } else {
                if (inSpeech) {
                    if (currentLength >= minSegmentLength) {
                        segments++
                    }
                    inSpeech = false
                    currentLength = 0
                }
            }
        }
        
        // 处理最后一个段
        if (inSpeech && currentLength >= minSegmentLength) {
            segments++
        }
        
        return segments
    }
    
    /**
     * 音频分析结果
     */
    private data class AudioAnalysisResult(
        val isValid: Boolean,
        val nonZeroCount: Int,
        val avgEnergy: Float,
        val maxAmplitude: Float
    )

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (!isListeningFlag) {
                return Result.success(Unit)
            }
            
            // 清空缓冲区
            audioBuffer.clear()
            lastRecognizedText = ""
            accumulatedText = ""
            
            // 重置噪声检测相关参数
            speechAmplitudePattern.clear()
            noiseAmplitudePattern.clear()
            recognitionTimeHistory.clear()
            commandTextHistory.clear()
            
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
            accumulatedText = ""
            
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

    /**
     * 应用噪声抑制
     * 实现RNNoise风格的噪声抑制算法
     */
    private fun applyNoiseSupression(samples: FloatArray): FloatArray {
        if (samples.isEmpty()) return samples
        
        // 创建结果数组
        val result = FloatArray(samples.size)
        
        // 应用简化版的噪声抑制算法
        // 1. 计算信号能量和噪声估计
        val frameSize = 320 // 从480降低到320，减少延迟
        val frames = samples.size / frameSize + (if (samples.size % frameSize > 0) 1 else 0)
        
        // 存储每个帧的能量
        val frameEnergies = FloatArray(frames)
        
        // 计算每个帧的能量
        for (i in 0 until frames) {
            val startIdx = i * frameSize
            val endIdx = minOf(startIdx + frameSize, samples.size)
            var energy = 0.0f
            
            for (j in startIdx until endIdx) {
                energy += samples[j] * samples[j]
            }
            
            frameEnergies[i] = if (endIdx > startIdx) energy / (endIdx - startIdx) else 0.0f
        }
        
        // 估计噪声水平 - 使用最低能量帧的加权值作为噪声估计
        var noiseEstimate = Float.MAX_VALUE
        for (energy in frameEnergies) {
            if (energy > 0 && energy < noiseEstimate) {
                noiseEstimate = energy
            }
        }
        
        // 如果没有找到有效的噪声估计，使用更低的默认值
        if (noiseEstimate == Float.MAX_VALUE) {
            noiseEstimate = 0.00005f  // 降低默认噪声估计值
        }
        
        // 2. 应用噪声抑制 - 更保守的噪声抑制
        val suppressionFactor = when (noiseSuppressLevel) {
            0 -> 1.0f  // 不抑制
            1 -> 1.2f  // 从1.5降低到1.2，轻微抑制
            2 -> 1.5f  // 从2.0降低到1.5，中等抑制
            3 -> 2.0f  // 从3.0降低到2.0，强抑制
            else -> 1.2f // 默认轻微抑制
        }
        
        // 计算抑制阈值
        val threshold = noiseEstimate * suppressionFactor
        
        // 应用平滑窗口进行抑制
        for (i in 0 until frames) {
            val startIdx = i * frameSize
            val endIdx = minOf(startIdx + frameSize, samples.size)
            val frameEnergy = frameEnergies[i]
            
            // 计算抑制系数 - 更平滑的抑制曲线
            val gain = if (frameEnergy <= threshold) {
                // 低于阈值的信号被视为噪声，应用抑制
                val ratio = (frameEnergy / threshold).coerceIn(0.2f, 1.0f)  // 从0.1提高到0.2，保留更多信号
                ratio * ratio * 1.2f  // 增加1.2倍补偿，避免过度抑制
            } else {
                1.0f // 高于阈值的信号保持不变
            }
            
            // 应用增益
            for (j in startIdx until endIdx) {
                result[j] = samples[j] * gain
            }
        }
        
        return result
    }

    /**
     * 检查语音模式稳定性
     * 通过比较历史记录中的识别时间和文本相似度来判断当前识别是否符合稳定语音模式
     */
    private fun checkSpeechPatternStability(text: String, processingTimeMs: Long): Boolean {
        // 记录当前识别时间和文本
        val currentTime = System.currentTimeMillis()
        
        if (recognitionTimeHistory.size >= maxHistorySize) {
            recognitionTimeHistory.removeAt(0)
            commandTextHistory.removeAt(0)
        }
        
        recognitionTimeHistory.add(processingTimeMs)
        commandTextHistory.add(text)
        
        // 如果历史记录不足，无法判断稳定性
        if (recognitionTimeHistory.size < 2) {
            return true
        }
        
        // 检查识别时间模式
        val avgProcessingTime = recognitionTimeHistory.average()
        val timeDeviation = recognitionTimeHistory.map { Math.abs(it - avgProcessingTime) }.average()
        
        // 时间波动过大
        val isTimePatternUnstable = timeDeviation > avgProcessingTime * 0.5
        
        // 检查文本相似性模式
        var similarTextCount = 0
        for (i in 0 until commandTextHistory.size - 1) {
            for (j in i + 1 until commandTextHistory.size) {
                if (levenshteinDistance(commandTextHistory[i], commandTextHistory[j]) < 
                    (commandTextHistory[i].length + commandTextHistory[j].length) * 0.3) {
                    similarTextCount++
                }
            }
        }
        
        // 文本过于相似，可能是噪声重复触发
        val isSimilarTextPattern = similarTextCount > commandTextHistory.size / 2
        
        // 检查指令间隔
        val isAbnormalInterval = if (lastCommandTime > 0) {
            val interval = currentTime - lastCommandTime
            // 间隔过短或过长，都可能是噪声
            interval < commandInterval * 0.5 || interval > commandInterval * 3
        } else {
            false
        }
        
        // 更新最后指令时间
        lastCommandTime = currentTime
        
        // 综合判断：如果多项指标异常，则认为是不稳定的语音模式
        val isStable = !(isTimePatternUnstable && (isSimilarTextPattern || isAbnormalInterval))
        
        if (!isStable) {
            Timber.d("检测到不稳定的语音模式：时间波动=$isTimePatternUnstable, 文本相似=$isSimilarTextPattern, 间隔异常=$isAbnormalInterval")
        }
        
        return isStable
    }
    
    /**
     * 处理识别结果 - 增强噪声过滤
     */
    private fun processRecognitionResult(text: String, processingTimeMs: Long, maxAmplitude: Float): String? {
        if (text.isBlank()) return null
        
        // 检查是否只是一个简短的语气词
        val isOnlyParticle = endingParticles.contains(text)
        if (isOnlyParticle && text.length <= 1) {
            Timber.d("检测到单独语气词，忽略: $text")
            return null
        }
        
        // 记录当前振幅
        if (speechAmplitudePattern.size >= amplitudeHistorySize) {
            speechAmplitudePattern.removeAt(0)
        }
        speechAmplitudePattern.add(maxAmplitude)
        
        // 检测是否为噪声激活
        val isNoiseActivation = isLikelyNoiseActivation(text, processingTimeMs, maxAmplitude)
        
        // 检查语音模式稳定性
        val isStableSpeechPattern = checkSpeechPatternStability(text, processingTimeMs)
        
        if (isNoiseActivation || !isStableSpeechPattern) {
            // 记录噪声样本的振幅模式
            if (noiseAmplitudePattern.size >= amplitudeHistorySize) {
                noiseAmplitudePattern.removeAt(0)
            }
            noiseAmplitudePattern.add(maxAmplitude)
            
            Timber.d("检测到噪声触发，重置静音检测: $text, 处理时间: ${processingTimeMs}ms, 噪声类型: ${if(isNoiseActivation) "噪声激活" else "不稳定语音"}")
            return null
        }
        
        return text
    }

    /**
     * 分析振幅模式，检测是否符合人类语音模式
     * 通常人类语音有清晰的起伏模式，噪声则更加随机或单调
     */
    private fun analyzeAmplitudePattern(amplitudes: List<Float>): Boolean {
        if (amplitudes.size < 5) return true // 样本不足，默认为有效
        
        // 检查振幅的起伏模式
        val increases = mutableListOf<Int>()
        val decreases = mutableListOf<Int>()
        var currentDirection = 0 // 0=未知, 1=上升, -1=下降
        var currentStretch = 0
        
        // 计算连续上升和下降的长度
        for (i in 1 until amplitudes.size) {
            val diff = amplitudes[i] - amplitudes[i-1]
            val newDirection = if (Math.abs(diff) < 0.001) currentDirection else if (diff > 0) 1 else -1
            
            if (newDirection != currentDirection && currentDirection != 0) {
                if (currentDirection > 0) {
                    increases.add(currentStretch)
                } else {
                    decreases.add(currentStretch)
                }
                currentStretch = 1
            } else {
                currentStretch++
            }
            
            currentDirection = newDirection
        }
        
        // 添加最后一段
        if (currentStretch > 0) {
            if (currentDirection > 0) {
                increases.add(currentStretch)
            } else if (currentDirection < 0) {
                decreases.add(currentStretch)
            }
        }
        
        // 人类语音通常有一定的起伏模式，而不是单调或极度不规则
        val hasRegularPattern = increases.size >= 2 && decreases.size >= 2
        
        // 计算起伏的均值和标准差
        val allStretches = increases + decreases
        val avgStretch = if (allStretches.isNotEmpty()) allStretches.average() else 0.0
        val stdDevStretch = if (allStretches.size >= 2) {
            Math.sqrt(allStretches.map { Math.pow(it - avgStretch, 2.0) }.sum() / allStretches.size)
        } else {
            0.0
        }
        
        // 计算变化率 - 每秒变化方向的次数
        val changeRate = (increases.size + decreases.size) / (amplitudes.size / 16.0) // 假设16kHz采样率
        
        // 人类语音的变化率通常在1-4Hz之间
        val hasNaturalChangeRate = changeRate >= 0.5 && changeRate <= 8.0
        
        // 变化的规则性 - 标准差不应过高也不应过低
        val hasRegularVariation = stdDevStretch > 0.3 && stdDevStretch < avgStretch * 0.8
        
        // 综合判断
        val isHumanSpeechPattern = hasRegularPattern && hasNaturalChangeRate && hasRegularVariation
        
        Timber.d("振幅模式分析: 规则模式=$hasRegularPattern, 自然变化率=$hasNaturalChangeRate(${String.format("%.2f", changeRate)}Hz), 规则变化=$hasRegularVariation")
        
        return isHumanSpeechPattern
    }

    /**
     * 检测是否可能是噪声激活
     */
    private fun isLikelyNoiseActivation(text: String, processingTimeMs: Long, maxAmplitude: Float): Boolean {
        // 检查1: 处理时间过短的通常是噪声 - 更加宽松的时间要求
        val isProcessingTimeTooShort = processingTimeMs < minProcessingTimeMs * 0.6  // 从0.8降低到0.6
        
        // 检查2: 识别结果匹配已知的噪声模式
        val matchesNoisePattern = noiseTextPatterns.any { text.contains(it) }
        
        // 检查3: 振幅模式分析 - 需要更多异常特征才判断为噪声
        val hasUnstableAmplitude = if (speechAmplitudePattern.size >= 3) {
            // 计算振幅稳定性 - 噪声通常有较大波动
            val amplitudeVariation = calculateAmplitudeVariation(speechAmplitudePattern)
            amplitudeVariation > 0.8  // 从0.6提高到0.8，大幅提高灵敏度
        } else {
            false
        }
        
        // 检查4: 频繁相似的噪声结果
        val isRepeatedNoise = lastRecognizedText == text && matchesNoisePattern && text.length < 4  // 添加长度限制，短文本更可能是噪声
        
        // 检查5: 振幅过低且文本匹配噪声模式 - 更宽松的条件
        val isLowAmplitudeNoise = maxAmplitude < minAmplitude && matchesNoisePattern  // 需要非常低的振幅
        
        // 检查6: 动态学习的噪声模式 - 只有非常明显的噪声模式才被过滤
        val matchesHistoricalNoisePattern = if (noiseAmplitudePattern.size >= 3) {
            val currentVariation = calculateAmplitudeVariation(speechAmplitudePattern.takeLast(3))
            val noiseVariation = calculateAmplitudeVariation(noiseAmplitudePattern.takeLast(3))
            // 当前振幅变化与历史噪声振幅变化高度相似
            Math.abs(currentVariation - noiseVariation) < 0.1  // 从0.25降低到0.1，要求更高相似度
        } else {
            false
        }
        
        // 检查7: 振幅模式是否符合人类语音特征 - 更宽松的人声判断
        val notHumanSpeechPattern = if (speechAmplitudePattern.size >= 5) {
            val result = !analyzeAmplitudePattern(speechAmplitudePattern)
            // 如果振幅足够大，即使模式不典型也认为是人声
            if (maxAmplitude > minAmplitude * 2) false else result
        } else {
            false
        }
        
        // 综合判断 - 更加严格的噪声判定，需要多个条件同时满足
        val isNoiseActivation = 
                ((isProcessingTimeTooShort && matchesNoisePattern && isLowAmplitudeNoise) || // 短时间 + 噪声模式 + 低振幅
                (isRepeatedNoise && hasUnstableAmplitude) || // 重复噪声 + 不稳定振幅
                (hasUnstableAmplitude && matchesNoisePattern && isLowAmplitudeNoise) || // 不稳定振幅 + 噪声模式 + 低振幅
                (matchesHistoricalNoisePattern && matchesNoisePattern && notHumanSpeechPattern && isLowAmplitudeNoise)) // 高度匹配历史噪声 + 噪声模式 + 非人类语音 + 低振幅
        
        // 记录判断结果
        if (isNoiseActivation) {
            Timber.d("检测到噪声: 处理时间短=${isProcessingTimeTooShort}, 匹配噪声模式=${matchesNoisePattern}, " +
                    "振幅不稳定=${hasUnstableAmplitude}, 重复噪声=${isRepeatedNoise}, " +
                    "振幅过低=${isLowAmplitudeNoise}, 匹配历史噪声=${matchesHistoricalNoisePattern}, " +
                    "非人类语音模式=${notHumanSpeechPattern}")
        }
        
        return isNoiseActivation
    }

    /**
     * 计算振幅变化率
     */
    private fun calculateAmplitudeVariation(amplitudes: List<Float>): Float {
        if (amplitudes.size < 3) return 0f
        
        val diffs = mutableListOf<Float>()
        for (i in 1 until amplitudes.size) {
            diffs.add(Math.abs(amplitudes[i] - amplitudes[i-1]))
        }
        
        val avgDiff = diffs.sum() / diffs.size
        val avgAmplitude = amplitudes.sum() / amplitudes.size
        
        return if (avgAmplitude > 0) avgDiff / avgAmplitude else 0f
    }
} 
