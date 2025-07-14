# 屏幕亮度控制功能说明

## 概述

本项目已成功添加了完整的屏幕亮度控制功能，包括亮度调高、调低、设置具体亮度值和自动亮度开关等功能。

## 功能特性

### 1. 亮度调高 (F0301)
- **触发词**: "亮度调高", "屏幕亮一点", "亮度+", "亮度调高一点", "亮度调高一些", "屏幕调亮", "调亮屏幕", "增加亮度", "提高亮度", "屏幕更亮", "亮度增加", "调高亮度"
- **功能**: 提高设备屏幕亮度
- **参数提取**: 
  - `increaseAmount`: 增加的亮度值 (20/30/50)
  - `isImmediate`: 是否立即执行

### 2. 亮度调低 (F0302)
- **触发词**: "亮度调低", "屏幕暗一点", "亮度-", "亮度调低一点", "亮度调低一些", "屏幕调暗", "调暗屏幕", "减少亮度", "降低亮度", "屏幕更暗", "亮度减少", "调低亮度", "暗一点", "暗一些"
- **功能**: 降低设备屏幕亮度
- **参数提取**:
  - `decreaseAmount`: 减少的亮度值 (20/30/50)
  - `isImmediate`: 是否立即执行

### 3. 设置亮度 (F0303)
- **触发词**: "亮度设为", "屏幕亮度设为", "设置亮度", "亮度设置为", "设置亮度为", "亮度调为", "亮度调到", "屏幕亮度调到", "屏幕亮度调为", "亮度调到百分之", "屏幕亮度调到百分之", "亮度设为百分之", "屏幕亮度设为百分之", "设置亮度为百分之", "亮度设置为百分之"
- **功能**: 设置设备屏幕亮度到指定级别
- **参数提取**:
  - `brightnessLevel`: 亮度百分比 (0-100)
- **支持格式**:
  - 阿拉伯数字: "亮度设为50", "设置亮度为80"
  - 中文数字: "屏幕亮度调到百分之三十", "亮度设为百分之五十"
  - 混合格式: "亮度调到百分之75", "屏幕亮度设为40%"

### 4. 自动亮度开关 (F0304)
- **触发词**: "自动亮度", "自动调节亮度", "自动亮度调节", "亮度自动调节", "自动亮度开关", "亮度自动", "自动调光", "调光自动"
- **功能**: 开启或关闭自动亮度调节
- **参数提取**:
  - `enableAuto`: 是否开启自动亮度 (true/false/null表示切换)

## 技术实现

### 1. 指令定义
- 位置: `domain/src/main/kotlin/app/web/drjackycv/domain/command/Commands.kt`
- 新增指令类:
  - `BrightnessUpCommand`
  - `BrightnessDownCommand`
  - `BrightnessSetCommand`
  - `AutoBrightnessCommand`

### 2. 系统控制器接口
- 位置: `domain/src/main/kotlin/app/web/drjackycv/domain/command/SystemController.kt`
- 新增接口:
  - `BrightnessController`
  - `BrightnessMode` 枚举
  - `BrightnessResult` 数据类

### 3. 指令处理器
- 位置: `data/src/main/kotlin/app/web/drjackycv/data/command/SystemCommandHandler.kt`
- 新增处理方法:
  - `handleBrightnessUp()`
  - `handleBrightnessDown()`
  - `handleBrightnessSet()`
  - `handleAutoBrightness()`

### 4. 指令注册
- 位置: `data/src/main/kotlin/app/web/drjackycv/data/command/DefaultCommandRegistry.kt`
- 注册新的亮度控制指令到系统处理器

## 权限要求

所有亮度控制功能都需要以下权限:
- `android.permission.WRITE_SETTINGS`

## 使用示例

### 语音指令示例
```
用户: "亮度调高一点"
系统: "屏幕亮度已调高至 65%"

用户: "屏幕暗一些"
系统: "屏幕亮度已调低至 45%"

用户: "亮度设为80"
系统: "屏幕亮度已设置为 80%"

用户: "屏幕亮度调到百分之三十"
系统: "屏幕亮度已设置为 30%"

用户: "亮度设为百分之五十"
系统: "屏幕亮度已设置为 50%"

用户: "开启自动亮度"
系统: "已开启自动亮度调节"
```

### 代码调用示例
```kotlin
// 创建指令实例
val brightnessUpCommand = BrightnessUpCommand()
val brightnessDownCommand = BrightnessDownCommand()
val brightnessSetCommand = BrightnessSetCommand()
val autoBrightnessCommand = AutoBrightnessCommand()

// 检查指令匹配
val input = "亮度调高一点"
val matchResult = brightnessUpCommand.matches(input)
if (matchResult.matched) {
    // 执行指令处理
    val result = systemCommandHandler.handle(brightnessUpCommand, input, context)
    println(result.response)
}
```

## 测试

### 测试文件
- 位置: `domain/src/main/kotlin/app/web/drjackycv/domain/command/BrightnessCommandTest.kt`
- 功能: 验证所有亮度控制指令的匹配和参数提取功能

### 验证器
- 位置: `domain/src/main/kotlin/app/web/drjackycv/domain/command/BrightnessCommandValidator.kt`
- 功能: 验证所有亮度控制指令的正确性和完整性

### 运行测试
```kotlin
// 运行基本测试
BrightnessCommandTest.runAllTests()

// 运行验证器
val validationResult = BrightnessCommandValidator.validateAllBrightnessCommands()
BrightnessCommandValidator.printValidationResult(validationResult)
```

## 注意事项

1. **权限检查**: 所有亮度控制操作都会检查 `WRITE_SETTINGS` 权限
2. **亮度范围**: 系统亮度值范围为 0-255，用户界面显示为 0-100%
3. **自动亮度**: 开启自动亮度时会切换到系统自动调节模式
4. **错误处理**: 所有操作都包含完整的异常处理和用户友好的错误提示

## 扩展性

该亮度控制系统设计具有良好的扩展性:
- 可以轻松添加新的亮度控制指令
- 支持自定义亮度调节步长
- 可以集成更复杂的亮度调节算法
- 支持不同设备的亮度控制特性

## 版本历史

- **v1.0**: 初始版本，包含基本的亮度调高、调低、设置和自动亮度功能
- 支持多种触发词和自然语言输入
- 完整的参数提取和错误处理
- 与现有命令系统完全集成 