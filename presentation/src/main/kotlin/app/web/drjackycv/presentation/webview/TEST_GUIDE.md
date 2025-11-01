# WebView接口测试指南

## 📱 如何使用测试页面

### 1. 进入测试页面

从主页进入 **WebView测试** 页面，您将看到：

- ✅ **8个命令已注册**：所有接口都已预加载，避免注入闪退
- 🧪 **多种测试场景**：完整测试、Token测试、机器人控制测试等
- 🌐 **支持自定义URL**：可以测试任意Web页面

### 2. 测试页面列表

#### 🧪 完整接口测试 (test_all_commands.html)
**测试所有8个接口**

**Production接口**：
- `saveToken` - 保存登录token
- `getToken` - 获取已保存的token
- `getDeviceInfo` - 获取设备信息

**Demo接口**：
- `switchMode` - 切换机器人模式 (1=睡眠, 2=静息, 3=探索)
- `checkBattery` - 查询电量 (手机+机器人)
- `updateApk` - 检查APK更新
- `showControl` - 打开遥控页面
- `takePhoto` - 拍照功能

**功能**：
- 单个接口测试
- 批量测试所有Production接口
- 批量测试所有Demo接口
- 实时显示响应结果

#### 🔐 Token测试 (test_token.html)
**专注于Token存储和获取**

**测试流程**：
1. 保存Token（带用户信息）
2. 获取Token验证保存成功
3. 查看完整的Token数据

**特点**：
- 精美的渐变背景UI
- 完整的测试流程
- 清晰的步骤说明

#### 🤖 机器人控制测试 (test_robot_control.html)
**测试机器人相关功能**

**功能**：
- 切换运行模式（睡眠/静息/探索）
- 查询电量（显示手机和机器人电量）
- 打开遥控页面

**特点**：
- 可视化的电量显示
- 交互式的模式切换按钮
- 自动查询电量

#### 🌐 预定义页面测试
- 登录页面
- 注册页面
- 个人资料页面
- 帮助页面

#### ⚙️ 自定义URL测试
输入任意URL进行测试

---

## 🔧 依赖注入说明

### ✅ 已解决的注入问题

**问题**：某些Executor需要`@Inject constructor`，直接在Compose中创建会导致闪退

**解决方案**：

```kotlin
// ✅ 正确做法：使用LocalContext和remember
val context = LocalContext.current
val commandHandler = remember(context, userDataManager) {
    CommandHandlerBuilder()
        // 需要Context的Executor - 手动创建
        .register("updateApk", UpdateApkExecutor(context))
        .register("switchMode", SwitchModeExecutor(context))
        .register("checkBattery", CheckBatteryExecutor(context))
        .register("takePhoto", TakePhotoExecutor(context))
        
        // 需要UserDataManager的Executor - 使用注入的实例
        .register("saveToken", SaveTokenExecutor(userDataManager))
        .register("getToken", GetTokenExecutor(userDataManager))
        
        // 已注入的Executor - 直接使用
        .register("getDeviceInfo", getDeviceInfoExecutor)
        
        // 无依赖的Executor - 直接创建
        .register("showControl", ShowControlExecutor())
        .build()
}
```

### ❌ 错误做法（会闪退）

```kotlin
// ❌ 错误：在Hilt之外创建需要@Inject的对象
val executor = UpdateApkExecutor(context) // 如果构造函数有@Inject会失败

// ❌ 错误：没有使用remember，每次recompose都创建新实例
CommandHandlerBuilder()
    .register("cmd", SomeExecutor())
    .build()
```

---

## 🐛 调试技巧

### 1. Chrome远程调试

1. 在Chrome浏览器中打开 `chrome://inspect`
2. 找到您的设备和WebView
3. 点击 **inspect** 打开DevTools
4. 可以查看Console日志、Network请求等

### 2. Logcat日志

```bash
# 查看WebView相关日志
adb logcat | grep WebView

# 查看命令执行日志
adb logcat | grep "executeCommand"

# 查看响应日志
adb logcat | grep "onNativeResponse"
```

### 3. 测试检查清单

- [ ] AndroidBridge是否就绪？
- [ ] 命令名称是否正确？
- [ ] 参数格式是否正确（JSON格式）？
- [ ] 是否实现了`window.onNativeResponse`回调？
- [ ] 查看Logcat是否有错误日志

---

## 📊 接口响应格式

### 成功响应
```json
{
  "code": 1,
  "data": {
    // 具体数据
  },
  "message": "success"
}
```

### 失败响应
```json
{
  "code": -1,
  "data": {},
  "message": "错误描述"
}
```

---

## 🎯 各接口详细说明

### saveToken
**输入**：
```json
{
  "token": "string (必需)",
  "refreshToken": "string (可选)",
  "userId": "string (可选)",
  "username": "string (可选)",
  "email": "string (可选)"
}
```

**输出**：
```json
{
  "code": 1,
  "data": {
    "saved": true,
    "userId": "user123",
    "username": "张三"
  }
}
```

### getToken
**输入**：`{}`

**输出**：
```json
{
  "code": 1,
  "data": {
    "hasToken": true,
    "token": "xxx",
    "refreshToken": "yyy",
    "userId": "user123",
    "username": "张三",
    "email": "user@example.com",
    "loginTime": 1234567890
  }
}
```

