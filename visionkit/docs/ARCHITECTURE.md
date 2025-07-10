# AI Vision Library 架构说明

## 🏗️ 总体架构

AI Vision Library 采用现代Android架构模式，基于MVVM + Clean Architecture设计，确保代码的可维护性、可测试性和可扩展性。

```
┌─────────────────────────────────────────────────────────────┐
│                    Presentation Layer                       │
│  ┌─────────────────┐  ┌─────────────────┐  ┌──────────────┐ │
│  │  Compose UI     │  │   ViewModel     │  │   Activity   │ │
│  │   Components    │  │                 │  │              │ │
│  └─────────────────┘  └─────────────────┘  └──────────────┘ │
└─────────────────────────────────────────────────────────────┘
                               │
┌─────────────────────────────────────────────────────────────┐
│                    Domain Layer                             │
│  ┌─────────────────┐  ┌─────────────────┐  ┌──────────────┐ │
│  │   Interfaces    │  │   Data Models   │  │   Use Cases  │ │
│  │   (Abstract)    │  │   (Pure Kotlin) │  │   (Future)   │ │
│  └─────────────────┘  └─────────────────┘  └──────────────┘ │
└─────────────────────────────────────────────────────────────┘
                               │
┌─────────────────────────────────────────────────────────────┐
│                     Data Layer                              │
│  ┌─────────────────┐  ┌─────────────────┐  ┌──────────────┐ │
│  │   Detectors     │  │   MediaPipe     │  │    Assets    │ │
│  │ Implementation  │  │      SDK        │  │   (Models)   │ │
│  └─────────────────┘  └─────────────────┘  └──────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

## 📁 代码结构

```
visionkit/
├── src/main/
│   ├── assets/                          # AI模型文件
│   │   ├── efficientdet-lite0.tflite    # 物体检测模型(轻量)
│   │   ├── efficientdet-lite2.tflite    # 物体检测模型(高精度)
│   │   ├── gesture_recognizer.task      # 手势识别模型
│   │   └── face_detection_short_range.tflite # 人脸检测模型
│   │
│   └── java/com/airobot/aivision/
│       ├── core/                        # 🔴 核心层 (Domain)
│       │   ├── BaseDetector.kt          # 抽象基类和接口定义
│       │   ├── VisionResult.kt          # 统一数据模型
│       │   └── VisionDetectorFactory.kt # 工厂模式实现
│       │
│       ├── detectors/                   # 🟡 检测器层 (Data)
│       │   ├── ObjectDetector.kt        # 物体检测实现
│       │   ├── GestureDetector.kt       # 手势识别实现
│       │   └── FaceDetector.kt          # 人脸检测实现
│       │
│       ├── viewmodel/                   # 🟢 视图模型层 (Presentation)
│       │   └── VisionViewModel.kt       # MVVM ViewModel
│       │
│       └── compose/                     # 🔵 UI组件层 (Presentation)
│           └── VisionCameraView.kt      # Compose相机组件
│
├── docs/                                # 📚 文档目录
│   ├── MERGE_GUIDE.md                   # 合并指引
│   ├── QUICK_START.md                   # 快速开始
│   ├── ARCHITECTURE.md                  # 架构说明(本文件)
│   └── API_REFERENCE.md                 # API参考
│
├── build.gradle                         # 构建配置
└── README.md                           # 库说明文档
```

## 🎯 设计模式

### 1. 工厂模式 (Factory Pattern)

**VisionDetectorFactory** 负责创建不同类型的检测器：

```kotlin
object VisionDetectorFactory {
    fun createObjectDetector(context: Context, ...): ObjectDetector
    fun createGestureDetector(context: Context, ...): GestureDetector  
    fun createFaceDetector(context: Context, ...): FaceDetector
    
