plugins {
    id("com.android.library")
    kotlin("android")
    id("kotlin-parcelize")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {

    compileSdk = libs.versions.androidCompileSdkVersion.get().toInt()
    defaultConfig {
        multiDexEnabled = true
        minSdk = libs.versions.minSdkVersion.get().toInt()
        targetSdk = libs.versions.targetSdkVersion.get().toInt()
        testInstrumentationRunner = libs.versions.testInstrumentationRunner.get()
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        targetCompatibility = JavaVersion.VERSION_17
        sourceCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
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
    namespace = "app.web.drjackycv.domain"

}

val unitTestImplementation: Configuration by configurations.creating
configurations["compileOnly"].extendsFrom(unitTestImplementation)
configurations["testImplementation"].extendsFrom(unitTestImplementation)

dependencies {
    implementation(libs.kotlin)
    //android
    implementation(libs.paging.runtime.ktx)
    implementation(libs.paging.rx)
    implementation(libs.lifecycle.livedata)
    implementation(libs.multidex)
    //dependency injection
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
    implementation(libs.dagger.hilt.android)
//    implementation(libs.dagger.hilt.core)
    ksp(libs.dagger.hilt.compiler)
//    ksp(libs.dagger.hilt.android.compiler)
//    ksp(libs.hilt.androidx.compiler)
    implementation(libs.java.inject)
    //reactive
    implementation(libs.rx.kotlin)
    implementation(libs.rx.java)
    //coroutines
    implementation(libs.coroutines.android)
    //dependency injection
    implementation(libs.java.inject)
    //logging
    implementation(libs.timber)
    //test
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    // Serialization
    implementation(libs.kotlin.serialization)
}

ksp {
    arg("correctErrorTypes", "true")
}