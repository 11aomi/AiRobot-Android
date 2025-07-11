# AI Vision Library 集成指南

这个 `aivision-library` 是基于 MediaPipe Face Detection 应用模块成功验证的架构构建的可重用库，专为 AI 机器人项目设计。

## 🎯 核心特性

- **✅ 基于成功验证的架构**: 完全基于 `@/app` 模块的成功相机初始化和检测逻辑
- **🔧 现代 MVVM + Compose**: 使用 StateFlow 和 Jetpack Compose 的响应式架构
- **📱 智能相机管理**: 自动前置/后置摄像头检测和切换，容错性强
- **⚡ GPU 自动回退**: GPU 不可用时自动切换到 CPU，确保兼容性
- **🐛 完整调试支持**: 实时性能监控、错误跟踪和详细日志
- **🔄 易于扩展**: 为未来的手势识别、物体检测等功能做好准备

## 📦 快速集成

### 1. 添加依赖

在你的项目的 `settings.gradle` 中：
```kotlin
include ':aivision-library'
```

在你的 app 模块的 `build.gradle` 中：
```kotlin
dependencies {
    implementation project(':aivision-library')
}
```

### 2. 最简单的使用

```kotlin
@Composable
fun MyVisionApp() {
    val viewModel: VisionViewModel = viewModel()
    val context = LocalContext.current
    
    // 初始化检测器
    LaunchedEffect(Unit) {
        viewModel.initializeFaceDetector(
            context = context,
            confidence = 0.5f,
            delegateType = DelegateType.GPU
        )
    }
    
    // 使用相机视图
    val detector = viewModel.getCurrentDetector()
    if (detector != null) {
        VisionCameraView(
            detector = detector,
            onResults = { result ->
                // 处理检测结果
                println("检测到 ${result.detections.size} 个人脸")
            }
        )
    }
}
```

## 🏗️ 架构说明

### 核心组件

1. **VisionDetector**: 通用检测器接口
2. **FaceDetector**: 人脸检测实现（基于 app 模块的成功逻辑）
3. **VisionViewModel**: 状态管理和生命周期处理
4. **VisionCameraView**: Compose 相机组件
5. **VisionDebugView**: 调试和性能监控界面

### 数据流

```
CameraX → ImageProxy → FaceDetector → VisionResult → StateFlow → UI
```

## 🎮 高级功能

### 调试界面

```kotlin
@Composable
fun MyDebugApp() {
    val viewModel: VisionViewModel = viewModel()
    var showDebug by remember { mutableStateOf(false) }
    
    if (showDebug) {
        VisionDebugView(
            viewModel = viewModel,
            onExportDebugReport = { report ->
                // 导出调试报告
                saveToFile(report)
            }
        )
    } else {
        // 相机界面
        VisionCameraView(detector = viewModel.getCurrentDetector()!!)
    }
}
```

### 自定义配置

```kotlin
// 高精度配置
viewModel.initializeFaceDetector(
    context = context,
    confidence = 0.8f,  // 更高的置信度
    delegateType = DelegateType.GPU,
    runningMode = RunningMode.LIVE_STREAM
)

// 性能优先配置
viewModel.initializeFaceDetector(
    context = context,
    confidence = 0.3f,  // 更低的置信度，更多检测
    delegateType = DelegateType.CPU,  // CPU 模式更稳定
    runningMode = RunningMode.LIVE_STREAM
)
```

### 动态配置调整

```kotlin
// 运行时切换委托
viewModel.switchDelegate(DelegateType.CPU)

// 调整置信度
viewModel.adjustConfidence(0.7f)

// 重置性能统计
viewModel.resetPerformanceStats()
```

## 🔧 基于 App 模块的改进

### 相机初始化逻辑
- ✅ 智能前置/后置摄像头检测
- ✅ 完整的错误处理和回退机制
- ✅ 设备兼容性检查
- ✅ 详细的调试日志

### GPU 回退机制
```kotlin
// 基于 app 模块的成功经验
try {
    // 尝试 GPU 初始化
    detector = createWithGPU()
} catch (e: Exception) {
    // 自动回退到 CPU
    detector = createWithCPU()
    notifyUser("GPU不可用，已切换到CPU模式")
}
```

### 实时性能监控
- 推理时间统计
- FPS 计算
- 成功率追踪
- 错误日志记录

## 📊 调试功能

### 实时监控
- **检测器状态**: 初始化、就绪、处理中、错误
- **性能统计**: 平均/最小/最大推理时间、FPS
- **检测统计**: 总次数、成功次数、成功率
- **错误跟踪**: 最近错误、错误时间

### 调试报告
```kotlin
val report = viewModel.getDebugReport()
println(report)
// 输出详细的性能和配置信息
```

## 🚀 机器人项目集成

### 后台运行
```kotlin
class RobotVisionService : LifecycleService() {
    private val viewModel = VisionViewModel()
    
    override fun onCreate() {
        super.onCreate()
        viewModel.initializeFaceDetector(
            context = this,
            confidence = 0.6f,
            delegateType = DelegateType.GPU
        )
        
        // 监听检测结果
        viewModel.detectionResults.collect { result ->
            result?.let { 
                robotController.handleFaceDetection(it)
            }
        }
    }
}
```

### 资源管理
```kotlin
// 智能资源管理 - 只在需要时启动
val detectionFlow = callbackFlow {
    val detector = createDetector()
    // 发送检测结果
    // 自动清理资源
}.shareIn(
    scope = scope,
    started = SharingStarted.WhileSubscribed(5000), // 5秒后自动停止
    replay = 1
)
```

## 📝 最佳实践

1. **权限管理**: VisionCameraView 自动处理相机权限
2. **生命周期**: ViewModel 自动管理检测器生命周期
3. **错误处理**: 提供详细的错误回调和自动恢复
4. **性能优化**: 优先使用 GPU，自动回退到 CPU
5. **调试**: 使用 VisionDebugView 进行问题排查

## 🔄 扩展支持

库架构设计为易于扩展：

```kotlin
// 未来添加手势识别
class GestureDetector : BaseVisionDetector {
    // 实现手势检测逻辑
}

// 统一接口
val gestureDetector: VisionDetector = GestureDetector(context, config)
```

## 📋 依赖清单

- MediaPipe Tasks Vision: 0.10.8
- Jetpack Compose BOM: 2024.02.00
- CameraX: 1.3.1
- Kotlin Coroutines: 1.7.3

## 🎯 总结

这个 `aivision-library` 完全基于原始 `@/app` 模块的成功验证架构，提供了：

- 🎯 **可靠性**: 经过实际测试验证的相机和检测逻辑
- 🔧 **易用性**: 简单的 API 和完整的文档
- 🐛 **可调试性**: 全面的调试工具和性能监控
- 🚀 **可扩展性**: 为未来功能做好准备的模块化设计

直接复制这个库到你的 AI 机器人项目中，就能获得一个稳定、高性能的人脸检测解决方案！ 