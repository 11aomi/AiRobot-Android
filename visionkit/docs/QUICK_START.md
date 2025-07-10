# 快速开始指南

## ⚡ 5分钟集成AI视觉功能

### 第一步：添加到项目 (1分钟)

1. **复制库文件夹**
   ```bash
   cp -r visionkit /path/to/your/project/
   ```

2. **修改 settings.gradle**
   ```gradle
   include ':visionkit'
   ```

3. **修改 app/build.gradle**
   ```gradle
   dependencies {
       implementation project(':visionkit')
   }
   ```

### 第二步：基础使用 (2分钟)

```kotlin
class MainActivity : ComponentActivity() {
    private val visionViewModel: VisionViewModel by viewModels()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuickDemo()
        }
    }
    
    @Composable
    fun QuickDemo() {
        val context = LocalContext.current
        val detectorState by visionViewModel.detectorState.collectAsState()
        
        Column {
            // 启动物体检测
            Button(
                onClick = {
                    visionViewModel.initializeObjectDetector(context)
                }
            ) {
                Text("开始物体检测")
            }
            
            // 显示相机
            if (detectorState is DetectorState.Ready) {
                visionViewModel.getCurrentDetector()?.let { detector ->
                    VisionCameraView(
                        detector = detector,
                        onResults = { result ->
                            // 处理结果
                            Log.d("Vision", "检测到 ${result.detections.size} 个物体")
                        }
                    )
                }
            }
        }
    }
}
```

### 第三步：添加权限 (1分钟)

在 `AndroidManifest.xml` 中添加：
```xml
<uses-permission android:name="android.permission.CAMERA" />
```

### 第四步：构建运行 (1分钟)

```bash
./gradlew clean
./gradlew build
```

## 🎯 三种检测模式快速切换

```kotlin
// 物体检测 - 识别80种物体
visionViewModel.initializeObjectDetector(context)

// 手势识别 - 识别21种手势  
visionViewModel.initializeGestureDetector(context)

// 人脸检测 - 高精度人脸检测
visionViewModel.initializeFaceDetector(context)
```

## 📱 完整示例应用

```kotlin
@Composable
fun AIVisionDemo() {
    val context = LocalContext.current
    val detectionResults by visionViewModel.detectionResults.collectAsState()
    var selectedMode by remember { mutableStateOf("object") }
    
    Column {
        // 模式选择
        Row {
            FilterChip(
                selected = selectedMode == "object",
                onClick = { 
                    selectedMode = "object"
                    visionViewModel.initializeObjectDetector(context)
                },
                label = { Text("物体") }
            )
            FilterChip(
                selected = selectedMode == "gesture", 
                onClick = {
                    selectedMode = "gesture"
                    visionViewModel.initializeGestureDetector(context)
                },
                label = { Text("手势") }
            )
            FilterChip(
                selected = selectedMode == "face",
                onClick = {
                    selectedMode = "face" 
                    visionViewModel.initializeFaceDetector(context)
                },
                label = { Text("人脸") }
            )
        }
        
        // 相机视图
        visionViewModel.getCurrentDetector()?.let { detector ->
            VisionCameraView(detector = detector)
        }
        
        // 结果显示
        detectionResults?.let { result ->
            LazyColumn {
                items(result.detections) { detection ->
                    Card(modifier = Modifier.padding(4.dp)) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            detection.categories.forEach { category ->
                                Text("${category.displayName}: ${String.format("%.2f", category.score)}")
                            }
                        }
                    }
                }
            }
        }
    }
}
```

## 🚨 常见问题快速解决

### 构建失败？
```bash
# 清理重新构建
./gradlew clean
./gradlew :visionkit:build
```

### 模型文件缺失？
```bash
# 手动下载到 visionkit/src/main/assets/
curl -o efficientdet-lite0.tflite "https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/float32/1/efficientdet_lite0.tflite"
```

### 权限被拒绝？
```kotlin
// 运行时请求权限
val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
) { granted ->
    if (granted) {
        // 启动相机
    }
}

Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
    Text("请求权限")
}
```

就这么简单！ 现在您已经拥有了强大的AI视觉功能！ 