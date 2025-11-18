# Miracast 投屏功能集成指南

本指南介绍如何在应用中集成 Miracast 投屏功能。

## 概述

Miracast 投屏功能允许您的应用将图片、视频或自定义 Compose UI 内容投射到支持 Miracast 的智能电视、投影仪等外部显示设备上。

## 核心组件

- **CastViewModel**: 管理投屏逻辑和状态
- **CastDeviceListScreen**: 显示可用的外部显示设备列表
- **CastButton**: 可复用的投屏按钮组件（支持 IconButton 和 FAB）
- **CastStatusCard**: 显示当前投屏状态的卡片

## 集成步骤

### 1. 在 TopAppBar 中添加投屏按钮

```kotlin
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.presentation.cast.CastButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    videoUrl: String,
    videoTitle: String,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(videoTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // 添加投屏按钮
                    CastButton(
                        content = CastContent.Video(
                            videoUrl = videoUrl,
                            title = videoTitle
                        )
                    )
                }
            )
        }
    ) { paddingValues ->
        // 视频播放器内容
        // ...
    }
}
```

### 2. 作为浮动操作按钮（FAB）

```kotlin
@Composable
fun ImageViewerScreen(
    imageUrl: String,
    imageTitle: String
) {
    Scaffold(
        floatingActionButton = {
            CastButton(
                content = CastContent.Image(
                    imageUrl = imageUrl,
                    title = imageTitle
                ),
                isFloatingActionButton = true
            )
        }
    ) { paddingValues ->
        // 图片展示内容
        // ...
    }
}
```

### 3. 显示投屏状态卡片（可选）

```kotlin
import app.web.drjackycv.presentation.cast.CastStatusCard

@Composable
fun HomeScreen() {
    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Text("欢迎来到主页")
            
            // 显示投屏状态
            CastStatusCard(modifier = Modifier.padding(top = 16.dp))
            
            // 其他内容...
        }
    }
}
```

### 4. 投屏自定义 Compose UI 内容

```kotlin
CastButton(
    content = CastContent.CustomUI(
        contentId = "dashboard_screen",
        title = "仪表盘"
    )
)
```

## 投屏内容类型

`CastContent` 是一个 sealed class，支持三种类型的内容：

1. **CastContent.Image**: 图片内容
   ```kotlin
   CastContent.Image(
       imageUrl = "https://example.com/image.jpg",
       title = "示例图片"
   )
   ```

2. **CastContent.Video**: 视频内容
   ```kotlin
   CastContent.Video(
       videoUrl = "https://example.com/video.mp4",
       title = "示例视频"
   )
   ```

3. **CastContent.CustomUI**: 自定义 UI 内容
   ```kotlin
   CastContent.CustomUI(
       contentId = "custom_screen_id",
       title = "自定义内容"
   )
   ```

## 投屏状态

通过 `CastViewModel` 可以监听投屏状态：

```kotlin
val viewModel: CastViewModel = hiltViewModel()
val castState by viewModel.castState.collectAsState()

when (castState) {
    CastState.Idle -> { /* 空闲 */ }
    CastState.Scanning -> { /* 正在扫描设备 */ }
    is CastState.Connecting -> { /* 正在连接 */ }
    is CastState.Connected -> { /* 已连接 */ }
    is CastState.Casting -> { /* 正在投屏 */ }
    is CastState.Error -> { /* 错误 */ }
    CastState.Disconnected -> { /* 已断开 */ }
}
```

## 注意事项

### 1. 设备连接

- 确保外部显示设备（电视、投影仪等）已开启并支持 Miracast
- 设备需要通过 Wi-Fi Direct 或同一网络与手机连接
- 部分设备可能需要在设置中先启用 Miracast/无线显示功能

### 2. 限制

- Miracast 需要 Android 4.2 (API 17) 及以上版本
- 不是所有 Android 设备都支持 Miracast（取决于硬件和厂商）
- 某些设备可能需要用户先在系统设置中连接外部显示器

### 3. 最佳实践

- 在开始投屏前，提示用户确保已连接外部显示设备
- 使用 `CastStatusCard` 向用户显示当前的投屏状态
- 提供明确的断开连接选项
- 处理投屏失败的错误情况，向用户展示友好的错误消息

## 错误处理

投屏过程中可能出现的错误会通过 `CastState.Error` 状态通知：

```kotlin
if (castState is CastState.Error) {
    val error = castState as CastState.Error
    Text("错误: ${error.message}")
}
```

常见错误：
- 未找到外部显示设备
- 连接失败
- 不支持的内容类型
- 设备断开连接

## 完整示例

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaScreen(
    mediaUrl: String,
    mediaTitle: String,
    isVideo: Boolean
) {
    val content = if (isVideo) {
        CastContent.Video(mediaUrl, mediaTitle)
    } else {
        CastContent.Image(mediaUrl, mediaTitle)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(mediaTitle) },
                actions = {
                    CastButton(content = content)
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // 显示投屏状态
            CastStatusCard(modifier = Modifier.padding(16.dp))
            
            // 媒体内容
            if (isVideo) {
                VideoPlayer(videoUrl = mediaUrl)
            } else {
                ImageViewer(imageUrl = mediaUrl)
            }
        }
    }
}
```

## 架构说明

本投屏功能采用 Clean Architecture 架构：

- **Domain 层**: 定义核心业务逻辑和接口
  - `entity/`: 实体类（DisplayDevice, CastContent, CastState）
  - `repository/`: 仓库接口
  - `usecase/`: 用例（扫描设备、投屏、断开连接等）

- **Data 层**: 实现数据操作
  - `MiracastService`: 封装 Android 原生 Miracast API
  - `CastRepositoryImpl`: 实现 CastRepository 接口
  - `DisplayDeviceMapper`: 设备数据映射

- **Presentation 层**: UI 实现
  - `CastViewModel`: ViewModel
  - `CastButton`: 投屏按钮组件
  - `CastDeviceListScreen`: 设备列表界面
  - `CastStatusCard`: 状态卡片组件

## 技术栈

- **投屏协议**: Android Miracast (原生 API)
- **架构模式**: Clean Architecture + MVVM
- **UI 框架**: Jetpack Compose + Material3
- **依赖注入**: Hilt
- **异步处理**: Kotlin Coroutines + Flow

---

如有问题，请参考项目文档或联系开发团队。

