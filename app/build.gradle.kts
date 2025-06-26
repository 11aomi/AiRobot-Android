import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.android.application")
    kotlin("android")
    id("kotlin-parcelize")
    id("com.google.dagger.hilt.android")
    alias(libs.plugins.compose.compiler)
    id("com.google.devtools.ksp")
    // 添加 Kotlin 序列化插件
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    buildFeatures {
        buildConfig = true
        compose = true
        viewBinding = true
        dataBinding = true
    }

    compileSdk = 34

    defaultConfig {
        multiDexEnabled = true
        applicationId = "app.web.drjackycv.mvvmtemplate"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
<<<<<<< first_lost_need_improve
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        javaCompileOptions.annotationProcessorOptions.arguments += mapOf(
            "room.schemaLocation" to "$projectDir/schemas"
        )
=======
        testInstrumentationRunner = libs.versions.testInstrumentationRunner.get()
        ksp {
            arg("room.schemaLocation", "$projectDir/schemas")
        }
>>>>>>> merge/voice
    }
    sourceSets {
        map { it.java.srcDir("src/${it.name}/kotlin") }
    }
    buildTypes {
        named("debug") {
            isMinifyEnabled = false
            isShrinkResources = false
            isDebuggable = true
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
            signingConfig = signingConfigs.getByName("debug")
        }
        named("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            setProguardFiles(
                listOf(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro"
                )
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packagingOptions {
        resources {
            excludes += listOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/*.kotlin_module",
                "META-INF/versions/9/previous-compilation-data.bin"
            )
            pickFirsts += listOf(
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties"
            )
        }
    }
    //testOptions.unitTests.returnDefaultValues = true
    namespace = "app.web.drjackycv.mvvmtemplate"
    lint {
        abortOnError = false
        disable.addAll(listOf("Instantiatable"))
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.3"
    }
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        jvmTarget = "17"
    }
}

configurations.all {
    resolutionStrategy {
        // 强制使用特定版本的JNA
        force("net.java.dev.jna:jna:5.13.0")
        // 排除可能冲突的模块
        exclude(group = "net.java.dev.jna", module = "jna-platform")
    }
}

dependencies {
    implementation(libs.kotlin)
    implementation(libs.android.core.ktx)
    implementation(libs.android.core)
    implementation(libs.multidex)
    implementation(libs.fragment.ktx)
    implementation(libs.paging.runtime.ktx)
    implementation(libs.paging.rx)
    implementation(libs.dataStore.preferences)
    implementation(libs.coroutines.android)
    //dependency injection
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
    implementation(libs.dagger.hilt.android)
    implementation(libs.dagger.hilt.navigation.compose)
    ksp(libs.dagger.hilt.compiler)
//    kapt(libs.dagger.hilt.android.compiler)
//    kapt(libs.hilt.androidx.compiler)
    implementation(libs.java.inject)
    //network
    implementation(libs.retrofit)
    implementation(libs.retrofit.adapter.rx)
    implementation(libs.logging.interceptor)
    //other
    implementation(libs.timber)
//    implementation(libs.material)
    debugImplementation(libs.leak.canary)
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.no.op)
    //test
    testImplementation(libs.junit)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.espresso.core)
    // DataStore
    implementation(libs.androidx.datastore)

    // Gemini SDK
    implementation(libs.gemini)

    // Ktor
    implementation(libs.ktor.content.negotiation)
    implementation(libs.ktor.core)
    implementation(libs.ktor.engine)
    implementation(libs.ktor.logging)
    implementation(libs.ktor.serialization)

    // OpenAI
    implementation(libs.openai)

    // Kotlin Serialization
    implementation(libs.kotlin.serialization)

    // Markdown (如果需要渲染Markdown)
    implementation(libs.compose.markdown)

    // Room
    implementation(libs.room)
    ksp(libs.room.compiler)
    implementation(libs.room.ktx)

    // 移除 Google Speech 依赖
    // implementation("com.google.android.gms:play-services-speech:17.0.0")
    
    // 添加 Vosk 依赖
    implementation("com.alphacephei:vosk-android:0.3.47") {
        exclude(group = "net.java.dev.jna", module = "jna")
    }
    // 只使用AAR格式的JNA
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    
    implementation(project(":presentation"))
    implementation(project(":data"))
    implementation(project(":domain"))
<<<<<<< first_lost_need_improve

    // Kotlin
    implementation("org.jetbrains.kotlin:kotlin-stdlib:1.9.10")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // AndroidX
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.7.0")

    // Material
    implementation("com.google.android.material:material:1.10.0")

    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.02.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.51")
    kapt("com.google.dagger:hilt-android-compiler:2.51")
    kapt("androidx.hilt:hilt-compiler:1.2.0")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.02.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
=======
//    implementation(project(":rivekit"))
    implementation(libs.material3.android)
    implementation("androidx.startup:startup-runtime:1.1.1")
>>>>>>> merge/voice
}

ksp {
    arg("correctErrorTypes", "true")
}