    fun createDetector(detectionType: DetectionType, ...): VisionDetector
}
```

**优点**：
- 统一创建接口
- 隐藏复杂的初始化逻辑
- 便于扩展新的检测器类型

### 2. 策略模式 (Strategy Pattern)

不同的检测器实现相同的 **VisionDetector** 接口：

```kotlin
interface VisionDetector {
    suspend fun initialize(): Result<Unit>
    suspend fun detectImage(bitmap: Bitmap): Result<VisionResult>
    suspend fun detectVideo(videoUri: Uri): Flow<VisionResult>
    suspend fun detectLiveStream(imageProxy: ImageProxy): Result<VisionResult>
}
```

**优点**：
- 算法可互换
- 运行时切换检测类型
- 符合开闭原则

### 3. 观察者模式 (Observer Pattern)

通过 **DetectorListener** 实现异步结果通知：

```kotlin
interface DetectorListener {
    fun onResults(result: VisionResult)
    fun onError(error: String, cause: Throwable?)
    fun onStateChanged(state: DetectorState)
}
```

**优点**：
- 解耦检测器和UI
- 支持多个观察者
- 异步处理结果

### 4. 状态模式 (State Pattern)

**DetectorState** 封装检测器的不同状态：

```kotlin
sealed class DetectorState {
    object Uninitialized : DetectorState()
    object Initializing : DetectorState()
    object Ready : DetectorState()
    object Processing : DetectorState()
    data class Error(val message: String, val cause: Throwable?) : DetectorState()
}
```

**优点**：
- 明确的状态管理
- 防止无效操作
- 便于UI状态展示

## 🔄 数据流

### 1. 初始化流程

```mermaid
sequenceDiagram
    participant UI as UI Layer
    participant VM as ViewModel
    participant Factory as Factory
    participant Detector as Detector
    participant MP as MediaPipe
    
    UI->>VM: initializeObjectDetector()
    VM->>Factory: createObjectDetector()
    Factory->>Detector: new ObjectDetector()
    Detector->>MP: createFromOptions()
    MP-->>Detector: detector instance
    Detector-->>Factory: detector
    Factory-->>VM: detector
    VM->>Detector: initialize()
    Detector-->>VM: Result.success()
    VM-->>UI: DetectorState.Ready
```

### 2. 检测流程

```mermaid
sequenceDiagram
    participant Camera as Camera
    participant UI as VisionCameraView
    participant Detector as Detector
    participant MP as MediaPipe
    participant VM as ViewModel
    
    Camera->>UI: ImageProxy
    UI->>Detector: detectLiveStream()
    Detector->>MP: detectAsync()
    MP-->>Detector: ObjectDetectionResult
    Detector->>Detector: convertToVisionResult()
    Detector-->>VM: onResults(VisionResult)
    VM-->>UI: StateFlow update
    UI-->>UI: re-compose with results
```

## 🧩 核心组件详解

### 1. VisionDetector 接口

**职责**：定义所有检测器的统一接口

**关键方法**：
- `initialize()`: 异步初始化，支持GPU回退
- `detectImage()`: 单张图片检测
- `detectVideo()`: 视频文件检测，返回Flow
- `detectLiveStream()`: 实时流检测
- `updateConfig()`: 动态配置更新

**设计亮点**：
- 使用 `Result<T>` 进行错误处理
- 支持协程和Flow
- 配置可热更新

### 2. VisionResult 数据模型

**职责**：统一的检测结果格式

```kotlin
data class VisionResult(
    val detections: List<Detection>,      // 检测结果列表
    val inferenceTime: Long,              // 推理时间
    val inputImageWidth: Int,             // 输入图像宽度
    val inputImageHeight: Int,            // 输入图像高度
    val timestamp: Long                   // 时间戳
)

data class Detection(
    val boundingBox: RectF,               // 边界框
    val categories: List<Category>,       // 分类信息
    val confidence: Float,                // 置信度
    val keyPoints: List<KeyPoint>         // 关键点(可选)
)
```

**设计亮点**：
- 支持Parcelable序列化
- 统一的坐标系统
- 扩展性良好的结构

### 3. VisionViewModel

**职责**：管理检测器生命周期和状态

**核心功能**：
- 检测器创建和切换
- 状态管理 (StateFlow)
- 配置更新
- 性能统计
- 错误处理

**状态管理**：
```kotlin
class VisionViewModel : ViewModel() {
    private val _detectorState = MutableStateFlow<DetectorState>(...)
    val detectorState: StateFlow<DetectorState> = _detectorState.asStateFlow()
    
    private val _detectionResults = MutableStateFlow<VisionResult?>(null)
    val detectionResults: StateFlow<VisionResult?> = _detectionResults.asStateFlow()
}
```

### 4. VisionCameraView Compose组件

**职责**：提供开箱即用的相机UI组件

**功能特性**：
- 自动权限管理
- 相机生命周期管理
- 实时检测结果显示
- 自定义覆盖层支持

**使用示例**：
```kotlin
VisionCameraView(
    detector = detector,
    onResults = { result -> /* 处理结果 */ },
    onError = { error, cause -> /* 处理错误 */ },
    enableOverlay = true,
    overlayContent = { result -> CustomOverlay(result) }
)
```

## ⚡ 性能优化策略

### 1. 内存管理

**模型加载优化**：
- 延迟加载：需要时才加载模型
- 单例模式：同类型检测器复用实例
- 及时释放：onDestroy时释放资源

**代码实现**：
```kotlin
class ObjectDetector {
    private var mpObjectDetector: MPObjectDetector? = null
    
