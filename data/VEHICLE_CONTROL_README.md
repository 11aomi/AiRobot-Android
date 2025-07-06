# OpenBot 车辆控制系统

## 概述

本项目为 OpenBot Android 应用提供了完整的车辆控制系统，实现了与 ESP32 设备的通信、车辆运动控制、传感器数据采集和状态管理等功能。

## 系统架构

### 核心组件

1. **协议层 (Protocol Layer)**
   - `VehicleProtocol` - ASCII 协议命令生成
   - `VehicleResponseParser` - 设备响应解析

2. **控制层 (Control Layer)**
   - `VehicleControlManager` - 统一的车辆控制管理器
   - `VehicleControlUtils` - 便捷的控制工具和预设模式

3. **数据层 (Data Layer)**
   - `RobotStatus` - 机器人状态数据模型
   - BLE 通信接口集成

4. **依赖注入 (Dependency Injection)**
   - `VehicleControlModule` - Hilt 模块配置

## 功能特性

### 🚗 车辆运动控制
- 前进、后退、转向、停止
- 精确的双轮差速控制
- 预设运动模式（圆形、方形、8字形路径）
- 基于传感器的自适应速度调整

### 💡 灯光控制系统
- 前灯、后灯亮度控制
- 多色状态 LED（红、绿、蓝、黄、青、洋红、白）
- 转向指示灯和双闪警示灯
- 灯光测试序列

### 📡 传感器数据采集
- 实时电池电压监控
- 超声波距离传感器
- 轮速传感器
- 可配置的数据上报频率

### 🔄 通信管理
- 自动重连机制
- 心跳包保活
- 数据缓冲和批处理
- 错误处理和恢复

### 🛠️ 系统功能
- 设备功能查询
- 系统自检序列
- 演示模式
- 安全关机流程

## 使用方法

### 基本设置

```kotlin
// 依赖注入
@Inject
lateinit var vehicleControlManager: VehicleControlManager

// 连接设备
lifecycleScope.launch {
    val success = vehicleControlManager.connect(bleDevice)
    if (success) {
        // 连接成功，可以开始控制
    }
}
```

### 车辆控制

```kotlin
// 基本运动控制
vehicleControlManager.forward(speed = 150)
vehicleControlManager.backward(speed = 150)
vehicleControlManager.turnLeft(speed = 100)
vehicleControlManager.turnRight(speed = 100)
vehicleControlManager.stop()

// 精确控制
vehicleControlManager.move(left = 100, right = 150) // 左轮100，右轮150

// 灯光控制
vehicleControlManager.headlightsOn()
vehicleControlManager.setStatusLed('g', 1) // 绿色常亮
vehicleControlManager.hazardLights() // 双闪警示灯
```

### 高级功能

```kotlin
// 使用预设运动模式
VehicleControlUtils.driveSquare(vehicleControlManager)
VehicleControlUtils.driveCircle(vehicleControlManager)
VehicleControlUtils.driveFigureEight(vehicleControlManager)

// 系统测试
VehicleControlUtils.systemSelfTest(vehicleControlManager)
VehicleControlUtils.lightTest(vehicleControlManager)

// 自适应控制
val robotState = vehicleControlManager.robotState.value
val adjustedSpeed = VehicleControlUtils.adjustSpeedByDistance(
    vehicleControlManager,
    robotState.sonar,
    targetSpeed = 150
)
```

### 状态监控

```kotlin
// 监听机器人状态
vehicleControlManager.robotState.collect { status ->
    status.battery?.let { voltage ->
        Log.d(TAG, "电池电压: ${voltage}V")
    }
    
    status.sonar?.let { distance ->
        Log.d(TAG, "障碍物距离: ${distance}cm")
    }
    
    status.wheelSpeed?.let { (left, right) ->
        Log.d(TAG, "轮速: 左=$left, 右=$right")
    }
}

// 监听连接状态
vehicleControlManager.isConnected.collect { connected ->
    if (connected) {
        Log.d(TAG, "设备已连接")
    } else {
        Log.d(TAG, "设备已断开")
    }
}

// 监听错误信息
vehicleControlManager.lastError.collect { error ->
    error?.let {
        Log.e(TAG, "控制错误: $it")
    }
}
```

## 协议规范

### 命令格式 (Android → ESP32)

