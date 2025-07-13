# AI Vision Library

一个基于 MediaPipe 的多功能 AI 视觉识别库，支持人脸检测和手势识别，采用 MVVM 架构和 Jetpack Compose。

## 功能特性

- 🎭 **人脸检测**：高精度人脸检测与关键点识别
- 🤏 **手势识别**：21种手势识别（点赞、握拳、胜利手势等）
- 🔍 **物体检测**：80种常见物体识别（人、车、动物、家具等）
- 📱 **实时识别**：支持摄像头实时流、视频文件、静态图片
- ⚡ **硬件加速**：CPU/GPU 推理支持，自动降级
- 🏗️ **MVVM架构**：现代 Android 架构模式
- 🎨 **Compose UI**：原生 Jetpack Compose 组件
- 🔧 **灵活配置**：可配置置信度、推理硬件等参数

## 快速开始

### 1. 添加依赖

在你的 `build.gradle` 中添加：

```gradle
dependencies {
    implementation 'com.airobot:aivision:1.0.0'
}
```

### 2. 基础用法

#### 使用 ViewModel（推荐）

```kotlin
class MainActivity : ComponentActivity() {
    private val visionViewModel: VisionViewModel by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            AIVisionDemo()
        }
    }
    
    @Composable
    fun AIVisionDemo() {
        val context = LocalContext.current
        val detectionResults by visionViewModel.detectionResults.collectAsState()
        val detectorState by visionViewModel.detectorState.collectAsState()
        
        Column {
            // 初始化手势识别器
            Button(
                onClick = {
                    visionViewModel.initializeGestureDetector(
                        context = context,
                        delegateType = DelegateType.CPU
                    )
                }
            ) {
                Text("启动手势识别")
            }
            
            // 初始化人脸检测器
            Button(
                onClick = {
                    visionViewModel.initializeFaceDetector(
                        context = context,
                        delegateType = DelegateType.GPU
                    )
                }
            ) {
                Text("启动人脸检测")
            }
            
            // 初始化物体检测器
            Button(
                onClick = {
                    visionViewModel.initializeObjectDetector(
                        context = context,
                        delegateType = DelegateType.GPU
                    )
                }
            ) {
                Text("启动物体检测")
            }
            
            // 显示相机视图
            if (detectorState is DetectorState.Ready) {
                visionViewModel.getCurrentDetector()?.let { detector ->
                    VisionCameraView(
                        detector = detector,
                        onResults = { result ->
                            // 处理识别结果
                            println("检测到 ${result.detections.size} 个对象")
                        },
                        onError = { error, _ ->
                            println("识别错误: $error")
                        }
                    )
                }
            }
        }
    }
}
```

#### 直接使用检测器

```kotlin
// 创建手势识别器
val gestureDetector = VisionDetectorFactory.createGestureDetector(
    context = this,
    handDetectionConfidence = 0.6f,
    delegateType = DelegateType.CPU
)

// 创建物体检测器
val objectDetector = VisionDetectorFactory.createObjectDetector(
    context = this,
    threshold = 0.5f,
    maxResults = 5,
    delegateType = DelegateType.GPU
)

// 初始化
gestureDetector.initialize()

// 设置监听器
gestureDetector.setListener(object : DetectorListener {
    override fun onResults(result: VisionResult) {
        result.detections.forEach { detection ->
            detection.categories.forEach { category ->
                println("识别到手势: ${category.displayName} (${category.score})")
            }
        }
    }
    
    override fun onError(error: String, cause: Throwable?) {
        println("识别错误: $error")
    }
})

// 处理图片
val bitmap = loadBitmapFromAssets("test_image.jpg")
val result = gestureDetector.detectImage(bitmap)
```

### 3. 高级配置

#### 自定义检测器配置

```kotlin
val config = DetectorConfig(
    detectionType = DetectionType.GESTURE_RECOGNITION,
    runningMode = RunningMode.LIVE_STREAM,
    delegateType = DelegateType.GPU,
    confidence = 0.7f,
    maxResults = 2,
    enableKeypoints = true,
    extraConfigs = mutableMapOf(
        "handTrackingConfidence" to 0.6f,
        "handPresenceConfidence" to 0.8f
    )
)

val detector = GestureDetector(context, config)
```

#### 切换检测类型

```kotlin
// 使用 ViewModel 切换
visionViewModel.switchDetector(
    context = context,
    detectionType = DetectionType.FACE_DETECTION,
    delegateType = DelegateType.GPU
)

// 调整置信度
visionViewModel.adjustConfidence(0.8f)

// 手势识别特定配置
visionViewModel.adjustGestureConfig(
    handDetectionConfidence = 0.7f,
    handTrackingConfidence = 0.6f,
    handPresenceConfidence = 0.8f
)

// 物体检测特定配置
visionViewModel.adjustObjectDetectionConfig(
    threshold = 0.6f,
    maxResults = 3,
    modelType = ObjectDetector.ModelType.EFFICIENTDET_LITE2
)
```

