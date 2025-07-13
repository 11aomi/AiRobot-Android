package com.airobot.aivision.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airobot.aivision.core.*
import com.airobot.aivision.detectors.FaceDetector
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * AI视觉识别ViewModel - 基于app模块成功验证的架构，增强调试和性能追踪能力
 */
class VisionViewModel : ViewModel() {
    
    companion object {
        private const val TAG = "VisionViewModel"
    }
    
    private var currentDetector: VisionDetector? = null
    
    // 检测结果状态
    private val _detectionResults = MutableStateFlow<VisionResult?>(null)
    val detectionResults: StateFlow<VisionResult?> = _detectionResults.asStateFlow()
    
    // 检测器状态
    private val _detectorState = MutableStateFlow<DetectorState>(DetectorState.Uninitialized)
    val detectorState: StateFlow<DetectorState> = _detectorState.asStateFlow()
    
    // 错误状态
    private val _errorState = MutableStateFlow<String?>(null)
    val errorState: StateFlow<String?> = _errorState.asStateFlow()
    
    // 配置状态
    private val _currentConfig = MutableStateFlow<DetectorConfig?>(null)
    val currentConfig: StateFlow<DetectorConfig?> = _currentConfig.asStateFlow()
    
    // 性能统计
    private val _performanceStats = MutableStateFlow(PerformanceStats())
    val performanceStats: StateFlow<PerformanceStats> = _performanceStats.asStateFlow()
    
    // 调试信息
    private val _debugInfo = MutableStateFlow(DebugInfo())
    val debugInfo: StateFlow<DebugInfo> = _debugInfo.asStateFlow()
    
    /**
     * 初始化人脸检测器 - 增强版本，包含完整的错误处理和调试信息
     */
    fun initializeFaceDetector(
        context: Context,
        confidence: Float = 0.5f,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ) {
        viewModelScope.launch {
            try {
                Log.d(TAG, "开始初始化人脸检测器")
                Log.d(TAG, "参数: confidence=$confidence, delegate=$delegateType, mode=$runningMode")
                
                _detectorState.value = DetectorState.Initializing
                
                val config = DetectorConfig(
                    detectionType = DetectionType.FACE_DETECTION,
                    runningMode = runningMode,
                    delegateType = delegateType,
                    confidence = confidence
                )
                
                _currentConfig.value = config
                
                // 更新调试信息
                _debugInfo.value = _debugInfo.value.copy(
                    initializationStartTime = System.currentTimeMillis(),
                    targetDelegate = delegateType.name,
                    modelLoaded = false
                )
                
                val detector = FaceDetector.create(context, confidence, delegateType, runningMode)
                
                // 设置监听器
                detector.setListener(object : DetectorListener {
                    override fun onResults(result: VisionResult) {
                        _detectionResults.value = result
                        updatePerformanceStats(result.inferenceTime)
                        updateDebugInfo(result)
                    }
                    
                    override fun onError(error: String, cause: Throwable?) {
                        Log.e(TAG, "检测器错误: $error", cause)
                        _errorState.value = error
                        
                        // 更新调试信息
                        _debugInfo.value = _debugInfo.value.copy(
                            lastErrorMessage = error,
                            lastErrorTime = System.currentTimeMillis()
                        )
                    }
                    
                    override fun onStateChanged(state: DetectorState) {
                        Log.d(TAG, "检测器状态变化: $state")
                        _detectorState.value = state
                        
                        // 更新调试信息
                        when (state) {
                            is DetectorState.Ready -> {
                                _debugInfo.value = _debugInfo.value.copy(
                                    modelLoaded = true,
                                    initializationDuration = System.currentTimeMillis() - 
                                        _debugInfo.value.initializationStartTime
                                )
                            }
                            is DetectorState.Error -> {
                                _debugInfo.value = _debugInfo.value.copy(
                                    lastErrorMessage = state.message,
                                    lastErrorTime = System.currentTimeMillis()
                                )
                            }
                            else -> { /* 其他状态不需要特殊处理 */ }
                        }
                    }
                })
                
                val initResult = detector.initialize()
                if (initResult.isSuccess) {
                    currentDetector = detector
                    _errorState.value = null
                    Log.i(TAG, "人脸检测器初始化成功")
                } else {
                    val errorMessage = "初始化检测器失败: ${initResult.exceptionOrNull()?.message}"
                    _errorState.value = errorMessage
                    Log.e(TAG, errorMessage, initResult.exceptionOrNull())
                }
                
            } catch (e: Exception) {
                val errorMessage = "创建检测器失败: ${e.message}"
                _errorState.value = errorMessage
                Log.e(TAG, errorMessage, e)
                
                _debugInfo.value = _debugInfo.value.copy(
                    lastErrorMessage = errorMessage,
                    lastErrorTime = System.currentTimeMillis()
                )
            }
        }
    }
    
