plugins {
    id("com.android.library")
    kotlin("android")
    id("kotlin-parcelize")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    // 添加 Kotlin 序列化插件
    id("org.jetbrains.kotlin.plugin.serialization") version libs.versions.kotlinVersion.get()
    kotlin("plugin.serialization") version "1.9.22"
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
        //useIR = true
    }
    sourceSets {
        map { it.java.srcDir("src/${it.name}/kotlin") }
    }
    buildTypes {
        named("debug") {
            buildConfigField(
                "String",
                "BASE_URL",
                "\"" + "https://rickandmortyapi.com/api/" + "\""
            )
        }
        named("release") {
            isMinifyEnabled = false
            buildConfigField(
                "String",
                "BASE_URL",
                "\"" + "https://rickandmortyapi.com/api/" + "\""
            )
            setProguardFiles(
                listOf(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro"
                )
            )
        }
    }
    namespace = "app.web.drjackycv.data"

}

dependencies {
    implementation(libs.kotlin)
    implementation(libs.android.core.ktx)
    implementation(libs.paging.runtime.ktx)
    implementation(libs.paging.rx)
    implementation(libs.rx.coroutine)
    implementation(libs.multidex)
    //dependency injection
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
    implementation(libs.dagger.hilt.android)
    ksp(libs.dagger.hilt.compiler)
//    kapt(libs.dagger.hilt.android.compiler)
//    kapt(libs.hilt.androidx.compiler)
//    implementation(libs.dagger.hilt.core)
    implementation(libs.java.inject)
    //parser
    implementation(libs.gson)
    api(libs.converter.gson)
    //network
    implementation(libs.retrofit)
    implementation(libs.retrofit.adapter.rx)
    implementation(libs.logging.interceptor)
    debugImplementation(libs.chucker)
    releaseImplementation(libs.chucker.no.op)
    //other
    implementation(libs.timber)
    implementation(libs.material)
    //datastore
    implementation(libs.dataStore.preferences)
    implementation(libs.coroutines.android)
    //serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    //test
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation("org.mockito:mockito-core:5.6.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.6.0")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.1.0") // 使用 mockito-kotlin 而不是 nhaarman 的版本
    testImplementation(libs.coroutines.test)
    testImplementation(libs.room.testing)
    // Android测试依赖
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.rules)
    androidTestImplementation(libs.test.core)
    androidTestImplementation(libs.test.ext.junit)
    androidTestImplementation(libs.espresso.core)
    // Ktor
    implementation(libs.ktor.core)
    implementation(libs.ktor.engine)
    implementation(libs.ktor.content.negotiation)
    implementation(libs.ktor.logging)
    implementation(libs.ktor.serialization)

    // OpenAI
    implementation(libs.openai)

    // Gemini
    implementation(libs.gemini)

    // Serialization
    implementation(libs.kotlin.serialization)

    // DataStore
    implementation(libs.androidx.datastore)

    // Room
    implementation(libs.room)
    ksp(libs.room.compiler)
    implementation(libs.room.ktx)

    testImplementation(project(path = ":domain", configuration = "unitTestImplementation"))
    implementation(project(":domain"))
}

ksp {
    arg("correctErrorTypes", "true")
}