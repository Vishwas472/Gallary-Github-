plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace   = "com.otaliastudios.cameraview"
    compileSdk  = 34

    defaultConfig {
        minSdk = 21
        consumerProguardFiles("proguard-rules.pro")
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
}

dependencies {
    api("androidx.exifinterface:exifinterface:1.3.3")
    api("androidx.lifecycle:lifecycle-common:2.6.2")
    api("com.google.android.gms:play-services-tasks:18.0.2")
    implementation("androidx.annotation:annotation:1.7.1")
    // egloo — OpenGL helper required by cameraview
    implementation("com.otaliastudios.opengl:egloo:0.6.1")
}