    /**
     * 更新检测器配置
     */
    fun updateConfig(newConfig: DetectorConfig) {
        viewModelScope.launch {
            currentDetector?.let { detector ->
                Log.d(TAG, "更新检测器配置: $newConfig")
                val result = detector.updateConfig(newConfig)
                if (result.isSuccess) {
                    _currentConfig.value = newConfig
                    _errorState.value = null
                    Log.i(TAG, "配置更新成功")
                } else {
                    val errorMessage = "更新配置失败: ${result.exceptionOrNull()?.message}"
                    _errorState.value = errorMessage
                    Log.e(TAG, errorMessage, result.exceptionOrNull())
                }
            } ?: run {
                Log.w(TAG, "检测器未初始化，无法更新配置")
            }
        }
    }
    
    /**
     * 切换推理硬件
     */
    fun switchDelegate(delegateType: DelegateType) {
        currentConfig.value?.let { config ->
            Log.d(TAG, "切换推理硬件到: $delegateType")
            val newConfig = config.copy(delegateType = delegateType)
            updateConfig(newConfig)
            
            // 更新调试信息
            _debugInfo.value = _debugInfo.value.copy(
                targetDelegate = delegateType.name,
                delegateSwitchCount = _debugInfo.value.delegateSwitchCount + 1
            )
        }
    }
    
    /**
     * 调整置信度阈值
     */
    fun adjustConfidence(confidence: Float) {
        currentConfig.value?.let { config ->
            Log.d(TAG, "调整置信度阈值到: $confidence")
            val newConfig = config.copy(confidence = confidence)
            updateConfig(newConfig)
        }
    }
    
    /**
     * 获取当前检测器
     */
    fun getCurrentDetector(): VisionDetector? = currentDetector
    
    /**
     * 清除错误状态
     */
    fun clearError() {
        _errorState.value = null
        Log.d(TAG, "错误状态已清除")
    }
    
    /**
     * 重置性能统计
     */
    fun resetPerformanceStats() {
        _performanceStats.value = PerformanceStats()
        _debugInfo.value = _debugInfo.value.copy(
            totalDetections = 0,
            successfulDetections = 0
        )
        Log.d(TAG, "性能统计已重置")
    }
    
    /**
     * 更新性能统计
     */
    private fun updatePerformanceStats(inferenceTime: Long) {
        val current = _performanceStats.value
        _performanceStats.value = current.copy(
            totalInferences = current.totalInferences + 1,
            totalInferenceTime = current.totalInferenceTime + inferenceTime,
            averageInferenceTime = (current.totalInferenceTime + inferenceTime) / (current.totalInferences + 1),
            lastInferenceTime = inferenceTime,
            minInferenceTime = if (current.minInferenceTime == 0L) inferenceTime 
                               else minOf(current.minInferenceTime, inferenceTime),
            maxInferenceTime = maxOf(current.maxInferenceTime, inferenceTime)
        )
    }
    
    /**
     * 更新调试信息
     */
    private fun updateDebugInfo(result: VisionResult) {
        val current = _debugInfo.value
        _debugInfo.value = current.copy(
            totalDetections = current.totalDetections + 1,
            successfulDetections = if (result.detections.isNotEmpty()) 
                current.successfulDetections + 1 else current.successfulDetections,
            lastDetectionTime = System.currentTimeMillis(),
            averageDetectionsPerSecond = calculateDetectionRate(current)
        )
    }
    
    /**
     * 计算检测频率
     */
    private fun calculateDetectionRate(debugInfo: DebugInfo): Float {
        val currentTime = System.currentTimeMillis()
        val timeSpan = currentTime - debugInfo.initializationStartTime
        return if (timeSpan > 0) {
            (debugInfo.totalDetections * 1000f) / timeSpan
        } else {
            0f
        }
    }
    
