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
import com.k2fsa.sherpa.onnx.SpeechSegment
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.getFeatureConfig
import com.k2fsa.sherpa.onnx.getOfflineModelConfig
import com.k2fsa.sherpa.onnx.getVadModelConfig
import com.k2fsa.sherpa.onnx.NativeLibraryLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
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

    // 使用lateinit代替可空类型，与参考代码保持一致
    private lateinit var offlineRecognizer: OfflineRecognizer
    private lateinit var vad: Vad
    
    private var isInitializedFlag = false
    private var isListeningFlag = false
    
    private val recognitionChannel = Channel<RecognitionResult>(Channel.UNLIMITED)
    
    // 音频处理相关参数
    private val sampleRateInHz = 16000
    private val featureDim = 80
    
    // 上一次识别结果，用于避免重复
    private var lastText = ""
    private var idx = 0
    
    // 协程作用域，用于异步处理识别结果
    private val coroutineScope = CoroutineScope(Dispatchers.IO)
    
    // 初始化锁，防止并发初始化
    private val initializationLock = Any()

    companion object {
        private const val TAG = "SherpaRecognizer"
        private const val MODEL_DIR = "sherpa-onnx-paraformer-zh-2023-09-14" // 使用小模型
    }

    override suspend fun initialize(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // 使用同步锁防止并发初始化
                synchronized(initializationLock) {
                    // 如果已经成功初始化，直接返回成功
                    if (isInitializedFlag && this@SherpaRecognizer::offlineRecognizer.isInitialized && this@SherpaRecognizer::vad.isInitialized) {
                        Timber.d("Sherpa-ONNX已经初始化，跳过重复初始化")
                        return@withContext Result.success(Unit)
                    }
                    
                    Timber.d("开始初始化Sherpa-ONNX语音识别引擎")
                    
                    // 释放可能存在的旧资源
                    try {
                        if (this@SherpaRecognizer::offlineRecognizer.isInitialized) {
                            offlineRecognizer.release()
                            Timber.d("已释放旧的识别器资源")
                        }
                    } catch (e: Exception) {
                        Timber.w(e, "释放旧资源时发生异常，继续初始化")
                    }
                    
                    try {
                        // 加载本地库
                        NativeLibraryLoader.loadLibraries()
                        Timber.d("成功加载Sherpa-ONNX本地库")
                    } catch (e: Exception) {
                        Timber.e(e, "加载Sherpa-ONNX本地库失败: ${e.message}")
                        return@withContext Result.failure(Exception("加载语音识别库失败: ${e.message}", e))
                    }
                    
                    // 在同步块内完成初始化准备工作
                    Timber.d("准备初始化VAD和识别器")
                }
                
                // 在同步块外执行可能挂起的操作
                try {
                    // 并行初始化VAD和识别器
                    val vadJob = coroutineScope.async {
                        try {
                            initVadModel()
                            Timber.d("VAD模型初始化完成")
                            true
                        } catch (e: Exception) {
                            Timber.e(e, "VAD模型初始化失败")
                            false
                        }
                    }
                    
                    val recognizerJob = coroutineScope.async {
                        try {
                            initOfflineRecognizer()
                            Timber.d("离线识别器初始化完成")
                            true
                        } catch (e: Exception) {
                            Timber.e(e, "离线识别器初始化失败")
                            false
                        }
                    }
                    
                    // 等待两个任务完成
                    val vadSuccess = vadJob.await()
                    val recognizerSuccess = recognizerJob.await()
                    
                    if (!vadSuccess || !recognizerSuccess) {
                        return@withContext Result.failure(Exception("初始化组件失败"))
                    }
                    
                    // 再次进入同步块完成初始化
                    synchronized(initializationLock) {
                        // 重置变量
                        lastText = ""
                        idx = 0
                        
                        isInitializedFlag = true
                        Timber.d("Sherpa-ONNX初始化成功")
                    }
                    
                    return@withContext Result.success(Unit)
                } catch (e: Exception) {
                    Timber.e(e, "Sherpa-ONNX初始化失败: ${e.message}")
                    isInitializedFlag = false
                    return@withContext Result.failure(e)
                }
                
            } catch (e: Exception) {
                Timber.e(e, "Sherpa-ONNX初始化过程异常: ${e.message}")
                isInitializedFlag = false
                return@withContext Result.failure(e)
            }
        }
    }

    /**
     * 初始化VAD模型，与MainActivity.kt中的initVadModel方法对应
     */
    private fun initVadModel() {
        val type = 0
        Timber.d("选择VAD模型类型 ${type}")
        val config = getVadModelConfig(type)
        
        // 修改VAD模型文件路径
        if (config != null) {
            config.sileroVadModelConfig.model = "silero_vad.onnx"
            Timber.d("VAD模型路径已修改为: ${config.sileroVadModelConfig.model}")
        }

        vad = Vad(
            assetManager = context.assets,
            config = config!!,
        )
    }
    
    /**
     * 初始化离线识别器，与MainActivity.kt中的initOfflineRecognizer方法对应
     */
    private fun initOfflineRecognizer() {
        // 选择模型类型
        val asrModelType = 0
        val asrRuleFsts: String? = null
        Timber.d("选择ASR模型类型 ${asrModelType}")

        val config = OfflineRecognizerConfig(
            featConfig = getFeatureConfig(sampleRate = sampleRateInHz, featureDim = featureDim),
            modelConfig = getOfflineModelConfig(type = asrModelType)!!,
        )
        if (asrRuleFsts != null) {
            config.ruleFsts = asrRuleFsts
        }

        offlineRecognizer = OfflineRecognizer(
            assetManager = context.assets,
            config = config,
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
            
            // 重置状态
            lastText = ""
            idx = 0
            
            // 重置VAD - 确保在后台线程执行
            withContext(Dispatchers.IO) {
                vad.reset()
            }
            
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
     * 与MainActivity.kt中processSamples方法处理方式完全相同
     * 但确保所有耗时操作都在后台线程执行
     */
    override fun processAudioSamples(samples: FloatArray): String? {
        if (!isListeningFlag || !this::offlineRecognizer.isInitialized || !this::vad.isInitialized) return null
        
        try {
            // 将音频样本传给VAD进行处理 - 这是一个同步操作，但应该很快
            vad.acceptWaveform(samples)
            var result: String? = null
            // 处理VAD检测到的语音片段
            while(!vad.empty()) {
                val segment = vad.front()
                
                // 使用协程异步处理识别，避免阻塞主线程
                coroutineScope.launch {
                    val text = runSecondPass(segment.samples)
                    if (text.isNotBlank()) {
                        // 更新最后识别的文本
                        lastText = "${lastText}\n${idx}: ${text}"
                        idx += 1
                        
                        // 发送识别结果
                        val recognitionResult = RecognitionResult(
                            text = text,
                            confidence = 0.9f,
                            isFinal = true
                        )
                        recognitionChannel.trySend(recognitionResult)
                        
                        Timber.d("识别结果: $text")
                    }
                }
                
                // 移除已处理的片段
                vad.pop()
                
                // 返回识别状态（是否有语音）
                result = if (vad.isSpeechDetected()) "语音检测中..." else null
            }
            
            return result
            
        } catch (e: Exception) {
            Timber.e(e, "处理音频样本异常: ${e.message}")
            e.printStackTrace()
            return null
        }
    }
    
    /**
     * 运行语音识别，与MainActivity.kt中的runSecondPass方法完全相同
     * 此方法已在协程中调用，所以是在后台线程执行的
     */
    private fun runSecondPass(samples: FloatArray): String {
        try {
            // 创建流并进行识别
            val stream = offlineRecognizer.createStream()
            
            // 接受音频波形
            stream.acceptWaveform(samples, sampleRateInHz)
            
            // 解码
            offlineRecognizer.decode(stream)
            
            // 获取结果
            val result = offlineRecognizer.getResult(stream)
            
            // 释放流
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
            
            // 清空结果
            lastText = ""
            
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
            
            // 清空结果
            lastText = ""
            
            // 在后台线程中释放资源
            coroutineScope.launch(Dispatchers.IO) {
                // 释放离线识别器
                try {
                    if (this@SherpaRecognizer::offlineRecognizer.isInitialized) {
                        offlineRecognizer.release()
                        Timber.d("Sherpa-ONNX离线识别器已释放")
                    }
                } catch (e: Exception) {
                    Timber.e(e, "释放Sherpa-ONNX离线识别器失败: ${e.message}")
                }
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
        }
    }
} 
