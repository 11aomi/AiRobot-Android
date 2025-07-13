package com.airobot.aivision.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airobot.aivision.core.*
import com.airobot.aivision.detectors.FaceDetector
import com.airobot.aivision.detectors.GestureDetector
import com.airobot.aivision.detectors.ObjectDetector
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * AI视觉识别ViewModel
 */
class VisionViewModel : ViewModel() {
    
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
    
    // 当前检测类型
    private val _currentDetectionType = MutableStateFlow<DetectionType?>(null)
    val currentDetectionType: StateFlow<DetectionType?> = _currentDetectionType.asStateFlow()
    
    /**
     * 初始化人脸检测器
     */
    fun initializeFaceDetector(
        context: Context,
        confidence: Float = 0.5f,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ) {
        viewModelScope.launch {
            try {
                val config = DetectorConfig(
                    detectionType = DetectionType.FACE_DETECTION,
                    runningMode = runningMode,
                    delegateType = delegateType,
                    confidence = confidence
                )
                
                _currentConfig.value = config
                _currentDetectionType.value = DetectionType.FACE_DETECTION
                
                val detector = FaceDetector.create(context, confidence, delegateType, runningMode)
                
                initializeDetector(detector)
                
            } catch (e: Exception) {
                _errorState.value = "创建人脸检测器失败: ${e.message}"
            }
        }
    }
    
    /**
     * 初始化手势识别器
     */
    fun initializeGestureDetector(
        context: Context,
        handDetectionConfidence: Float = 0.5f,
        handTrackingConfidence: Float = 0.5f,
        handPresenceConfidence: Float = 0.5f,
        delegateType: DelegateType = DelegateType.CPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ) {
        viewModelScope.launch {
            try {
                val detector = GestureDetector.create(
                    context = context,
                    handDetectionConfidence = handDetectionConfidence,
                    handTrackingConfidence = handTrackingConfidence,
                    handPresenceConfidence = handPresenceConfidence,
                    delegateType = delegateType,
                    runningMode = runningMode
                )
                
                _currentConfig.value = detector.config
                _currentDetectionType.value = DetectionType.GESTURE_RECOGNITION
                
                initializeDetector(detector)
                
            } catch (e: Exception) {
                _errorState.value = "创建手势识别器失败: ${e.message}"
            }
        }
    }
    
    /**
     * 初始化物体检测器
     */
    fun initializeObjectDetector(
        context: Context,
        threshold: Float = 0.5f,
        maxResults: Int = 3,
        modelType: ObjectDetector.ModelType = ObjectDetector.ModelType.EFFICIENTDET_LITE0,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ) {
        viewModelScope.launch {
            try {
                val detector = ObjectDetector.create(
                    context = context,
                    threshold = threshold,
                    maxResults = maxResults,
                    modelType = modelType,
                    delegateType = delegateType,
                    runningMode = runningMode
                )
                
                _currentConfig.value = detector.config
                _currentDetectionType.value = DetectionType.OBJECT_DETECTION
                
                initializeDetector(detector)
                
            } catch (e: Exception) {
                _errorState.value = "创建物体检测器失败: ${e.message}"
            }
        }
    }
    
    /**
     * 通用检测器初始化
     */
    private suspend fun initializeDetector(detector: VisionDetector) {
        // 释放当前检测器
        currentDetector?.release()
        
        // 设置监听器
        when (detector) {
            is FaceDetector -> detector.setListener(createDetectorListener())
            is GestureDetector -> detector.setListener(createDetectorListener())
            is ObjectDetector -> detector.setListener(createDetectorListener())
        }
        
        val initResult = detector.initialize()
        if (initResult.isSuccess) {
            currentDetector = detector
            _errorState.value = null
        } else {
            _errorState.value = "初始化检测器失败: ${initResult.exceptionOrNull()?.message}"
        }
    }
    
    /**
     * 创建检测器监听器
     */
    private fun createDetectorListener() = object : DetectorListener {
        override fun onResults(result: VisionResult) {
            _detectionResults.value = result
            updatePerformanceStats(result.inferenceTime)
        }
        
        override fun onError(error: String, cause: Throwable?) {
            _errorState.value = error
        }
        
        override fun onStateChanged(state: DetectorState) {
            _detectorState.value = state
        }
    }
    
