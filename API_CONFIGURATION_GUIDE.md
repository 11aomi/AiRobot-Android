# API配置指南

## 概述

本项目支持多个AI提供商，包括 **OpenAI**、**Anthropic**、**Google**、**Groq**、**Ollama** 和 **DeepSeek**。为了使用这些服务，您需要配置相应的API密钥。

## 🚀 快速开始

**DeepSeek** 已设置为默认AI提供商，特别适合中国用户：
- ✅ **默认启用** - 无需额外配置即可使用
- ✅ 完全兼容OpenAI API格式
- ✅ 在中国可以正常访问，无需翻墙
- ✅ 性价比高，响应速度快
- ✅ 支持中文对话效果好

💡 **只需配置DeepSeek API密钥即可开始使用！**

## 支持的AI提供商

| 提供商 | 地区可用性 | API兼容性 | 推荐程度 | 配置难度 | 状态 |
|--------|------------|-----------|----------|----------|------|
| **DeepSeek** | 🇨🇳 中国友好 | OpenAI兼容 | ⭐⭐⭐⭐⭐ | 简单 | **🎯 默认** |
| OpenAI | 🌍 全球（中国需翻墙） | 原生 | ⭐⭐⭐⭐⭐ | 简单 | 可选 |
| Anthropic | 🌍 全球（中国需翻墙） | 原生 | ⭐⭐⭐⭐ | 简单 | 可选 |
| Google | 🌍 全球 | 原生 | ⭐⭐⭐ | 中等 | 可选 |
| Groq | 🌍 全球（中国需翻墙） | OpenAI兼容 | ⭐⭐⭐⭐ | 简单 | 可选 |
| Ollama | 🏠 本地部署 | OpenAI兼容 | ⭐⭐⭐ | 复杂 | 可选 |

## 配置方式

### 方式1：直接修改代码（仅用于开发测试）

编辑文件：`data/src/main/kotlin/app/web/drjackycv/data/chat/config/ApiConfigurationInitializer.kt`

```kotlin
// 配置OpenAI API密钥
private fun getOpenAIApiKey(): String? {
    return "sk-your-openai-api-key-here"
}

// 配置Anthropic API密钥
private fun getAnthropicApiKey(): String? {
    return "sk-ant-your-anthropic-api-key-here"
}

// 配置Google API密钥
private fun getGoogleApiKey(): String? {
    return "your-google-api-key-here"
}

// 配置Groq API密钥
private fun getGroqApiKey(): String? {
    return "gsk_your-groq-api-key-here"
}
```

### 方式2：使用BuildConfig（推荐用于生产环境）

1. 在app模块的`build.gradle.kts`中添加：

```kotlin
android {
    buildTypes {
        debug {
            buildConfigField("String", "OPENAI_API_KEY", "\"sk-your-openai-api-key\"")
            buildConfigField("String", "ANTHROPIC_API_KEY", "\"sk-ant-your-anthropic-api-key\"")
            buildConfigField("String", "GOOGLE_API_KEY", "\"your-google-api-key\"")
            buildConfigField("String", "GROQ_API_KEY", "\"gsk_your-groq-api-key\"")
        }
        release {
            // 生产环境的API密钥
            buildConfigField("String", "OPENAI_API_KEY", "\"${System.getenv("OPENAI_API_KEY")}\"")
            buildConfigField("String", "ANTHROPIC_API_KEY", "\"${System.getenv("ANTHROPIC_API_KEY")}\"")
            buildConfigField("String", "GOOGLE_API_KEY", "\"${System.getenv("GOOGLE_API_KEY")}\"")
            buildConfigField("String", "GROQ_API_KEY", "\"${System.getenv("GROQ_API_KEY")}\"")
        }
    }
}
```

2. 修改`ApiConfigurationInitializer.kt`中的获取方法：

```kotlin
private fun getOpenAIApiKey(): String? {
    return BuildConfig.OPENAI_API_KEY.takeIf { it.isNotEmpty() }
}
```

### 方式3：使用local.properties文件（推荐用于开发环境）

1. 在项目根目录的`local.properties`文件中添加：

```properties
OPENAI_API_KEY=sk-your-openai-api-key-here
ANTHROPIC_API_KEY=sk-ant-your-anthropic-api-key-here
GOOGLE_API_KEY=your-google-api-key-here
GROQ_API_KEY=gsk_your-groq-api-key-here
```

2. 在`build.gradle.kts`中读取：

```kotlin
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(FileInputStream(localPropertiesFile))
}

android {
    buildTypes {
        debug {
            buildConfigField("String", "OPENAI_API_KEY", "\"${localProperties.getProperty("OPENAI_API_KEY", "")}\"")
            // ... 其他API密钥
        }
    }
}
```

