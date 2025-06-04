# rivekit 集成与 UI 替换操作问答记录

---

**Q: 尝试合并 rivekit，要求：**
1. 主项目文件引入 rivekit
2. presentation文件夹为UI目录，尝试替换现有的MainActivity为rivekit的UI
3. rivekit的使用文档在@README.md 
4. 集成后，把你集成的过程，生成一个文档

**A:**

### rivekit 集成与 UI 替换操作说明

#### 1. 主项目文件引入 rivekit

- 在 `settings.gradle.kts` 中，添加 rivekit 模块（已取消注释）：
  ```kotlin
  include(":app", ":domain", ":data", ":presentation", ":rivekit")
  ```
- 在 `app/build.gradle.kts` 的 dependencies 中，添加 rivekit 依赖（已取消注释）：
  ```kotlin
  implementation(project(":rivekit"))
  ```

#### 2. presentation 文件夹为 UI 目录，替换 MainActivity 为 rivekit UI

- 打开 `presentation/src/main/kotlin/app/web/drjackycv/presentation/main/MainActivity.kt`
- 移除原有的主题切换、DataStore、MyApp 相关逻辑和依赖。
- 替换 `setContent` 内容为 rivekit 示例 UI：

  ```kotlin
  import com.devbrackets.rive.sample.SimpleExample
  import com.devbrackets.rive.ui.theme.RiveSampleTheme

  override fun onCreate(savedInstanceState: Bundle?) {
      super.onCreate(savedInstanceState)
      setContent {
          RiveSampleTheme {
              SimpleExample()
          }
      }
      onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
          override fun handleOnBackPressed() {
              finish()
          }
      })
  }
  ```

- 移除了所有与主题切换、DataStore、Job、Hilt 注入相关的字段和方法，精简为只展示 rivekit 动画。

#### 3. 参考 rivekit 使用文档

- 参考 `rivekit/README.md`，集成方式与示例代码完全一致，直接在 Compose 中调用 `SimpleExample()` 并用 `RiveSampleTheme` 包裹。

#### 4. 集成过程文档

##### 步骤总结

1. **模块引入**  
   - settings.gradle.kts 添加 `:rivekit`
   - app/build.gradle.kts 添加 `implementation(project(":rivekit"))`

2. **UI 替换**  
   - MainActivity 只保留 rivekit 动画演示 UI，移除原有主题切换和业务逻辑。

3. **代码精简**  
   - 移除无用 import、字段、方法，保持 MainActivity 简洁。

4. **参考文档**  
   - 按照 `rivekit/README.md` 推荐方式集成和调用。

---

如需进一步自定义 rivekit 动画或主题，可参考 `rivekit` 模块下的 `components` 和 `ui/theme` 目录，或直接修改 `SimpleExample` 组件。 