    /**
     * 切换检测器类型
     */
    fun switchDetector(
        context: Context,
        detectionType: DetectionType,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ) {
        when (detectionType) {
            DetectionType.FACE_DETECTION -> {
                initializeFaceDetector(context, 0.5f, delegateType, runningMode)
            }
            DetectionType.GESTURE_RECOGNITION -> {
                initializeGestureDetector(context, 0.5f, 0.5f, 0.5f, delegateType, runningMode)
            }
            DetectionType.OBJECT_DETECTION -> {
                initializeObjectDetector(context, 0.5f, 3, ObjectDetector.ModelType.EFFICIENTDET_LITE0, delegateType, runningMode)
            }
            else -> {
                _errorState.value = "暂不支持的检测类型: $detectionType"
            }
        }
    }
    
    /**
     * 更新检测器配置
     */
    fun updateConfig(newConfig: DetectorConfig) {
        viewModelScope.launch {
            currentDetector?.let { detector ->
                val result = detector.updateConfig(newConfig)
                if (result.isSuccess) {
                    _currentConfig.value = newConfig
                    _errorState.value = null
                } else {
                    _errorState.value = "更新配置失败: ${result.exceptionOrNull()?.message}"
                }
            }
        }
    }
    
    /**
     * 切换推理硬件
     */
    fun switchDelegate(delegateType: DelegateType) {
        currentConfig.value?.let { config ->
            val newConfig = config.copy(delegateType = delegateType)
            updateConfig(newConfig)
        }
    }
    
    /**
     * 调整置信度阈值
     */
    fun adjustConfidence(confidence: Float) {
        currentConfig.value?.let { config ->
            val newConfig = config.copy(confidence = confidence)
            updateConfig(newConfig)
        }
    }
    
    /**
     * 调整手势识别特定配置
     */
    fun adjustGestureConfig(
        handDetectionConfidence: Float? = null,
        handTrackingConfidence: Float? = null,
        handPresenceConfidence: Float? = null
    ) {
        currentConfig.value?.let { config ->
            if (config.detectionType == DetectionType.GESTURE_RECOGNITION) {
                val newExtraConfigs = config.extraConfigs.toMutableMap()
                handTrackingConfidence?.let { newExtraConfigs["handTrackingConfidence"] = it }
                handPresenceConfidence?.let { newExtraConfigs["handPresenceConfidence"] = it }
                
                val newConfig = config.copy(
                    confidence = handDetectionConfidence ?: config.confidence,
                    extraConfigs = newExtraConfigs
                )
                updateConfig(newConfig)
            }
        }
    }
    
    /**
     * 调整物体检测特定配置
     */
    fun adjustObjectDetectionConfig(
        threshold: Float? = null,
        maxResults: Int? = null,
        modelType: ObjectDetector.ModelType? = null
    ) {
        currentConfig.value?.let { config ->
            if (config.detectionType == DetectionType.OBJECT_DETECTION) {
                val newExtraConfigs = config.extraConfigs.toMutableMap()
                modelType?.let { newExtraConfigs["modelType"] = it.name }
                
                val newConfig = config.copy(
                    confidence = threshold ?: config.confidence,
                    maxResults = maxResults ?: config.maxResults,
                    extraConfigs = newExtraConfigs
                )
                updateConfig(newConfig)
            }
        }
    }
    
    /**
     * 获取当前检测器
     */
    fun getCurrentDetector(): VisionDetector? = currentDetector
    
    /**
     * 检查是否支持GPU
     */
    fun isGpuSupported(): Boolean {
        return currentConfig.value?.delegateType == DelegateType.GPU && 
               detectorState.value !is DetectorState.Error
    }
    
    /**
     * 获取当前FPS
     */
    fun getCurrentFps(): Float = performanceStats.value.fps
    
    /**
     * 清除错误状态
     */
    fun clearError() {
        _errorState.value = null
    }
    
    /**
     * 重置性能统计
     */
    fun resetPerformanceStats() {
        _performanceStats.value = PerformanceStats()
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
    
    override fun onCleared() {
        super.onCleared()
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
 * UI状态数据类
 */
data class VisionUiState(
    val detectionResult: VisionResult? = null,
    val detectorState: DetectorState = DetectorState.Uninitialized,
    val error: String? = null,
    val config: DetectorConfig? = null,
    val performanceStats: PerformanceStats = PerformanceStats(),
    val isLoading: Boolean = false
) 