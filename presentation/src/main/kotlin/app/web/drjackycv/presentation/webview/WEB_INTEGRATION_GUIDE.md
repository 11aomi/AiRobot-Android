# Web端集成指南

**适用对象**：Web前端开发团队  
**更新时间**：2025-10-24

---

## 📋 概述

本文档提供Web端与Android Native的数据交互方法，基于统一的JSON命令协议。

### 核心原理

- Web端通过 `window.AndroidBridge.executeCommand()` 调用Native功能
- Native执行完成后通过 `window.onNativeResponse()` 返回结果
- 所有交互都使用JSON格式

---

## 🔌 接口检测

### 检查接口是否可用

```javascript
// 方法1: 检查接口对象是否存在
if (window.AndroidBridge) {
    console.log("AndroidBridge已加载");
}

// 方法2: 调用isReady方法
if (window.AndroidBridge && window.AndroidBridge.isReady()) {
    console.log("AndroidBridge已就绪");
}

// 方法3: 获取接口版本
if (window.AndroidBridge) {
    const version = window.AndroidBridge.getInterfaceVersion();
    console.log("接口版本:", version);
}
```

### 推荐的初始化方式

```javascript
// 在页面加载完成后初始化
window.addEventListener('load', function() {
    if (window.AndroidBridge && window.AndroidBridge.isReady()) {
        console.log("✅ Android接口已就绪");
        console.log("📱 接口版本:", window.AndroidBridge.getInterfaceVersion());
        
        // 初始化你的应用
        initApp();
    } else {
        console.warn("⚠️ Android接口未就绪，应用运行在浏览器中");
        
        // 浏览器环境的兜底逻辑
        initWebOnlyMode();
    }
});
```

---

## 📤 调用Native功能

### 通用调用格式

```javascript
/**
 * 调用Native功能
 * @param {string} commandName - 命令名称
 * @param {object} data - 命令参数
 */
function callNative(commandName, data) {
    if (!window.AndroidBridge || !window.AndroidBridge.executeCommand) {
        console.error("AndroidBridge不可用");
        return;
    }
    
    const command = {
        cmd: commandName,
        data: data
    };
    
    try {
        window.AndroidBridge.executeCommand(JSON.stringify(command));
        console.log(`✅ 已发送命令: ${commandName}`, data);
    } catch (error) {
        console.error(`❌ 发送命令失败: ${commandName}`, error);
    }
}
```

---

## 📥 接收Native响应

### 设置全局响应处理器

```javascript
/**
 * Native响应回调
 * @param {object} response - 响应对象
 * @param {number} response.code - 状态码 (1=成功, 0=失败)
 * @param {string} response.message - 错误信息
 * @param {object} response.data - 返回数据
 */
window.onNativeResponse = function(response) {
    console.log("收到Native响应:", response);
    
    if (response.code === 1) {
        // 成功
        console.log("✅ 操作成功");
        console.log("返回数据:", response.data);
        handleNativeSuccess(response.data);
    } else {
        // 失败
        console.error("❌ 操作失败:", response.message);
        handleNativeError(response.message);
    }
};

function handleNativeSuccess(data) {
    // 处理成功响应
    // 根据data内容更新UI
}

function handleNativeError(message) {
    // 处理错误
    alert("操作失败: " + message);
}
```

---

## 🎯 具体功能调用

### 1. 保存登录Token

**场景**：用户登录成功后，将token保存到Native

```javascript
/**
 * 保存登录Token到Native
 * @param {string} token - 访问token（必需）
 * @param {string} refreshToken - 刷新token（可选）
 * @param {object} userInfo - 用户信息（可选）
 */
function saveLoginToken(token, refreshToken, userInfo) {
    const command = {
        cmd: "saveToken",
        data: {
            token: token,                           // 必需
            refreshToken: refreshToken,             // 可选
            userId: userInfo?.id,                   // 可选
            username: userInfo?.username,           // 可选
            email: userInfo?.email,                 // 可选
            avatar: userInfo?.avatar                // 可选
        }
    };
    
    window.AndroidBridge.executeCommand(JSON.stringify(command));
}

// 使用示例
function onLoginSuccess(loginResponse) {
    const token = loginResponse.token;
    const refreshToken = loginResponse.refreshToken;
    const userInfo = {
        id: loginResponse.userId,
        username: loginResponse.username,
        email: loginResponse.email,
        avatar: loginResponse.avatar
    };
    
    saveLoginToken(token, refreshToken, userInfo);
}

// 响应处理
window.onNativeResponse = function(response) {
    if (response.code === 1 && response.data.saved) {
        console.log("✅ Token保存成功");
        console.log("用户ID:", response.data.userId);
        console.log("用户名:", response.data.username);
        
        // 跳转到主页
        window.location.href = "/#/home";
    } else {
        console.error("❌ Token保存失败:", response.message);
    }
};
```

