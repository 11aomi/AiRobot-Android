# 语音助手功能文档 🎤

## 概述
语音助手功能允许用户通过语音命令与应用程序交互。该实现遵循清洁架构原则，并与应用程序的导航系统完全集成。

## 功能特性
- 语音命令识别
- 实时语音反馈
- 权限处理（RECORD_AUDIO, INTERNET）
- UI状态管理和视觉反馈
- 无缝导航集成

## 设置要求
1. 必需权限（已在AndroidManifest.xml中添加）：
   ```xml
   <uses-permission android:name="android.permission.RECORD_AUDIO" />
   <uses-permission android:name="android.permission.INTERNET" />
   ```

2. 在presentation/build.gradle.kts中启用ViewBinding：
   ```kotlin
   android {
       buildFeatures {
           viewBinding = true
           dataBinding = true  // 添加这行以解决databinding相关错误
       }
   }
   ```

## 错误修复说明
### 1. Databinding相关错误修复
如果遇到以下错误：
```
Unresolved reference: databinding
Unresolved reference: FragmentVoiceAssistantBinding
```

解决方案：
1. 确保在build.gradle.kts中同时启用了viewBinding和dataBinding
2. 在布局文件中添加正确的布局结构：

```xml
<!-- fragment_voice_assistant.xml -->
<?xml version="1.0" encoding="utf-8"?>
<layout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto">
    
    <androidx.constraintlayout.widget.ConstraintLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent">

        <Button
            android:id="@+id/btnStartListening"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="开始录音"
            app:layout_constraintBottom_toBottomOf="parent"
            app:layout_constraintLeft_toLeftOf="parent"
            app:layout_constraintRight_toRightOf="parent"
            app:layout_constraintTop_toTopOf="parent" />

        <Button
            android:id="@+id/btnStopListening"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="停止录音"
            app:layout_constraintTop_toBottomOf="@id/btnStartListening"
            app:layout_constraintLeft_toLeftOf="parent"
            app:layout_constraintRight_toRightOf="parent" />

        <TextView
            android:id="@+id/tvStatus"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="准备就绪"
            app:layout_constraintBottom_toTopOf="@id/btnStartListening"
            app:layout_constraintLeft_toLeftOf="parent"
            app:layout_constraintRight_toRightOf="parent" />

    </androidx.constraintlayout.widget.ConstraintLayout>
</layout>
```

3. 修改Fragment代码：

```kotlin
class VoiceAssistantFragment : Fragment() {
    private var _binding: FragmentVoiceAssistantBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentVoiceAssistantBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupListeners()
    }

    private fun setupListeners() {
        binding.btnStartListening.setOnClickListener {
            // 开始录音逻辑
            binding.tvStatus.text = "正在录音..."
        }

        binding.btnStopListening.setOnClickListener {
            // 停止录音逻辑
            binding.tvStatus.text = "录音已停止"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
```

## 项目结构
```
presentation/
├── src/
│   ├── main/
│   │   ├── kotlin/.../presentation/
│   │   │   └── features/
│   │   │       └── voice/
│   │   │           ├── VoiceAssistantFragment.kt
│   │   │           └── VoiceAssistantViewModel.kt
│   │   └── res/
│   │       ├── layout/
│   │       │   └── fragment_voice_assistant.xml
│   │       └── navigation/
│   │           └── nav_graph.xml
└── build.gradle.kts
```

## 使用说明

### 1. 导航配置
- 通过导航图访问语音助手
- 通过`VoiceAssistantFragment`访问该功能
- 在导航图中添加：
  ```xml
  <fragment
      android:id="@+id/voiceAssistantFragment"
      android:name="com.example.presentation.voice.VoiceAssistantFragment"
      android:label="语音助手"
      tools:layout="@layout/fragment_voice_assistant" />
  ```

### 2. 使用流程
- 点击麦克风按钮开始语音识别
- 说出命令
- UI会显示当前状态（正在听、处理中等）
- 结果会显示在屏幕上

### 3. 在Activity/Fragment中的实现
```kotlin
// 导航到语音助手
findNavController().navigate(R.id.action_to_voiceAssistantFragment)
```

### 4. 状态和反馈
语音助手提供以下状态的视觉反馈：
- 空闲：准备开始
- 监听中：正在录音
- 处理中：分析语音输入
- 结果：显示识别结果
- 错误：显示错误信息

## 故障排除

### 1. 常见编译错误
- 如果遇到 "Unresolved reference: databinding" 错误：
  - 确保在build.gradle.kts中启用了dataBinding
  - 清理并重建项目
  - 同步Gradle文件

- 如果遇到绑定相关错误：
  - 确保布局文件使用了`<layout>`标签
  - 检查布局文件中的ID是否正确
  - 验证Fragment中的绑定初始化代码

### 2. 运行时问题
- 权限问题：
  ```kotlin
  private fun checkPermissions() {
      when {
          ContextCompat.checkSelfPermission(
              requireContext(),
              Manifest.permission.RECORD_AUDIO
          ) == PackageManager.PERMISSION_GRANTED -> {
              // 开始语音识别
          }
          else -> {
              requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), PERMISSION_REQUEST_CODE)
          }
      }
  }
  ```

- 识别问题：
  ```kotlin
  private fun handleError(error: Int) {
      val message = when (error) {
          SpeechRecognizer.ERROR_AUDIO -> "音频录制错误"
          SpeechRecognizer.ERROR_NETWORK -> "网络错误"
          SpeechRecognizer.ERROR_NO_MATCH -> "未检测到语音输入"
          else -> "发生未知错误"
      }
      binding.tvStatus.text = message
  }
  ```

## 最佳实践
1. 在安静的环境中测试语音识别
2. 提供清晰的语音命令
3. 在访问功能前检查权限状态
4. 适当处理配置更改

## 贡献
如有任何问题或功能请求，请在仓库中创建issue。

## 许可
此功能是主项目的一部分，适用相同的许可条款。 