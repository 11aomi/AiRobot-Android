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
    private val noiseSuppressLevel = 2 // 噪声抑制级别(0-3)，值越大抑制越强
    
    // 音频能量阈值，用于过滤噪音
    private val energyThreshold = 0.002f // 调整能量阈值，平衡灵敏度和稳定性
    private val nonZeroRatioThreshold = 0.1f // 调整非零比例阈值
    private val minNonZeroSamples = 320 // 确保至少有320个非零样本
    private val minAmplitude = 0.01f // 最小振幅阈值
    
    // 音量增益相关参数
    private var currentGain = 1.0f // 当前增益系数，初始为1.0(不变)
    private val minGain = 0.5f // 最小增益系数
    private val maxGain = 5.0f // 最大增益系数
    private val lowAmplitudeThreshold = 0.05f // 低振幅阈值
    private val highAmplitudeThreshold = 0.5f // 高振幅阈值
    private val gainAdjustRate = 0.2f // 每次调整增益的幅度
    
    // 过滤常见的误识别结果
    private val ignoredResults = setOf(
        "嗯", "啊", "哦", "呃", "额", "对对对", "好好好", "是是是", "嗯嗯嗯", "啊啊啊", "哦哦哦"
    )
    
    // 过滤常见的无意义词汇和助词
    private val noiseWords = setOf(
        "的", "了", "吗", "呢", "啊", "哦", "嗯", "呃", "啦", "吧", "呀", "哎", "哟", "哼", "嘿",
        "我不知道", "我不清楚", "我想要", "我想", "我需要", "我不要", "我不需要", "你好", "您好", "不是"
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
                
                // 重置增益系数
                currentGain = 1.0f
                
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
            
            // 重置增益系数
            currentGain = 1.0f
            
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
                
                // 处理识别结果 - 累积相近时间的识别结果
                val currentTime = System.currentTimeMillis()
                
                // 如果是新的语音段落，重置累积文本
                if (currentTime - lastProcessTime > accumulationTimeout || accumulatedText.isEmpty()) {
                    accumulatedText = cleanedText
                    Timber.d("新语音段落，重置累积文本: $cleanedText")
                } else {
                    // 如果新结果与累积结果完全相同，忽略
                    if (cleanedText == accumulatedText) {
                        Timber.d("新结果与累积结果完全相同，忽略: $cleanedText")
                        return accumulatedText
                    }
                    
                    // 如果新结果包含了之前结果的内容，直接替换
                    if (cleanedText.length > accumulatedText.length && 
                        (cleanedText.contains(accumulatedText) || 
                         levenshteinDistance(cleanedText, accumulatedText) < accumulatedText.length * 0.25)) {
                        Timber.d("新结果包含旧结果，替换: 旧=$accumulatedText, 新=$cleanedText")
                        accumulatedText = cleanedText
                    } 
                    // 如果新结果是旧结果的一部分，保留旧结果
                    else if (accumulatedText.contains(cleanedText) || 
                             levenshteinDistance(cleanedText, accumulatedText) < cleanedText.length * 0.25) {
                        Timber.d("新结果是旧结果的一部分，保留旧结果: $accumulatedText")
                    }
                    // 否则，如果新结果与之前结果有显著不同，则尝试智能合并
                    else {
                        // 检查是否有重复内容
                        val overlap = findLargestOverlap(accumulatedText, cleanedText)
                        if (overlap.length > 2 && overlap.length > cleanedText.length * 0.15) {
                            // 有重叠，去除重叠部分再拼接
                            val newPart = cleanedText.substring(overlap.length)
                            if (newPart.isNotBlank() && newPart.length > 1) {
                                Timber.d("检测到重叠($overlap)，拼接新部分: $newPart")
                                accumulatedText += newPart
                            } else {
                                Timber.d("重叠后新部分过短，保留原文本: $accumulatedText")
                            }
                        } else {
                            // 无明显重叠，但相似度较高，可能是同一句话的不同部分
                            if (levenshteinDistance(cleanedText, accumulatedText) < 
                                (cleanedText.length + accumulatedText.length) * 0.4) {
                                // 智能合并，避免重复
                                val merged = smartMergeTexts(accumulatedText, cleanedText)
                                Timber.d("智能合并文本: 旧=$accumulatedText, 新=$cleanedText, 合并=$merged")
                                accumulatedText = merged
                            } else {
                                // 相似度低，可能是新的句子，重置累积文本
                                Timber.d("文本相似度低，可能是新句子，替换: 旧=$accumulatedText, 新=$cleanedText")
                                accumulatedText = cleanedText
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
     * 清理识别文本，去除重复和无意义内容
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
        
        // 去除句末常见的无意义词汇
        for (noise in noiseWords) {
            if (cleaned.endsWith(noise)) {
                cleaned = cleaned.substring(0, cleaned.length - noise.length).trim()
            }
        }
        
        return cleaned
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
     * 根据音频样本的振幅动态调整增益系数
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
        
        // 根据最大振幅动态调整增益系数
        when {
            maxAmplitude < lowAmplitudeThreshold -> {
                // 音量过低，增加增益
                currentGain = Math.min(currentGain + gainAdjustRate, maxGain)
                Timber.d("音量过低，增加增益到 $currentGain (最大振幅: $maxAmplitude)")
            }
            maxAmplitude > highAmplitudeThreshold -> {
                // 音量过高，降低增益
                currentGain = Math.max(currentGain - gainAdjustRate, minGain)
                Timber.d("音量过高，降低增益到 $currentGain (最大振幅: $maxAmplitude)")
            }
            // 音量适中，保持当前增益
        }
        
        // 应用增益到音频样本
        val adjustedSamples = FloatArray(samples.size)
        for (i in samples.indices) {
            // 应用增益并确保不超过[-1.0, 1.0]范围
            adjustedSamples[i] = Math.max(Math.min(samples[i] * currentGain, 1.0f), -1.0f)
        }
        
        return adjustedSamples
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
     * @return Triple(是否有效, 非零样本数, 平均能量, 最大振幅)
     */
    private fun analyzeAudioSamples(samples: FloatArray): AudioAnalysisResult {
        if (samples.isEmpty()) {
            return AudioAnalysisResult(false, 0, 0f, 0f)
        }
        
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
        
        val avgEnergy = sum / samples.size
        val nonZeroRatio = nonZeroCount.toFloat() / samples.size
        
        // 综合判断样本是否有效
        val isValid = nonZeroCount >= minNonZeroSamples && 
                      avgEnergy >= energyThreshold &&
                      nonZeroRatio >= nonZeroRatioThreshold &&
                      maxAbs >= minAmplitude
        
        return AudioAnalysisResult(isValid, nonZeroCount, avgEnergy, maxAbs)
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
        val frameSize = 480 // 30ms @ 16kHz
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
        
        // 估计噪声水平 - 使用最低能量帧作为噪声估计
        var noiseEstimate = Float.MAX_VALUE
        for (energy in frameEnergies) {
            if (energy > 0 && energy < noiseEstimate) {
                noiseEstimate = energy
            }
        }
        
        // 如果没有找到有效的噪声估计，使用默认值
        if (noiseEstimate == Float.MAX_VALUE) {
            noiseEstimate = 0.0001f
        }
        
        // 2. 应用噪声抑制
        val suppressionFactor = when (noiseSuppressLevel) {
            0 -> 1.0f  // 不抑制
            1 -> 1.5f  // 轻微抑制
            2 -> 2.0f  // 中等抑制
            3 -> 3.0f  // 强抑制
            else -> 2.0f // 默认中等抑制
        }
        
        // 计算抑制阈值
        val threshold = noiseEstimate * suppressionFactor
        
        // 应用平滑窗口进行抑制
        for (i in 0 until frames) {
            val startIdx = i * frameSize
            val endIdx = minOf(startIdx + frameSize, samples.size)
            val frameEnergy = frameEnergies[i]
            
            // 计算抑制系数
            val gain = if (frameEnergy <= threshold) {
                // 低于阈值的信号被视为噪声，应用抑制
                val ratio = (frameEnergy / threshold).coerceIn(0.1f, 1.0f)
                ratio * ratio // 平方关系，使抑制更加平滑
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
} 