### 2. 获取设备信息

**场景**：获取设备的基本信息（电量、型号等）

```javascript
/**
 * 获取设备信息
 */
function getDeviceInfo() {
    const command = {
        cmd: "getDeviceInfo",
        data: {}  // 无需参数
    };
    
    window.AndroidBridge.executeCommand(JSON.stringify(command));
}

// 使用示例
document.getElementById('btnGetDevice').addEventListener('click', function() {
    getDeviceInfo();
});

// 响应处理
window.onNativeResponse = function(response) {
    if (response.code === 1) {
        const device = response.data;
        
        console.log("📱 设备信息:");
        console.log("  Android ID:", device.androidId);
        console.log("  设备型号:", device.model);
        console.log("  品牌:", device.brand);
        console.log("  制造商:", device.manufacturer);
        console.log("  Android版本:", device.androidVersion);
        console.log("  SDK版本:", device.sdkVersion);
        console.log("  应用版本:", device.appVersion);
        console.log("  电量:", device.batteryLevel + "%");
        console.log("  是否充电:", device.isCharging);
        console.log("  电池健康:", device.batteryHealth);
        console.log("  屏幕尺寸:", device.screenWidth + "x" + device.screenHeight);
        
        // 更新UI
        updateDeviceInfoUI(device);
    }
};

function updateDeviceInfoUI(device) {
    document.getElementById('device-model').textContent = device.model;
    document.getElementById('battery-level').textContent = device.batteryLevel + '%';
    
    // 显示电池图标
    const batteryIcon = device.isCharging ? '🔌' : '🔋';
    document.getElementById('battery-icon').textContent = batteryIcon;
}
```

---

## 🔄 完整交互示例

### 登录页面完整实现

```html
<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>用户登录</title>
</head>
<body>
    <form id="loginForm">
        <input type="text" id="username" placeholder="用户名" required>
        <input type="password" id="password" placeholder="密码" required>
        <button type="submit">登录</button>
    </form>
    
    <div id="status"></div>

    <script>
        // ========== 初始化 ==========
        window.addEventListener('load', function() {
            if (window.AndroidBridge && window.AndroidBridge.isReady()) {
                console.log("✅ Android环境");
                document.getElementById('status').textContent = "Android应用环境";
            } else {
                console.log("🌐 Web环境");
                document.getElementById('status').textContent = "浏览器环境";
            }
        });
        
        // ========== 登录表单处理 ==========
        document.getElementById('loginForm').addEventListener('submit', async function(e) {
            e.preventDefault();
            
            const username = document.getElementById('username').value;
            const password = document.getElementById('password').value;
            
            try {
                // 调用登录API
                const response = await fetch('/api/login', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({ username, password })
                });
                
                const data = await response.json();
                
                if (data.success) {
                    console.log("✅ 登录成功");
                    
                    // 保存token到Native
                    saveTokenToNative(data);
                } else {
                    alert("登录失败: " + data.message);
                }
            } catch (error) {
                console.error("登录请求失败:", error);
                alert("网络错误，请重试");
            }
        });
        
        // ========== 保存Token到Native ==========
        function saveTokenToNative(loginData) {
            if (!window.AndroidBridge) {
                console.log("非Android环境，跳过Native保存");
                window.location.href = "/#/home";
                return;
            }
            
            const command = {
                cmd: "saveToken",
                data: {
                    token: loginData.token,
                    refreshToken: loginData.refreshToken,
                    userId: loginData.user.id,
                    username: loginData.user.username,
                    email: loginData.user.email,
                    avatar: loginData.user.avatar
                }
            };
            
            window.AndroidBridge.executeCommand(JSON.stringify(command));
        }
        
        // ========== Native响应处理 ==========
        window.onNativeResponse = function(response) {
            console.log("收到Native响应:", response);
            
            if (response.code === 1) {
                // Token保存成功，跳转主页
                console.log("✅ Token保存成功");
                window.location.href = "/#/home";
            } else {
                // Token保存失败
                console.error("❌ Token保存失败:", response.message);
                alert("Token保存失败，请重新登录");
            }
        };
    </script>
</body>
</html>
```