    /**
     * 获取详细的调试报告
     */
    fun getDebugReport(): String {
        val stats = _performanceStats.value
        val debug = _debugInfo.value
        val config = _currentConfig.value
        
        return buildString {
            appendLine("=== AI Vision 调试报告 ===")
            appendLine("时间: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(java.util.Date())}")
            appendLine()
            
            appendLine("检测器配置:")
            appendLine("  委托类型: ${config?.delegateType}")
            appendLine("  置信度阈值: ${config?.confidence}")
            appendLine("  运行模式: ${config?.runningMode}")
            appendLine("  模型路径: ${config?.modelPath ?: "默认"}")
            appendLine()
            
            appendLine("性能统计:")
            appendLine("  总推理次数: ${stats.totalInferences}")
            appendLine("  平均推理时间: ${stats.averageInferenceTime}ms")
            appendLine("  最小推理时间: ${stats.minInferenceTime}ms")
            appendLine("  最大推理时间: ${stats.maxInferenceTime}ms")
            appendLine("  平均FPS: ${String.format("%.1f", stats.fps)}")
            appendLine()
            
            appendLine("检测统计:")
            appendLine("  总检测次数: ${debug.totalDetections}")
            appendLine("  成功检测次数: ${debug.successfulDetections}")
            appendLine("  成功率: ${if (debug.totalDetections > 0) 
                String.format("%.1f%%", (debug.successfulDetections * 100f) / debug.totalDetections) 
                else "N/A"}")
            appendLine("  检测频率: ${String.format("%.1f", debug.averageDetectionsPerSecond)} 次/秒")
            appendLine()
            
            appendLine("系统信息:")
            appendLine("  初始化耗时: ${debug.initializationDuration}ms")
            appendLine("  委托切换次数: ${debug.delegateSwitchCount}")
            appendLine("  目标委托: ${debug.targetDelegate}")
            appendLine("  模型已加载: ${debug.modelLoaded}")
            
            if (debug.lastErrorMessage != null) {
                appendLine()
                appendLine("最近错误:")
                appendLine("  消息: ${debug.lastErrorMessage}")
                appendLine("  时间: ${java.text.SimpleDateFormat("HH:mm:ss").format(java.util.Date(debug.lastErrorTime))}")
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "ViewModel 正在清理")
        viewModelScope.launch {
            currentDetector?.release()
        }
    }
}

/**
 * 性能统计数据类
 */
data class PerformanceStats(
    val totalInferences: Long = 0,
    val totalInferenceTime: Long = 0,
    val averageInferenceTime: Long = 0,
    val lastInferenceTime: Long = 0,
    val minInferenceTime: Long = 0,
    val maxInferenceTime: Long = 0
) {
    val fps: Float
        get() = if (averageInferenceTime > 0) 1000f / averageInferenceTime else 0f
}

/**
 * 调试信息数据类
 */
data class DebugInfo(
    val initializationStartTime: Long = System.currentTimeMillis(),
    val initializationDuration: Long = 0,
    val totalDetections: Int = 0,
    val successfulDetections: Int = 0,
    val lastDetectionTime: Long = 0,
    val averageDetectionsPerSecond: Float = 0f,
    val delegateSwitchCount: Int = 0,
    val targetDelegate: String = "UNKNOWN",
    val modelLoaded: Boolean = false,
    val lastErrorMessage: String? = null,
    val lastErrorTime: Long = 0
)

/**
 * UI状态数据类
 */
data class VisionUiState(
    val detectionResult: VisionResult? = null,
    val detectorState: DetectorState = DetectorState.Uninitialized,
    val error: String? = null,
    val config: DetectorConfig? = null,
    val performanceStats: PerformanceStats = PerformanceStats(),
    val debugInfo: DebugInfo = DebugInfo(),
    val isLoading: Boolean = false
) {
    val isReady: Boolean
        get() = detectorState is DetectorState.Ready
        
    val hasError: Boolean
        get() = error != null || detectorState is DetectorState.Error
        
    val isInitializing: Boolean
        get() = detectorState is DetectorState.Initializing
} 