## 获取API密钥

### OpenAI

1. 访问 [OpenAI Platform](https://platform.openai.com/)
2. 注册/登录账户
3. 前往 API Keys 页面
4. 创建新的API密钥
5. 复制密钥（格式：`sk-...`）

### Anthropic

1. 访问 [Anthropic Console](https://console.anthropic.com/)
2. 注册/登录账户
3. 前往 API Keys 页面
4. 创建新的API密钥
5. 复制密钥（格式：`sk-ant-...`）

### Google (Gemini)

1. 访问 [Google AI Studio](https://aistudio.google.com/)
2. 创建项目或选择现有项目
3. 前往 API & Services -> Credentials
4. 创建 API Key
5. 复制密钥

### Groq

1. 访问 [Groq Console](https://console.groq.com/)
2. 注册/登录账户
3. 前往 API Keys 页面
4. 创建新的API密钥
5. 复制密钥（格式：`gsk_...`）

### DeepSeek（推荐，中国可用）

1. 访问 [DeepSeek 开放平台](https://platform.deepseek.com/)
2. 注册/登录账户（支持中国手机号）
3. 完成实名认证（个人或企业）
4. 前往 API Keys 页面
5. 创建新的API密钥
6. 复制密钥（格式：`sk-...`）

**DeepSeek优势：**
- 🇨🇳 **中国友好**：国内可直接访问，无需翻墙
- 💰 **价格优势**：相比OpenAI价格更低
- 🚀 **响应速度**：国内服务器，延迟更低
- 🧠 **中文理解**：对中文语境理解更好
- 🔄 **API兼容**：完全兼容OpenAI API格式

**推荐模型：**
- `deepseek-chat`：通用对话模型，平衡性能和成本
- `deepseek-coder`：专门针对代码生成优化
- `deepseek-math`：数学推理能力强化
- `deepseek-reasoning`：逻辑推理专用

### Ollama（本地部署）

1. 安装Ollama：`curl -fsSL https://ollama.ai/install.sh | sh`
2. 启动服务：`ollama serve`
3. 下载模型：`ollama pull llama2`
4. 配置URL：`http://localhost:11434`（默认端口）

## 验证配置

配置完成后，可以通过以下方式验证：

1. 运行应用
2. 查看Logcat，寻找以下日志：
   ```
   ApiConfigurationInitializer: OpenAI配置完成
   ApiConfigurationInitializer: API配置初始化完成
   ```
3. 使用交互测试界面发送测试消息

## 安全注意事项

### 开发环境

- ✅ 使用`local.properties`文件（已加入.gitignore）
- ✅ 使用环境变量
- ❌ 不要将API密钥提交到版本控制

### 生产环境

- ✅ 使用环境变量
- ✅ 使用CI/CD系统的密钥管理
- ✅ 使用Android Keystore（敏感密钥）
- ❌ 不要硬编码在APK中

## 模型配置

### 推荐的模型配置

```kotlin
// 经济实用的配置
OpenAI: "gpt-4o-mini"        // 性价比高
Anthropic: "claude-3-haiku-20240307"  // 快速响应
Google: "gemini-1.5-flash-latest"     // 免费配额大

// 高质量配置
OpenAI: "gpt-4o"             // 最新最强
Anthropic: "claude-3-5-sonnet-20240620"  // 代码能力强
Google: "gemini-1.5-pro-latest"       // 多模态能力强
```

### 参数调优

```kotlin
temperature: 0.7f    // 创造性和准确性的平衡
topP: 1.0f          // 完整的词汇范围
```

## 故障排除

### 常见问题

1. **API密钥无效**
   - 检查密钥格式
   - 验证密钥有效性
   - 确认账户有剩余配额

2. **网络连接问题**
   - 检查网络连接
   - 确认API服务可用性
   - 检查防火墙设置

3. **配置未生效**
   - 重新构建项目
   - 清除应用数据
   - 检查Logcat错误信息

### 调试技巧

1. 启用详细日志：
   ```kotlin
   // 在Application类中
   if (BuildConfig.DEBUG) {
       Timber.plant(Timber.DebugTree())
   }
   ```

2. 检查配置状态：
   ```kotlin
   // 在运行时检查配置
   val status = apiConfigurationInitializer.checkConfigurationStatus()
   Log.d("Config", "已配置: ${status.configuredProviders}")
   ```

## 联系支持

如果遇到配置问题，请：

1. 检查Logcat错误信息
2. 验证API密钥有效性
3. 查看官方文档
4. 联系技术支持团队 