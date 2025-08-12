plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("maven-publish")
    //id("com.chaquo.python")
}

android {
    //signingConfigs {
        //getByName("debug") {
            //storeFile = file("path/to/your/debug.keystore")
            //storePassword = "your_store_password"
            //keyAlias = "your_key_alias"
            //keyPassword = "your_key_password"
        //}
    //}
    namespace = "ee.example.a"
    compileSdk = 33

    defaultConfig {
        applicationId = "ee.example.a"
        minSdk = 24
        targetSdk = 31
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildFeatures {
            viewBinding = true
        }

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }

    //python {
        //buildPython("D:/Users/Administrator/Anaconda3/envs/test/python.exe")
        //pip {
            //options("--extra-index-url", "https://pypi.tuna.tsinghua.edu.cn/simple/")
            //install("opencv-python")
            //install("requests")
        //}
    //}

    //chaquopy {
        //defaultConfig {
            //version = "3.8"
        //}
    //}
}

dependencies {

    implementation("androidx.core:core-ktx:1.7.0")
    implementation("androidx.appcompat:appcompat:1.4.1")
    implementation("com.google.android.material:material:1.5.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.3")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.3")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.4.0")

    implementation("com.github.mik3y:usb-serial-for-android:3.8.0")
    implementation("com.google.mlkit:text-recognition:16.0.0")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.0")
    implementation("androidx.camera:camera-core:1.1.0")
    implementation("androidx.camera:camera-camera2:1.1.0")
    implementation("androidx.camera:camera-lifecycle:1.1.0")
    implementation("androidx.camera:camera-view:1.1.0")
    implementation("com.google.guava:guava:33.4.0-jre")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.6.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.0")
    implementation("com.google.firebase:firebase-auth-ktx:21.0.1")
    implementation("pl.droidsonroids.gif:android-gif-drawable:1.2.27")
    implementation("com.chaquo.python:gradle:16.0.0") {
        exclude(group = "com.chaquo.python", module = "chaquopy_java")
    }
    implementation("ng.ngui.ngbase:nguilib:0.0.12")
    implementation("com.github.zhzc0x:linechart-android:1.1.0")
    implementation ("androidx.lifecycle:lifecycle-runtime-ktx:2.6.1")

    api ("com.jakewharton.timber:timber:5.0.1")
    //裁剪图片
    implementation("com.github.yalantis:ucrop:2.2.8")
    //调用 Flask API
    implementation("com.squareup.okhttp3:okhttp:4.9.3")


}