### getDeviceInfo
**输入**：`{}`

**输出**：
```json
{
  "code": 1,
  "data": {
    "androidId": "xxx",
    "model": "Pixel 6",
    "brand": "Google",
    "manufacturer": "Google",
    "androidVersion": "13",
    "sdkVersion": 33,
    "appVersion": "1.0.0",
    "appVersionCode": 1,
    "batteryLevel": 85,
    "isCharging": true,
    "batteryHealth": "good",
    "screenWidth": 1080,
    "screenHeight": 2400,
    "screenDensity": 2.75
  }
}
```

### switchMode
**输入**：
```json
{
  "mode": 1  // 1=睡眠, 2=静息, 3=探索
}
```

**输出**：
```json
{
  "code": 1,
  "data": {
    "mode": 2,
    "modeName": "静息模式",
    "message": "模式切换成功（Demo模式）",
    "timestamp": 1234567890
  }
}
```

### checkBattery
**输入**：`{}`

**输出**：
```json
{
  "code": 1,
  "data": {
    "mobile": 85,
    "robot": 72,
    "mobileCharging": true,
    "robotCharging": false,
    "mobileHealth": "good",
    "robotStatus": "demo_mode",
    "timestamp": 1234567890
  }
}
```

### updateApk
**输入**：`{}`

**输出**（Demo）：
```json
{
  "code": 1,
  "data": {
    "hasUpdate": false,
    "currentVersion": "1.0.0",
    "latestVersion": "1.0.0",
    "message": "已是最新版本（Demo模式）",
    "apiUrl": "https://robottest.huakefuture.com/api/version",
    "downloadPath": "/data/user/0/.../files/updates"
  }
}
```

### showControl
**输入**：`{}`

**输出**（Demo）：
```json
{
  "code": 1,
  "data": {
    "opened": true,
    "targetScreen": "ChassisControlScreen",
    "message": "遥控页面已打开（Demo模式）"
  }
}
```

### takePhoto
**输入**：
```json
{
  "id": 12345  // 照片关联ID
}
```

**输出**（Demo）：
```json
{
  "code": 1,
  "data": {
    "id": 12345,
    "photoPath": "/storage/.../Pictures/robot_photo_12345.jpg",
    "timestamp": 1234567890,
    "message": "拍照功能准备就绪（Demo模式）",
    "status": "demo"
  }
}
```

---

## ⚠️ 注意事项

### Production vs Demo

| 类型 | 说明 | 接口 |
|------|------|------|
| **Production** | 完整实现，可用于生产 | saveToken, getToken, getDeviceInfo |
| **Demo** | 演示版本，部分功能模拟 | updateApk, showControl, switchMode, checkBattery, takePhoto |

### Demo接口的局限性

1. **updateApk**：
   - ❌ 未实现真实的网络请求
   - ❌ 未实现APK下载
   - ✅ 返回当前版本信息

2. **showControl**：
   - ❌ 未实现真实的页面导航
   - ✅ 记录日志并返回成功

3. **switchMode**：
   - ✅ 保存模式到SharedPreferences
   - ❌ 未实现与机器人主控通信
   - ❌ 未实现具体模式行为

4. **checkBattery**：
   - ✅ 获取真实的手机电量
   - ❌ 机器人电量为模拟数据

5. **takePhoto**：
   - ❌ 未实现真实的相机功能
   - ✅ 返回模拟的照片路径

---

## 🚀 快速测试流程

### 1分钟快速测试
1. 打开 **完整接口测试** 页面
2. 点击 **测试所有Production接口**
3. 查看结果区域的响应
4. 确认所有接口返回`code: 1`

### 5分钟完整测试
1. **Token测试**：保存→获取→验证
2. **设备信息**：查看设备详细信息
3. **机器人控制**：切换模式→查询电量
4. **其他功能**：检查更新、拍照等

### 自定义测试
1. 在自定义URL输入您的Web页面地址
2. 确保页面集成了AndroidBridge
3. 测试您的具体业务逻辑

---

## 📞 问题排查

### 问题1：AndroidBridge未找到
**原因**：WebView未正确初始化或接口未注入

**解决**：
- 确认WebViewTestScreen正确注册了所有命令
- 检查Logcat是否有错误日志

### 问题2：命令无响应
**原因**：命令名称错误或参数格式错误

**解决**：
- 检查命令名称拼写（区分大小写）
- 确认参数是有效的JSON对象
- 查看Logcat日志

### 问题3：应用闪退
**原因**：依赖注入问题

**解决**：
- ✅ 使用LocalContext获取Context
- ✅ 使用remember包裹commandHandler
- ✅ 不要在Compose之外使用@Inject的构造函数

---

## 📚 相关文档

- `implementation_result.json` - 接口实现详细文档
- `craft/20251101_1530_webview_interface_implementation.md` - 完整Q&A文档
- `README.md` - WebView框架说明
- `WEB_INTEGRATION_GUIDE.md` - Web端集成指南

---

**最后更新**：2025-11-01  
**测试环境**：Android 8.0+  
**状态**：✅ 可用

