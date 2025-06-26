# MVVMTemplate 🧞‍

![Language](https://img.shields.io/badge/Kotlin-2.0.0-blue) ![License](https://img.shields.io/github/license/Drjacky/MVVMTemplate?logo=MIT) [![Actions Status](https://github.com/Drjacky/MVVMTemplate/workflows/Pre%20Merge%20Checks/badge.svg)](https://github.com/Drjacky/MVVMTemplate/actions) [![Build Status](https://github.com/Drjacky/MVVMTemplate/workflows/Android%20CI/badge.svg)](https://github.com/Drjacky/MVVMTemplate/actions) [![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=Drjacky_MVVMTemplate&metric=alert_status)](https://sonarcloud.io/dashboard?id=Drjacky_MVVMTemplate)
[![FOSSA Status](https://app.fossa.com/api/projects/git%2Bgithub.com%2FDrjacky%2FMVVMTemplate.svg?type=shield)](https://app.fossa.com/projects/git%2Bgithub.com%2FDrjacky%2FMVVMTemplate?ref=badge_shield)
[![Android Arsenal](https://img.shields.io/badge/Android%20Arsenal-MVVMTemplate-green.svg?style=flat)](https://android-arsenal.com/details/1/8368) [![CodeScene Code Health](https://codescene.io/projects/29433/status-badges/code-health)](https://codescene.io/projects/29433)
<!-- [![Known Vulnerabilities](https://snyk.io/test/github/Drjacky/MVVMTemplate/badge.svg)](https://snyk.io/test/github/Drjacky/MVVMTemplate) Snyk doesn't support kotlin dsl -->

##

<p align="center">
  <img width="300px" src="https://raw.githubusercontent.com/Drjacky/MVVMTemplate/master/gif/logo.svg" />
</p>

A simple Android template that lets you create an **Android** project quickly.

## How to use 👣

Just click
on [![Use this template](https://img.shields.io/badge/-Use%20this%20template-brightgreen)](https://github.com/Drjacky/MVVMTemplate/generate)
button to create a new repo starting from this template.

## Features 🕹

- 100% Kotlin-only template
- 100% [JetPack Compose](https://developer.android.com/jetpack/compose)
- Following [Clean Architecture approach](https://proandroiddev.com/mvvm-with-clean-architecture-c2c021e05c89)
- Following MVVM Architectural Design Pattern
- Template Project
- [RxJava 3](https://github.com/ReactiveX/RxJava) - Reactive Extensions for the JVM
- [Coroutines](https://developer.android.com/kotlin/coroutines) - A concurrency design pattern library
- [Flow](https://developer.android.com/kotlin/flow) - Built on top of coroutines and is stream of data that can be computed asynchronously
- Github Actions - CI
- [Hilt](https://dagger.dev/hilt/) - Dependency Injection framework
- [Paging V3](https://developer.android.com/topic/libraries/architecture/paging/v3-overview) - Pagination
- [OkHttp3](https://github.com/square/okhttp) - Network interceptor
- [Retrofit](https://github.com/square/retrofit) - HTTP client
- [Timber](https://github.com/JakeWharton/timber) - Log
- [Gson](https://github.com/google/gson) - JSON library
- [Material Components](https://github.com/material-components/material-components-android) - Material Design
- [Lottie](https://airbnb.design/lottie/) - Vector animation library
- [Kotlin DSL](https://docs.gradle.org/current/userguide/kotlin_dsl.html) - Alternative syntax to
  the Groovy DSL
- [Detekt](https://github.com/detekt/detekt) - Static code analysis for Kotlin
- [Gradle Doctor](https://github.com/runningcode/gradle-doctor) - Gradle build scan plugin
- [Navigation](https://developer.android.com/guide/navigation) - Navigate through the app
- [LeakCanary](https://square.github.io/leakcanary/) - Memory leak detection
- [Chucker](https://github.com/ChuckerTeam/chucker) - An HTTP inspector for Android & OkHTTP
- [StrictMode](https://developer.android.com/reference/android/os/StrictMode) - A developer tool
  which detects things you might be doing by accident
- [Dark/Light Theme](https://developer.android.com/guide/topics/ui/look-and-feel/darktheme) -
  Support dark/light themes
- [DataStore](https://developer.android.com/topic/libraries/architecture/datastore) - Data storage
  solution that allows you to store key-value pairs or typed objects
- [AutoDispose](https://uber.github.io/AutoDispose/) - Automatically binding the execution of RxJava
  streams to a provided scope
- [Dependency Analysis](https://github.com/autonomousapps/dependency-analysis-android-gradle-plugin)
  - Dependency analysis android gradle plugin
- [Sonatype Scan Gradle Plugin](https://github.com/sonatype-nexus-community/scan-gradle-plugin)-
  Gradle plugin that scans the dependencies of a Gradle project using Sonatype platforms: OSS Index
  and Nexus IQ Server.

## Under Development 🚧

- ~~Add CI~~
- ~~Use Kotlin DSL~~
- Add Espresso, Instrumentation & Unit tests
- ~~Use Animations. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/commit/2fc51ef6ff82c4d43168e3ae0124a30c4ec3bfff).~~
- ~~Use Hilt. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/commit/b8af89bb74e5d615e9704c9f3ce35befd11811ea).~~
- ~~Migrate to [Hilt 2.31](https://github.com/google/dagger/releases/tag/dagger-2.31). To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/commit/792d2ba54d214b3ef10862777fc386e7be5790f4).~~
- ~~Use Paging V3. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/pull/4/files).~~
- ~~Use ViewBinding. To see changes,
  click [here](https://github.com/Drjacky/MVVMTemplate/commit/cfc907532fa991cd8de3b295644bfdff88d67ceb).~~
- ~~Migrate to [JetPack Compose](https://developer.android.com/jetpack/compose)~~
- ~~Use detekt. To see changes,
  click [here](https://github.com/Drjacky/MVVMTemplate/pull/6/files).~~
- ~~Add coroutines and flow. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/pull/7/files).~~
- ~~Replace Preferences by DataStore. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/commit/285892ce098e2a069324910a213b78cac2e643e8).~~
- ~~Migrate from RxJava 2 to RxJava 3. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/pull/11).~~
- ~~Add Custom Rx Adapter for Network Response Handling. To see changes, click [here](https://github.com/Drjacky/MVVMTemplate/pull/13/files).~~

## Voice Assistant Feature 🎤

### Overview
The Voice Assistant feature allows users to interact with the application through voice commands. This implementation follows Clean Architecture principles and is fully integrated with the app's navigation system.

### Features
- Voice command recognition
- Real-time voice feedback
- Permission handling (RECORD_AUDIO, INTERNET)
- UI state management with visual feedback
- Seamless navigation integration

### Setup Requirements
1. Required Permissions (already added in AndroidManifest.xml):
   ```xml
   <uses-permission android:name="android.permission.RECORD_AUDIO" />
   <uses-permission android:name="android.permission.INTERNET" />
   ```

2. ViewBinding is enabled in presentation/build.gradle.kts:
   ```kotlin
   android {
       buildFeatures {
           viewBinding = true
       }
   }
   ```

### How to Use

1. **Navigation**
   - Access the voice assistant through the navigation graph
   - The feature is accessible via the `VoiceAssistantFragment`

2. **Usage Flow**
   - Click the microphone button to start voice recognition
   - Speak your command
   - The UI will show the current state (listening, processing, etc.)
   - Results will be displayed on screen

3. **Implementation in Your Activity/Fragment**
   ```kotlin
   // Navigate to Voice Assistant
   findNavController().navigate(R.id.action_to_voiceAssistantFragment)
   ```

4. **States and Feedback**
   The voice assistant provides visual feedback for different states:
   - Idle: Ready to start
   - Listening: Actively recording voice
   - Processing: Analyzing voice input
   - Result: Showing recognition results
   - Error: Displaying error messages

5. **Permissions**
   The feature automatically handles runtime permissions for:
   - RECORD_AUDIO permission
   - All necessary permission requests are handled internally

### Error Handling
- Permission denied scenarios are handled gracefully
- Network connectivity issues are reported to the user
- Recognition errors are displayed with appropriate messages

### Best Practices
1. Always test voice recognition in a quiet environment
2. Provide clear voice commands
3. Check for permission status before accessing the feature
4. Handle configuration changes appropriately

### Customization
You can customize the voice assistant by:
1. Modifying the UI in `fragment_voice_assistant.xml`
2. Adjusting recognition parameters in `VoiceAssistantFragment`
3. Adding custom voice commands and responses

### Technical Details
- Built using Clean Architecture principles
- Implements ViewBinding for view access
- Uses Android's built-in speech recognition
- Handles lifecycle events appropriately
- Integrated with navigation component

### Troubleshooting
1. **Permission Issues**
   - Ensure all required permissions are granted
   - Check AndroidManifest.xml for proper permission declarations

2. **Recognition Problems**
   - Verify internet connectivity
   - Check microphone access
   - Ensure proper audio input setup

3. **Navigation Issues**
   - Verify nav_graph.xml configuration
   - Check fragment declaration in navigation graph

For any additional issues or feature requests, please create an issue in the repository.

## CI 🏭

This template is using [**GitHub Actions**](https://github.com/Drjacky/MVVMTemplate/actions) as CI.

Available workflows listed as follows:
- [Validate Gradle Wrapper](.github/workflows/gradlew-validation.yml) - Checks the gradle wrapper has a valid checksum.
- [Pre Merge Checks](.github/workflows/pre-merge.yml) - Runs `build` task. 
- [Android](.github/workflows/android.yml) - Runs `assembleDebug` task.

## Tasks 🔧

- Gradle Doctor: `dependencyUpdates` - Displays the dependency updates for the project.
- Detekt: `detektAll` - Run the static Kotlin code analysis for the whole project at once.
- The Dependency Analysis: `buildHealth` - Provides advice for managing dependencies and other
  applied plugins.
- Sonatype Scan Gradle Plugin - AKA Sherlock Trunks: `ossIndexAudit` - Scans the dependencies of a
  Gradle project using Sonatype platforms; OSS Index and Nexus IQ Server.

## References 🧷

- [Rick and Morty API](https://rickandmortyapi.com/)
- [Right or Left animation by Marco Martina on LottieFiles](https://lottiefiles.com/21141-right-or-left)
- [Loading Beer animation by Hashim Irfan on LottieFiles](https://lottiefiles.com/30697-loading-beer-animation)

## Contributing 🤝

Feel free to open an issue or submit a pull request for any bugs/improvements.

## Result 📺
<img src="https://raw.githubusercontent.com/Drjacky/MVVMTemplate/master/gif/compose.gif" width="350px" height="700px" />

## License ⚖️
[![FOSSA Status](https://app.fossa.com/api/projects/git%2Bgithub.com%2FDrjacky%2FMVVMTemplate.svg?type=large)](https://app.fossa.com/projects/git%2Bgithub.com%2FDrjacky%2FMVVMTemplate?ref=badge_large)