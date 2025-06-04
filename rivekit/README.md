# rivekit 模块集成与使用说明

## 简介

`rivekit` 是本项目（AiRobot-Android）下的独立动画与 UI 组件库模块，基于 Jetpack Compose、ViewModel、Kotlin 协程等现代 Android 技术栈，集成了 Rive 动画能力。

---

## 1. 集成 rivekit 模块

### 1.1 注册模块

确保在根目录的 `settings.gradle.kts` 中已包含：

```kotlin
include(":rivekit")
```

### 1.2 添加依赖

在主 app 或其他模块的 `build.gradle.kts` 中添加：

```kotlin
implementation(project(":rivekit"))
```

---

## 2. 依赖说明

`rivekit` 已内置以下依赖（版本与项目统一）：
- Jetpack Compose
- Jetpack ViewModel
- Kotlin Extensions (core-ktx)
- 协程（kotlinx-coroutines-android）
- lifecycle-runtime-ktx
- Rive 官方 Android SDK

如需自定义依赖版本，请在主 app 的 `build.gradle.kts` 中覆盖。

---

## 3. 用法示例

### 3.1 基本用法

在 Compose 代码中直接调用 rivekit 组件：

```kotlin
import com.devbrackets.rive.components.ExampleAnimation
import com.devbrackets.rive.components.ExampleAnimationType

@Composable
fun Demo() {
    ExampleAnimation(type = remember { mutableStateOf(ExampleAnimationType.Success) })
}
```

### 3.2 主题与资源

- rivekit 默认集成了主题、颜色、字符串等资源。
- 如需自定义主题或资源，可在主 app 的 `res/values` 下覆盖同名资源（如 `colors.xml`、`themes.xml` 等）。

---

## 4. 目录结构说明

```
rivekit/
├── src/
│   └── main/
│       ├── java/com/devbrackets/rive/  # 组件、UI、示例代码
│       ├── res/                        # 资源文件
│       └── AndroidManifest.xml         # Library 级配置
├── build.gradle.kts                    # 依赖与构建配置
└── README.md                           # 使用文档
```

---

## 5. 进阶说明

- rivekit 仅作为 UI/动画组件库，不包含具体业务逻辑。
- 可在多个 app 或模块中复用。
- 如需扩展组件，建议在 `com.devbrackets.rive.components` 下新增。

---

## 6. 常见问题

- **资源冲突**：如遇资源名冲突，建议主 app 侧覆盖或重命名。
- **依赖冲突**：如需升级依赖版本，建议统一在根项目 `libs.versions.toml` 中调整。

---

如有更多问题，请联系维护者或查阅源码注释。 