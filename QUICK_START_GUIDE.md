# 快速开始指南 - LLM聊天功能

## 🚀 快速配置（5分钟内完成）

### 步骤1：配置API密钥

#### 方法A：直接修改代码（最快，仅用于测试）

1. 打开文件：`data/src/main/kotlin/app/web/drjackycv/data/chat/config/ApiConfigurationInitializer.kt`

2. 找到以下方法并填入你的API密钥：

```kotlin
private fun getOpenAIApiKey(): String? {
    // 将下面这行取消注释并填入你的OpenAI API密钥
    return "sk-your-openai-api-key-here"
}
```

#### 方法B：使用local.properties文件（推荐）

1. 复制 `local.properties.example` 为 `local.properties`
2. 在 `local.properties` 中填入你的API密钥：

```properties
OPENAI_API_KEY=sk-your-openai-api-key-here
```

3. 修改 `ApiConfigurationInitializer.kt`：

```kotlin
private fun getOpenAIApiKey(): String? {
    return System.getenv("OPENAI_API_KEY") ?: "sk-your-openai-api-key-here"
}
```

### 步骤2：运行应用

1. 构建并运行应用
2. 查看Logcat确认配置成功：
   ```
   ApiConfigurationInitializer: OpenAI配置完成
   ApiConfigurationInitializer: API配置初始化完成
   ```

### 步骤3：测试聊天功能

1. 打开 **交互测试界面**
2. 找到 **"LLM聊天测试"** 卡片
3. 点击 **"问候测试"** 按钮
4. 观察流式响应效果

## 🎯 功能演示

### 基础测试

```
点击 "问候测试" → 发送："你好，请介绍一下自己"
点击 "故事测试" → 发送："请给我讲个短故事"
```

### 不同AI提供商测试

```
点击 "OPENAI" 按钮 → 测试OpenAI GPT模型
点击 "GOOGLE" 按钮 → 测试Google Gemini模型  
点击 "ANTHROPIC" 按钮 → 测试Anthropic Claude模型
```

### 展开模式

1. 点击 **"展开"** 按钮
2. 查看完整聊天界面
3. 使用输入框发送自定义消息
4. 点击 **"显示状态监控"** 查看详细状态

## 🔧 配置不同的AI提供商

### OpenAI（最容易开始）
- 注册：https://platform.openai.com/
- 获取API密钥，格式：`sk-...`
- 推荐模型：`gpt-4o-mini`（性价比高）

### Google Gemini（免费配额大）
- 注册：https://aistudio.google.com/
- 获取API密钥
- 推荐模型：`gemini-1.5-flash-latest`

### Anthropic Claude（代码能力强）
- 注册：https://console.anthropic.com/
- 获取API密钥，格式：`sk-ant-...`
- 推荐模型：`claude-3-5-sonnet-20240620`

## 🐛 常见问题

### 问题1：看不到响应
**检查项：**
- API密钥是否正确配置
- 网络连接是否正常
- 查看Logcat错误信息

### 问题2：API密钥无效
**解决方案：**
- 检查密钥格式（OpenAI: `sk-...`, Anthropic: `sk-ant-...`）
- 确认账户有余额
- 重新生成API密钥

### 问题3：流式响应不工作
**检查项：**
- 确认使用的是正确的聊天界面组件
- 查看ChatViewModel的日志
- 检查网络连接稳定性

## 📱 界面说明

### 主要组件

1. **LLM聊天测试卡片**
   - 显示聊天状态
   - 快捷测试按钮
   - AI提供商切换

2. **聊天对话框**（展开模式）
   - 历史消息显示
   - 流式响应效果
   - 打字机动画

3. **测试控制界面**
   - 自定义消息输入
   - 提供商选择
   - 快捷操作按钮

4. **状态监控**
   - 实时状态显示
   - 调试信息
   - 配置状态

## ⚡ 性能优化建议

### 模型选择
```
快速响应：gpt-4o-mini, gemini-1.5-flash-latest
高质量：gpt-4o, claude-3-5-sonnet-20240620  
本地部署：ollama + llama2/mistral
```

### 参数调优
```kotlin
temperature: 0.7f  // 平衡创造性和准确性
topP: 1.0f        // 完整词汇范围
```

## 🔄 下一步扩展

### 即将支持的功能
- 语音输入/输出集成
- 多模态输入（图片、文件）
- 自定义系统提示词
- 聊天历史持久化
- 云端配置同步

### 开发者功能
- API用量统计
- 性能监控
- A/B测试支持
- 自定义模型接入

## 📞 获取帮助

如果遇到问题：

1. 查看详细文档：`API_CONFIGURATION_GUIDE.md`
2. 检查Logcat日志
3. 参考示例代码：`ChatIntegrationExample.kt`
4. 联系开发团队

---

**🎉 恭喜！你现在可以开始使用LLM流式聊天功能了！** 