---

## 📊 命令列表

| 命令名称 | 说明 | 必需参数 | 可选参数 | 返回数据 |
|---------|------|---------|---------|---------|
| `saveToken` | 保存登录Token | `token` | `refreshToken`, `userId`, `username`, `email`, `avatar` | `saved`, `userId`, `username` |
| `getDeviceInfo` | 获取设备信息 | 无 | 无 | `androidId`, `model`, `brand`, `batteryLevel`, `isCharging`, 等 |

---

## 🛠️ 工具函数库

```javascript
/**
 * Android Native 交互工具库
 */
const AndroidBridge = {
    /**
     * 检查接口是否可用
     */
    isAvailable: function() {
        return window.AndroidBridge && 
               window.AndroidBridge.isReady && 
               window.AndroidBridge.isReady();
    },
    
    /**
     * 获取接口版本
     */
    getVersion: function() {
        if (this.isAvailable()) {
            return window.AndroidBridge.getInterfaceVersion();
        }
        return null;
    },
    
    /**
     * 执行命令
     */
    execute: function(commandName, data, onSuccess, onError) {
        if (!this.isAvailable()) {
            console.warn("AndroidBridge不可用");
            if (onError) onError("AndroidBridge不可用");
            return;
        }
        
        const command = {
            cmd: commandName,
            data: data || {}
        };
        
        // 临时保存回调
        this._pendingCallbacks = this._pendingCallbacks || {};
        this._pendingCallbacks[commandName] = { onSuccess, onError };
        
        window.AndroidBridge.executeCommand(JSON.stringify(command));
    },
    
    /**
     * 处理响应
     */
    handleResponse: function(response) {
        if (response.code === 1) {
            console.log("✅ 命令执行成功");
            // 可以在这里触发成功回调
        } else {
            console.error("❌ 命令执行失败:", response.message);
            // 可以在这里触发错误回调
        }
    }
};

// 设置全局响应处理器
window.onNativeResponse = function(response) {
    AndroidBridge.handleResponse(response);
};

// ========== 使用示例 ==========

// 保存Token
AndroidBridge.execute('saveToken', {
    token: 'xxx',
    username: '张三'
});

// 获取设备信息
AndroidBridge.execute('getDeviceInfo', {});
```

---

## ⚠️ 注意事项

### 1. 环境判断

始终检查接口是否可用，以支持Web和Android双环境：

```javascript
if (window.AndroidBridge && window.AndroidBridge.isReady()) {
    // Android环境
    callNativeFunction();
} else {
    // Web环境
    callWebFunction();
}
```

### 2. 异步处理

Native响应是异步的，通过 `window.onNativeResponse` 回调处理：

```javascript
// ❌ 错误：同步等待
callNative('getDeviceInfo', {});
const data = getResult();  // 不会立即得到结果

// ✅ 正确：异步回调
callNative('getDeviceInfo', {});
window.onNativeResponse = function(response) {
    const data = response.data;  // 在回调中处理结果
};
```

### 3. 错误处理

始终检查响应的 `code` 字段：

```javascript
window.onNativeResponse = function(response) {
    if (response.code === 1) {
        // 成功
    } else {
        // 失败，显示错误信息
        console.error(response.message);
    }
};
```

### 4. JSON格式

确保数据是有效的JSON格式：

```javascript
// ✅ 正确
const command = { cmd: "saveToken", data: { token: "xxx" } };

// ❌ 错误：函数不能序列化
const command = { cmd: "saveToken", data: { callback: function() {} } };
```

---

## 🐛 调试技巧

### 1. Chrome远程调试

在PC端Chrome浏览器访问 `chrome://inspect`，可以调试Android WebView

### 2. 控制台日志

在Web代码中添加详细日志：

```javascript
console.log("发送命令:", command);
console.log("收到响应:", response);
```

### 3. 接口测试

```javascript
// 测试接口是否可用
function testAndroidBridge() {
    console.log("========== Android Bridge 测试 ==========");
    console.log("1. 接口存在:", !!window.AndroidBridge);
    console.log("2. 接口就绪:", window.AndroidBridge?.isReady());
    console.log("3. 接口版本:", window.AndroidBridge?.getInterfaceVersion());
    console.log("==========================================");
}

testAndroidBridge();
```

---

## 📞 联系方式

如有问题，请联系Android团队。

---

**最后更新**: 2025-10-24  
**文档版本**: 1.0.0