## 支持的手势

| 手势 | 标识符 | 图标 |
|------|--------|------|
| 点赞 | Thumb_Up | 👍 |
| 点踩 | Thumb_Down | 👎 |
| 胜利手势 | Victory | ✌️ |
| 握拳 | Closed_Fist | ✊ |
| 张开手掌 | Open_Palm | 🖐️ |
| 我爱你 | ILoveYou | 🤟 |
| 指向上方 | Pointing_Up | ☝️ |

## 支持的物体检测类别

| 类别 | 中文名称 | 类别 | 中文名称 |
|------|----------|------|----------|
| person | 人 | bicycle | 自行车 |
| car | 汽车 | motorcycle | 摩托车 |
| airplane | 飞机 | bus | 公交车 |
| train | 火车 | truck | 卡车 |
| boat | 船 | cat | 猫 |
| dog | 狗 | horse | 马 |
| sheep | 羊 | cow | 牛 |
| elephant | 大象 | bear | 熊 |
| zebra | 斑马 | giraffe | 长颈鹿 |
| chair | 椅子 | couch | 沙发 |
| bed | 床 | tv | 电视 |
| laptop | 笔记本电脑 | mouse | 鼠标 |
| keyboard | 键盘 | cell phone | 手机 |
| book | 书 | clock | 时钟 |

*以上仅列出部分常见类别，完整支持80种COCO数据集标准物体类别*

## 架构设计

```
visionkit/
├── core/                    # 核心接口和数据模型
│   ├── BaseDetector.kt     # 检测器基类
│   ├── VisionResult.kt     # 统一结果模型
│   └── VisionDetectorFactory.kt # 检测器工厂
├── detectors/              # 具体检测器实现
│   ├── FaceDetector.kt    # 人脸检测器
│   ├── GestureDetector.kt # 手势识别器
│   └── ObjectDetector.kt  # 物体检测器
├── viewmodel/              # MVVM ViewModel
│   └── VisionViewModel.kt # 统一视图模型
└── compose/                # Compose UI 组件
    └── VisionCameraView.kt # 相机视图组件
```

## 性能优化

### 推理硬件选择

- **人脸检测**：推荐使用 GPU（更快的推理速度）
- **手势识别**：推荐使用 CPU（更稳定，GPU可能有兼容性问题）
- **物体检测**：推荐使用 GPU（模型较大，GPU加速效果明显）

### 性能监控

```kotlin
// 获取性能统计
val stats by visionViewModel.performanceStats.collectAsState()
println("平均推理时间: ${stats.averageInferenceTime}ms")
println("FPS: ${stats.fps}")

// 重置统计
visionViewModel.resetPerformanceStats()
```

## 线程安全

所有检测器操作都是线程安全的，内部使用协程处理：

```kotlin
viewModelScope.launch {
    val result = detector.detectImage(bitmap)
    // 处理结果
}
```

## 错误处理

```kotlin
// 监听错误状态
val errorState by visionViewModel.errorState.collectAsState()
errorState?.let { error ->
    // 显示错误信息
    Snackbar.make(view, error, Snackbar.LENGTH_LONG).show()
    
    // 清除错误状态
    visionViewModel.clearError()
}
```

## 生命周期管理

```kotlin
class MyFragment : Fragment() {
    private lateinit var detector: VisionDetector
    
    override fun onDestroy() {
        super.onDestroy()
        // 自动释放资源
        detector.release()
    }
}
```

## 📚 完整文档

为了帮助您更好地使用 AI Vision Library，我们准备了完整的文档：

- **[📖 文档中心](./docs/README.md)** - 所有文档的入口
- **[🚀 快速开始](./docs/QUICK_START.md)** - 5分钟上手指南
- **[🔧 合并指引](./docs/MERGE_GUIDE.md)** - 详细的集成步骤
- **[🏗️ 架构说明](./docs/ARCHITECTURE.md)** - 技术架构详解

### 文档导航建议

- **新手用户**: 从 [快速开始指南](./docs/QUICK_START.md) 开始
- **集成项目**: 查看 [合并指引文档](./docs/MERGE_GUIDE.md)
- **深入了解**: 阅读 [架构说明文档](./docs/ARCHITECTURE.md)

## 许可证

MIT License

## 联系我们

如有问题请提交 Issue 或联系开发团队。 