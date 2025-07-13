# AI Vision Library 合并指引文档

## 📋 目录
- [概述](#概述)
- [合并前准备](#合并前准备)
- [合并步骤](#合并步骤)
- [合并验证](#合并验证)
- [使用示例](#使用示例)
- [故障排除](#故障排除)
- [版本兼容性](#版本兼容性)

## 🎯 概述

`visionkit` 是一个完整的AI视觉识别库，经过精心设计和测试，可以无缝集成到您的Android应用中。本文档将指导您完成完整的合并过程。

### 🌟 核心功能
- **人脸检测** - MediaPipe人脸检测，支持关键点识别
- **手势识别** - 21种手势识别（点赞、握拳、胜利手势等）
- **物体检测** - 80种COCO标准物体识别
- **统一架构** - MVVM + Jetpack Compose
- **硬件加速** - CPU/GPU推理支持

### 📦 库结构
```
visionkit/
├── src/main/
│   ├── assets/              # AI模型文件 (43MB)
│   │   ├── efficientdet-lite0.tflite (13MB)
│   │   ├── efficientdet-lite2.tflite (22MB)
│   │   ├── gesture_recognizer.task (8MB)
│   │   └── face_detection_short_range.tflite (224KB)
│   └── java/com/airobot/visionkit/
│       ├── core/            # 核心接口和数据模型
│       ├── detectors/       # 具体检测器实现
│       ├── viewmodel/       # MVVM ViewModel
│       └── compose/         # Compose UI组件
├── docs/                    # 文档目录
├── build.gradle            # 构建配置
└── README.md               # 库说明文档
```

## 🔧 合并前准备

### 1. 环境要求检查

#### Android开发环境
- **Android Studio**: Arctic Fox (2020.3.1) 或更高版本
- **Android Gradle Plugin**: 8.0.2 或兼容版本
- **Kotlin**: 1.8.0 或更高版本
- **Jetpack Compose**: BOM 2022.10.00 或兼容版本

#### 项目配置要求
- **编译SDK**: 33 或更高
- **最小SDK**: 24 (Android 7.0)
- **目标SDK**: 33 或更高

#### 依赖版本兼容性
```gradle
// 确保这些版本兼容
android {
    compileSdk 33
    defaultConfig {
        minSdk 24
        targetSdk 33
    }
    composeOptions {
        kotlinCompilerExtensionVersion '1.3.2'
    }
}

dependencies {
    implementation platform('androidx.compose:compose-bom:2022.10.00')
    implementation 'com.google.mediapipe:tasks-vision:0.10.0'
}
```

### 2. 权限要求
```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
```

### 3. 网络要求（仅构建时）
- 下载模型文件需要稳定网络连接
- 总下载大小约43MB

## 📝 合并步骤

### 第一步：复制库文件

#### 方法1：完整复制（推荐）
```bash
# 将整个visionkit文件夹复制到您的项目根目录
cp -r visionkit /path/to/your/project/
```

#### 方法2：使用Git Submodule
```bash
cd /path/to/your/project
git submodule add https://github.com/your-repo/visionkit.git
```

### 第二步：配置Gradle

#### 1. 修改主项目的 `settings.gradle`
```gradle
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Your App Name"
include ':app'
include ':visionkit'  // 添加这一行
```

#### 2. 修改主app的 `build.gradle`
```gradle
dependencies {
    // 添加 visionkit 依赖
    implementation project(':visionkit')
    
    // 其他现有依赖...
}
```

### 第三步：同步版本配置

确保主app和visionkit使用兼容的版本：

#### 主app build.gradle
```gradle
android {
    compileSdk 33  // 确保与visionkit一致
    
    defaultConfig {
        minSdk 24     // 不能低于24
        targetSdk 33  // 确保与visionkit一致
    }
    
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_1_8
        targetCompatibility JavaVersion.VERSION_1_8
    }
    
    kotlinOptions {
        jvmTarget = '1.8'
    }
    
    buildFeatures {
        compose true
    }
    
    composeOptions {
        kotlinCompilerExtensionVersion '1.3.2'  // 确保一致
    }
}

dependencies {
    // Compose BOM - 确保版本一致
    implementation platform('androidx.compose:compose-bom:2022.10.00')
    
    // MediaPipe - 确保版本一致
    implementation 'com.google.mediapipe:tasks-vision:0.10.0'
}
```

### 第四步：验证模型文件

检查模型文件是否正确下载：

```bash
# 检查assets目录
ls -la visionkit/src/main/assets/

# 应该看到以下文件：
# efficientdet-lite0.tflite     (13MB)
# efficientdet-lite2.tflite     (22MB)  
# gesture_recognizer.task       (8MB)
# face_detection_short_range.tflite (224KB)
```

如果模型文件不存在，手动下载：
```bash
# 进入assets目录
cd visionkit/src/main/assets/

# 下载物体检测模型
curl -o efficientdet-lite0.tflite "https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/float32/1/efficientdet_lite0.tflite"
curl -o efficientdet-lite2.tflite "https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite2/float32/1/efficientdet_lite2.tflite"
```

### 第五步：构建验证

```bash
# 清理并重新构建
./gradlew clean
./gradlew :visionkit:build
./gradlew :app:build
```

## ✅ 合并验证

### 1. 编译验证
```bash
# 验证visionkit编译
./gradlew :visionkit:assembleDebug

# 验证主app编译
./gradlew :app:assembleDebug
```

### 2. 功能验证

创建简单的测试Activity：

```kotlin
class TestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            TestVisionKit()
        }
    }
}

@Composable
fun TestVisionKit() {
    val context = LocalContext.current
    var testResult by remember { mutableStateOf("等待测试...") }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("AI Vision Library 测试", style = MaterialTheme.typography.headlineMedium)
        
        Button(
            onClick = {
                testResult = "正在测试..."
                testLibraryIntegration(context) { result ->
                    testResult = result
                }
            }
        ) {
            Text("测试库集成")
        }
        
        Text("测试结果: $testResult")
    }
}

fun testLibraryIntegration(context: Context, onResult: (String) -> Unit) {
    try {
        // 测试工厂方法
        val objectDetector = VisionDetectorFactory.createObjectDetector(context)
        val gestureDetector = VisionDetectorFactory.createGestureDetector(context)
        val faceDetector = VisionDetectorFactory.createFaceDetector(context)
        
        onResult("✅ 库集成成功！所有检测器创建正常。")
    } catch (e: Exception) {
        onResult("❌ 库集成失败: ${e.message}")
    }
}
```

### 3. 权限验证

在AndroidManifest.xml中确认权限：
```xml
<uses-permission android:name="android.permission.CAMERA" />
```

在运行时请求权限：
```kotlin
if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
    != PackageManager.PERMISSION_GRANTED) {
    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
}
```

## 🚀 使用示例

### 基础使用

```kotlin
class MainActivity : ComponentActivity() {
    private val visionViewModel: VisionViewModel by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            AIVisionApp()
        }
    }
}

@Composable
fun AIVisionApp() {
    val context = LocalContext.current
    val detectorState by visionViewModel.detectorState.collectAsState()
    var currentMode by remember { mutableStateOf("物体检测") }
    
    Column {
        // 模式切换按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = {
                    visionViewModel.initializeObjectDetector(context)
                    currentMode = "物体检测"
                }
            ) {
                Text("物体检测")
            }
            
            Button(
                onClick = {
                    visionViewModel.initializeGestureDetector(context)
                    currentMode = "手势识别"
                }
            ) {
                Text("手势识别")
            }
            
            Button(
                onClick = {
                    visionViewModel.initializeFaceDetector(context)
                    currentMode = "人脸检测"
                }
            ) {
                Text("人脸检测")
            }
        }
        
        // 状态显示
        Text(
            text = "当前模式: $currentMode",
            modifier = Modifier.padding(16.dp)
        )
        
        // 相机视图
        when (detectorState) {
            is DetectorState.Ready -> {
                visionViewModel.getCurrentDetector()?.let { detector ->
                    VisionCameraView(
                        detector = detector,
                        onResults = { result ->
                            handleDetectionResult(result)
                        },
                        onError = { error, _ ->
                            Log.e("AIVision", "检测错误: $error")
                        }
                    )
                }
            }
            is DetectorState.Initializing -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is DetectorState.Error -> {
                Text(
                    text = "错误: ${detectorState.message}",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            }
            else -> {
                Text(
                    text = "请选择一个检测模式",
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

fun handleDetectionResult(result: VisionResult) {
    result.detections.forEach { detection ->
        detection.categories.forEach { category ->
            when {
                // 手势识别
                detection.keyPoints.size == 21 -> {
                    Log.d("AIVision", "手势: ${category.displayName} (${category.score})")
                    // 处理手势逻辑
                }
                // 人脸检测
                detection.keyPoints.isNotEmpty() && detection.keyPoints.size != 21 -> {
                    Log.d("AIVision", "人脸检测置信度: ${category.score}")
                    // 处理人脸检测逻辑
                }
                // 物体检测
                else -> {
                    Log.d("AIVision", "物体: ${category.displayName} (${category.score})")
                    // 处理物体检测逻辑
                }
            }
        }
    }
}
```

### 后台服务集成

```kotlin
class AIVisionService : Service() {
    private lateinit var objectDetector: ObjectDetector
    private lateinit var gestureDetector: GestureDetector
    private lateinit var faceDetector: FaceDetector
    
    private val binder = AIVisionBinder()
    
    inner class AIVisionBinder : Binder() {
        fun getService(): AIVisionService = this@AIVisionService
    }
    
    override fun onBind(intent: Intent): IBinder = binder
    
    override fun onCreate() {
        super.onCreate()
        initializeDetectors()
        startForegroundService()
    }
    
    private fun initializeDetectors() {
        // 初始化检测器
        objectDetector = VisionDetectorFactory.createObjectDetector(
            context = this,
            delegateType = DelegateType.GPU
        )
        
        gestureDetector = VisionDetectorFactory.createGestureDetector(
            context = this,
            delegateType = DelegateType.CPU
        )
        
        faceDetector = VisionDetectorFactory.createFaceDetector(
            context = this,
            delegateType = DelegateType.GPU
        )
        
        // 设置统一监听器
        val listener = object : DetectorListener {
            override fun onResults(result: VisionResult) {
                broadcastResults(result)
            }
            
            override fun onError(error: String, cause: Throwable?) {
                Log.e("AIVisionService", "检测错误: $error", cause)
            }
        }
        
        objectDetector.setListener(listener)
        gestureDetector.setListener(listener)
        faceDetector.setListener(listener)
    }
    
    private fun startForegroundService() {
        val notification = createNotification()
        startForeground(1, notification)
    }
    
    private fun createNotification(): Notification {
        val channelId = "ai_vision_service"
        val channel = NotificationChannel(
            channelId,
            "AI Vision Service",
            NotificationManager.IMPORTANCE_LOW
        )
        
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(channel)
        
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("AI视觉服务运行中")
            .setContentText("正在提供人脸检测、手势识别和物体检测服务")
            .setSmallIcon(R.drawable.ic_notification)
            .build()
    }
    
    private fun broadcastResults(result: VisionResult) {
        val intent = Intent("com.yourapp.AI_VISION_RESULTS")
        intent.putExtra("result", result)
        sendBroadcast(intent)
    }
    
    // 公共方法供外部调用
    fun switchToObjectDetection() {
        // 切换到物体检测模式
    }
    
    fun switchToGestureRecognition() {
        // 切换到手势识别模式  
    }
    
    fun switchToFaceDetection() {
        // 切换到人脸检测模式
    }
    
    override fun onDestroy() {
        super.onDestroy()
        lifecycleScope.launch {
            objectDetector.release()
            gestureDetector.release()
            faceDetector.release()
        }
    }
}
```

## 🔧 故障排除

### 常见问题及解决方案

#### 1. 编译错误：无法找到符号

**错误信息**：
```
error: cannot find symbol class VisionDetectorFactory
```

**解决方案**：
- 确保在 `settings.gradle` 中正确添加了 `include ':visionkit'`
- 确保在app的 `build.gradle` 中添加了 `implementation project(':visionkit')`
- 执行 `./gradlew clean` 后重新构建

#### 2. 版本冲突错误

**错误信息**：
```
Compose Compiler and Kotlin version incompatible
```

**解决方案**：
```gradle
// 确保主app和visionkit使用相同版本
composeOptions {
    kotlinCompilerExtensionVersion '1.3.2'
}

dependencies {
    implementation platform('androidx.compose:compose-bom:2022.10.00')
}
```

#### 3. MediaPipe初始化失败

**错误信息**：
```
Failed to load model from assets
```

**解决方案**：
- 检查模型文件是否存在于 `visionkit/src/main/assets/`
- 手动下载缺失的模型文件
- 确保assets文件夹权限正确

#### 4. GPU委托初始化失败

**错误信息**：
```
GPU delegate failed to initialize
```

**解决方案**：
- 系统会自动回退到CPU模式
- 如需强制使用CPU，创建检测器时指定：
```kotlin
val detector = VisionDetectorFactory.createObjectDetector(
    context = context,
    delegateType = DelegateType.CPU
)
```

#### 5. 相机权限问题

**错误信息**：
```
Camera permission not granted
```

**解决方案**：
```kotlin
// 在AndroidManifest.xml中添加权限
<uses-permission android:name="android.permission.CAMERA" />

// 运行时请求权限
if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
    != PackageManager.PERMISSION_GRANTED) {
    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
}
```

#### 6. 内存不足错误

**错误信息**：
```
OutOfMemoryError when loading models
```

**解决方案**：
- 使用轻量级模型：`ModelType.EFFICIENTDET_LITE0`
- 限制同时运行的检测器数量
- 及时调用 `detector.release()` 释放资源

### 调试技巧

#### 1. 启用详细日志
```kotlin
// 在Application类中添加
if (BuildConfig.DEBUG) {
    Log.setLogLevel(Log.VERBOSE)
}
```

#### 2. 检查检测器状态
```kotlin
val detectorState by visionViewModel.detectorState.collectAsState()
when (detectorState) {
    is DetectorState.Error -> {
        Log.e("Debug", "检测器错误: ${detectorState.message}")
    }
    // 其他状态...
}
```

#### 3. 性能监控
```kotlin
val stats by visionViewModel.performanceStats.collectAsState()
Log.d("Performance", "平均推理时间: ${stats.averageInferenceTime}ms, FPS: ${stats.fps}")
```

## 📊 版本兼容性

### Android版本支持
- **最低支持**: Android 7.0 (API 24)
- **推荐版本**: Android 8.0 (API 26) 及以上
- **测试覆盖**: Android 7.0 - Android 14

### Gradle版本兼容性
| Gradle版本 | Android Gradle Plugin | Kotlin版本 | 状态 |
|-----------|----------------------|-----------|------|
| 7.5+      | 8.0.2               | 1.8.0     | ✅ 推荐 |
| 7.4       | 8.0.x               | 1.8.0     | ✅ 支持 |
| 7.3       | 7.4.x               | 1.7.x     | ⚠️ 部分支持 |

### Compose版本兼容性
- **BOM**: 2022.10.00 (推荐)
- **编译器**: 1.3.2
- **Kotlin**: 1.8.0

### MediaPipe版本
- **当前使用**: 0.10.0
- **兼容范围**: 0.10.0 - 0.10.8
- **测试版本**: 0.10.0

## 📈 性能优化建议

### 硬件配置
```kotlin
// 根据设备性能选择配置
val config = when {
    // 高端设备
    Build.VERSION.SDK_INT >= 29 && hasHighPerformanceGpu() -> {
        DetectorConfig(
            delegateType = DelegateType.GPU,
            confidence = 0.7f,
            maxResults = 5
        )
    }
    // 中端设备  
    Build.VERSION.SDK_INT >= 26 -> {
        DetectorConfig(
            delegateType = DelegateType.GPU,
            confidence = 0.6f,
            maxResults = 3
        )
    }
    // 低端设备
    else -> {
        DetectorConfig(
            delegateType = DelegateType.CPU,
            confidence = 0.5f,
            maxResults = 2
        )
    }
}
```

### 内存管理
```kotlin
class VisionActivity : ComponentActivity() {
    override fun onDestroy() {
        super.onDestroy()
        // 确保释放资源
        lifecycleScope.launch {
            visionViewModel.getCurrentDetector()?.release()
        }
    }
    
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when (level) {
            TRIM_MEMORY_RUNNING_CRITICAL,
            TRIM_MEMORY_RUNNING_LOW -> {
                // 降低检测频率或精度
                visionViewModel.adjustConfidence(0.3f)
            }
        }
    }
}
```

## 📞 技术支持

### 文档资源
- [API文档](./API_REFERENCE.md)
- [架构说明](./ARCHITECTURE.md)
- [示例代码](./EXAMPLES.md)

### 常用命令
```bash
# 清理构建
./gradlew clean

# 仅构建库
./gradlew :visionkit:build

# 生成AAR文件
./gradlew :visionkit:assembleRelease

# 运行测试
./gradlew :visionkit:test
```

### 检查清单

合并完成后，请确认以下项目：

- [ ] ✅ settings.gradle 已包含 visionkit
- [ ] ✅ app build.gradle 已添加依赖
- [ ] ✅ 版本配置一致
- [ ] ✅ 模型文件完整 (43MB)
- [ ] ✅ 编译通过
- [ ] ✅ 权限配置正确
- [ ] ✅ 基础功能测试通过

---

**恭喜！您已成功将 AI Vision Library 合并到您的项目中！** 🎉

如有问题，请查阅相关文档或检查常见问题部分。 