    override suspend fun release() {
        mpObjectDetector?.close()
        mpObjectDetector = null
        _detectorState.value = DetectorState.Uninitialized
    }
}
```

### 2. 推理优化

**硬件加速策略**：
```kotlin
// GPU优先，失败时自动回退CPU
try {
    baseOptionsBuilder.setDelegate(Delegate.GPU)
    detector = MPObjectDetector.createFromOptions(context, options)
} catch (e: Exception) {
    Log.w(TAG, "GPU failed, fallback to CPU")
    baseOptionsBuilder.setDelegate(Delegate.CPU)
    detector = MPObjectDetector.createFromOptions(context, options)
}
```

**批处理优化**：
- 视频检测时按时间间隔采样
- 实时流使用KEEP_ONLY_LATEST策略

### 3. UI性能

**Compose优化**：
- 使用 `remember` 缓存状态
- `LaunchedEffect` 处理副作用
- `StateFlow` 避免过度重组

**相机优化**：
- 合适的预览尺寸
- 后台线程处理图像
- 及时关闭ImageProxy

## 🔧 扩展性设计

### 1. 添加新检测器

实现VisionDetector接口：

```kotlin
class PoseDetector(
    context: Context,
    config: DetectorConfig
) : BaseVisionDetector(context, config) {
    
    override suspend fun initialize(): Result<Unit> {
        // 实现初始化逻辑
    }
    
    override suspend fun detectImage(bitmap: Bitmap): Result<VisionResult> {
        // 实现图像检测
    }
    
    // 其他方法实现...
}
```

在Factory中注册：
```kotlin
object VisionDetectorFactory {
    fun createPoseDetector(context: Context, ...): PoseDetector {
        // 创建逻辑
    }
    
    fun createDetector(detectionType: DetectionType, ...): VisionDetector {
        return when (detectionType) {
            // 现有类型...
            DetectionType.POSE_DETECTION -> createPoseDetector(...)
        }
    }
}
```

### 2. 自定义数据模型

扩展Category或KeyPoint：
```kotlin
data class ExtendedCategory(
    val label: String,
    val displayName: String,
    val score: Float,
    val customField: String  // 自定义字段
) : Category
```

### 3. 自定义UI组件

继承或组合VisionCameraView：
```kotlin
@Composable
fun CustomVisionView(
    detector: VisionDetector,
    customOverlay: @Composable (VisionResult?) -> Unit
) {
    VisionCameraView(
        detector = detector,
        overlayContent = customOverlay
    )
}
```

## 📊 依赖关系

### 外部依赖

| 库名称 | 版本 | 用途 |
|--------|------|------|
| MediaPipe | 0.10.0 | AI推理引擎 |
| Compose BOM | 2022.10.00 | UI框架 |
| CameraX | 1.1.0 | 相机API |
| Coroutines | 1.6.4 | 异步处理 |

### 内部依赖关系

```
VisionCameraView
    ↓
VisionViewModel  
    ↓
VisionDetectorFactory
    ↓
ObjectDetector/GestureDetector/FaceDetector
    ↓
BaseVisionDetector
    ↓
VisionDetector Interface
```

## 🧪 测试策略

### 1. 单元测试

**测试范围**：
- 数据模型序列化/反序列化
- 工厂方法创建逻辑
- 配置验证逻辑
- 结果转换逻辑

### 2. 集成测试

**测试范围**：
- 检测器初始化流程
- MediaPipe集成
- 错误处理机制

### 3. UI测试

**测试范围**：
- 权限请求流程
- 相机生命周期
- 状态变化响应

## 🔒 安全考虑

### 1. 权限管理
- 最小权限原则
- 运行时权限检查
- 优雅的权限拒绝处理

### 2. 数据安全
- 本地模型推理，无网络传输
- 图像数据不持久化
- 及时释放内存中的图像

### 3. 错误处理
- 完善的异常捕获
- 错误信息不泄露敏感数据
- 优雅降级机制

## 🚀 未来规划

### 1. 功能扩展
- [ ] 姿态检测 (Pose Detection)
- [ ] 文字识别 (OCR)
- [ ] 分割任务 (Segmentation)
- [ ] 自定义模型支持

### 2. 性能优化
- [ ] 模型量化
- [ ] 边缘设备优化
- [ ] 内存池管理
- [ ] 批处理优化

### 3. 易用性提升
- [ ] 可视化调试工具
- [ ] 性能分析器
- [ ] 配置向导
- [ ] 更多预设模板

这个架构设计确保了AI Vision Library的高质量、高性能和高可维护性，为AI机器人应用提供了坚实的技术基础。 