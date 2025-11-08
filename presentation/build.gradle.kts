import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.android.library")
    kotlin("android")
    id("kotlin-parcelize")
    id("androidx.navigation.safeargs.kotlin")
    id("com.google.dagger.hilt.android")

    id("dagger.hilt.android.plugin")

    alias(libs.plugins.compose.compiler)
    id("com.google.devtools.ksp")
    // 添加 Kotlin 序列化插件
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    buildFeatures {
        compose = true
        viewBinding = true
        dataBinding = true
    }
    compileSdk = libs.versions.androidCompileSdkVersion.get().toInt()

    defaultConfig {
        multiDexEnabled = true
        vectorDrawables.useSupportLibrary = true
        minSdk = libs.versions.minSdkVersion.get().toInt()
        targetSdk = libs.versions.targetSdkVersion.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    sourceSets {
        map { it.java.srcDir("src/${it.name}/kotlin") }
    }
    buildTypes {
        named("debug") { }
        named("release") {
            isMinifyEnabled = false
            setProguardFiles(
                listOf(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro"
                )
            )
        }
    }
    namespace = "app.web.drjackycv.presentation"

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
        freeCompilerArgs = listOf(
            "-Xskip-prerelease-check",
            //"-Xallow-jvm-ir-dependencies",
            "-Xopt-in=kotlin.RequiresOptIn",
        )
    }
}

dependencies {
    implementation(libs.kotlin)
    implementation(libs.kotlin.reflect)

    //dependency injection
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
    implementation(libs.dagger.hilt.android)
    implementation(libs.dagger.hilt.navigation.compose)
//    kapt(libs.dagger.hilt.android.compiler)
//    implementation(libs.dagger.hilt.core)
    ksp(libs.dagger.hilt.compiler)
//    kapt(libs.dagger.hilt.android.compiler)
//    kapt(libs.hilt.androidx.compiler)
    implementation(libs.java.inject)
    
    // Permissions
    implementation("com.google.accompanist:accompanist-permissions:0.32.0")

    //other
    implementation(libs.timber)
    //android
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
//    implementation(libs.material)
    implementation(libs.navigation.fragment.ktx)
    implementation(libs.navigation.ui.ktx)
    implementation(libs.paging.runtime.ktx)
    implementation(libs.paging.rx)
    implementation(libs.lifecycle.livedata.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.common.java8)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.multidex)
    implementation(libs.android.core.ktx)
    implementation(libs.android.core)
    implementation(libs.fragment.ktx)
    implementation(libs.recyclerview)
    implementation(libs.dataStore.preferences)
    implementation(libs.coroutines.android)
    //compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.foundation.layout)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.text)
//    implementation(libs.compose.material)
    implementation(libs.compose.runtime)
    implementation(libs.compose.runtime.livedata)
    implementation(libs.compose.paging)
    implementation(libs.compose.navigation)
    // Material 3 图标
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation(libs.composeAnimationGraphics)
    implementation(libs.composeConstraintLayout)
    implementation(libs.accompanistPlaceholder)
//    implementation(libs.compose.runtime.saved.instance.state)
//    implementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.customview) //No more need for these two dependencies on Dolphin IDE: https://issuetracker.google.com/issues/227767363
    debugImplementation(libs.customview.poolingcontainer) //And this
//    implementation(libs.material.compose.theme.adapter)
    implementation(libs.activity.compose)
    //reactive
    implementation(libs.rx.java.android)
    implementation(libs.rx.binding3)
    implementation(libs.rx.kotlin)
    implementation(libs.autodispose)
    implementation(libs.autodispose.android)
    implementation(libs.autodispose.android.arch)
    //ui
    implementation(libs.coil.compose)
    implementation(libs.lottie)
    implementation(libs.lottie.compose)
    implementation(libs.palette)
    //test
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.rules)
    androidTestImplementation(libs.test.core)
    androidTestImplementation(libs.test.ext.junit)
    androidTestImplementation(libs.espresso.core)
    // DataStore
    implementation(libs.androidx.datastore)

    // Serialization
    implementation(libs.kotlin.serialization)

    // Markdown (如果需要)
    implementation(libs.compose.markdown)

    implementation(project(":domain"))
    implementation(project(":data"))

    implementation(libs.material3.android)

    implementation(project(":rivekit"))
    // implementation(project(":visionkit"))  // 已被 aivision-library 替代
    implementation(project(":aivision-library"))
    
    // CameraX for photo capture
    implementation("androidx.camera:camera-core:1.3.1")
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    
    // Guava for ListenableFuture support
    implementation("com.google.guava:guava:31.1-android")
}

ksp {
    arg("correctErrorTypes", "true")
}
