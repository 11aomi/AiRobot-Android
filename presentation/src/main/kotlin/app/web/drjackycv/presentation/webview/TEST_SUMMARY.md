# WebView测试页面使用说明

## 🎯 快速开始

### 1. 打开测试页面
从应用主页进入 **WebView测试** 功能

### 2. 选择测试场景

#### 🧪 推荐：完整接口测试
- **最全面**：测试所有8个接口
- **一键批量测试**：可以一次性测试所有Production或Demo接口
- **实时结果**：每个命令的响应都会显示在页面上

#### 🔐 Token专项测试
- 测试登录Token的保存和获取
- 完整的测试流程
- 精美的UI设计

#### 🤖 机器人控制测试
- 可视化切换机器人模式
- 实时查看电量
- 交互式操作

## ⚡ 5秒快速验证

```
1. 点击"完整接口测试"
2. 点击"测试所有Production接口"  
3. 查看结果区域 - 所有接口应返回 code: 1
```

## ✅ 已解决的问题

### 依赖注入闪退 ✓
**问题**：直接创建带`@Inject`的Executor会闪退

**解决**：
- ✅ 使用`LocalContext.current`获取Context
- ✅ 使用`remember`缓存commandHandler
- ✅ 所有8个命令已预注册，无需动态创建

### 命令未注册 ✓
**问题**：新增的6个命令未注册

**解决**：
- ✅ 所有8个命令已在WebViewTestScreen中注册
- ✅ Production接口：saveToken, getToken, getDeviceInfo
- ✅ Demo接口：updateApk, showControl, switchMode, checkBattery, takePhoto

## 📊 接口状态

| 接口 | 类型 | 状态 | 说明 |
|------|------|------|------|
| saveToken | Production | ✅ 完整 | 保存token到本地 |
| getToken | Production | ✅ 完整 | 获取已保存的token |
| getDeviceInfo | Production | ✅ 完整 | 获取设备信息 |
| switchMode | Demo | 🔶 部分 | 模式已保存，待实现控制 |
| checkBattery | Demo | 🔶 部分 | 手机电量真实，机器人模拟 |
| updateApk | Demo | 🔶 部分 | 待实现网络请求和下载 |
| showControl | Demo | 🔶 部分 | 待实现页面导航 |
| takePhoto | Demo | 🔶 部分 | 待实现相机功能 |

## 🔧 调试技巧

### Chrome远程调试
```
1. Chrome浏览器打开: chrome://inspect
2. 找到您的设备和WebView
3. 点击 inspect
4. 在Console中查看日志和测试
```

### Logcat日志
```bash
adb logcat | grep WebView
```

## 📱 测试页面列表

1. **test_all_commands.html** - 所有接口完整测试
2. **test_token.html** - Token保存和获取测试
3. **test_robot_control.html** - 机器人模式和电量测试
4. **test_webview.html** - 基础接口测试

## 💡 使用建议

- ✅ 先测试Production接口，确保核心功能正常
- ✅ Demo接口会返回模拟数据，这是正常的
- ✅ 使用Chrome远程调试查看详细日志
- ✅ 查看Logcat了解命令执行过程

## 📚 详细文档

- `TEST_GUIDE.md` - 完整测试指南
- `implementation_result.json` - 接口详细文档
- `craft/20251101_1545_webview_test_page_creation.md` - 开发记录

---

**提示**：所有依赖注入问题已解决，测试页面可以安全使用，不会闪退！

