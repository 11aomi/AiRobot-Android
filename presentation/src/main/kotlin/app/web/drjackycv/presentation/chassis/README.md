# 小车控制模块 (Chassis Control Module)

## 概述
基于MVVM模式实现的小车控制界面，参考原始XML布局 `activity_remote_control.xml` 设计。

## 架构

### ViewModel层
- **ChassisViewModel**: 核心ViewModel，管理小车控制状态
- **ChassisControlState**: 数据类，包含所有小车状态信息

### View层
- **ChassisControlScreen**: 主控制界面
- **AdvancedJoystickView**: 自定义摇杆组件
- **ChassisDataView**: 底盘数据显示组件

## 功能特性

### 1. 摇杆控制
- 真实拖拽手势支持
- 自动回弹到中心
- 归一化坐标输出 (-1 到 1)
- 实时速度计算

### 2. 状态显示
- 速度显示 (cm/s)
- 距离显示 (cm)
- 角度控制 (0-60°)
- 传感器状态指示

### 3. 控制功能
- 头灯开关控制
- 角度调节滑块
- 传感器状态监控
- 连接状态显示

## 界面布局

```
[返回]  小车控制
┌─────────────────────────────────┐
│ 速度: 0 cm/s    距离: 0 cm      │
└─────────────────────────────────┘

[摇杆]  [机器人模型+传感器]  [角度控制]
                                [头灯控制]
```

## 导航集成

已集成到主界面导航系统：
- 路由: `chassis_control`
- 侧边栏按钮: "小车控制"
- 支持返回主页

## 使用方式

```kotlin
// 在Navigation中调用
ChassisControlRoute(
    onBackClick = { navController.popBackStack() }
)

// 在MainPage中显示状态
ChassisDataView()
```

## 状态管理

所有状态通过 StateFlow 管理，支持：
- 实时状态更新
- UI自动重组
- 状态持久化（可扩展）

## 扩展点

- 添加网络通信层
- 实现真实硬件控制
- 添加更多传感器支持
- 增强手势识别 