| 命令类型 | 格式 | 示例 | 说明 |
|---------|------|------|------|
| 运动控制 | `c{left},{right}\n` | `c150,150\n` | 左轮150，右轮150 |
| LED控制 | `l{front},{back}\n` | `l255,0\n` | 前灯255，后灯0 |
| 状态LED | `s_{color}{state}\n` | `s_g1\n` | 绿色常亮 |
| 转向灯 | `i{left},{right}\n` | `i1,0\n` | 左转向灯开启 |
| 心跳包 | `h{timeout}\n` | `h5000\n` | 5秒超时 |
| 传感器配置 | `d_{type}{interval}\n` | `d_s200\n` | 声纳200ms间隔 |
| 功能查询 | `f\n` | `f\n` | 查询设备功能 |

### 响应格式 (ESP32 → Android)

| 数据类型 | 格式 | 示例 | 说明 |
|---------|------|------|------|
| 电池电压 | `v{voltage}` | `v12.5` | 12.5V |
| 声纳距离 | `s{distance}` | `s25.4` | 25.4cm |
| 轮速数据 | `w{left},{right}` | `w125.5,130.2` | 左轮125.5，右轮130.2 |
| 准备状态 | `r` | `r` | 设备就绪 |
| 功能配置 | `f{features}` | `fRTR_TT:v:i:s:lf:` | 支持的功能列表 |

## 错误处理

系统提供了完善的错误处理机制：

1. **连接错误** - 自动重连（最多3次）
2. **通信超时** - 心跳包检测和恢复
3. **数据解析错误** - 保留原始数据，记录错误
4. **命令发送失败** - 重试机制和错误报告

## 性能优化

1. **数据缓冲** - 100ms 防抖处理，减少频繁更新
2. **并行处理** - 数据接收和命令发送分离
3. **内存管理** - 及时清理资源，避免内存泄漏
4. **协程管理** - 使用 SupervisorJob 保证稳定性

## 测试

完整的单元测试覆盖：

```bash
# 运行协议测试
./gradlew :data:testDebugUnitTest --tests "*VehicleProtocolTest*"
```

测试内容包括：
- 协议生成正确性
- 响应解析准确性
- 边界条件处理
- 错误情况恢复
- 多行数据合并
- 增量状态更新

## 配置选项

可以通过修改以下常量来调整系统行为：

```kotlin
// VehicleControlManager.kt
private const val DEFAULT_HEARTBEAT_INTERVAL = 2000L // 心跳间隔
private const val MAX_RETRY_ATTEMPTS = 3 // 最大重试次数
private const val RECEIVE_BUFFER_TIMEOUT = 100L // 接收缓冲超时

// VehicleControlUtils.kt
object Speed {
    const val SLOW = 80    // 慢速
    const val NORMAL = 150 // 正常速度
    const val FAST = 220   // 快速
}
```

## 故障排除

### 常见问题

1. **设备连接失败**
   - 检查 BLE 权限
   - 确认设备在范围内
   - 重启蓝牙适配器

2. **命令无响应**
   - 检查心跳包状态
   - 验证协议格式
   - 查看错误日志

3. **数据解析错误**
   - 检查设备固件版本
   - 验证协议兼容性
   - 查看原始数据格式

### 调试日志

系统提供详细的调试日志，使用标签过滤：

```bash
adb logcat | grep -E "(VehicleControl|VehicleProtocol|VehicleResponse)"
```

## 扩展开发

### 添加新的控制命令

1. 在 `VehicleProtocol` 中添加命令生成方法
2. 在 `VehicleResponseParser` 中添加响应解析逻辑
3. 在 `VehicleControlManager` 中添加高级接口
4. 编写对应的单元测试

### 自定义运动模式

继承或扩展 `VehicleControlUtils`：

```kotlin
object CustomControlModes {
    suspend fun driveSpiral(
        controlManager: VehicleControlManager,
        duration: Long = 5000L
    ): Boolean {
        // 实现螺旋运动逻辑
    }
}
```

## 版本历史

- **v1.0.0** - 初始版本，基本控制功能
- **v1.1.0** - 增加传感器支持和自适应控制
- **v1.2.0** - 完善错误处理和重连机制
- **v1.3.0** - 添加预设运动模式和灯光测试

## 许可证

本项目遵循 MIT 许可证，详见项目根目录的 LICENSE 文件。 