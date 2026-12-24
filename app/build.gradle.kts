plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.nexora.xr"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.nexora.xr"
        minSdk = 29
        targetSdk = 34
        versionCode = 3
        versionName = "0.3"
    }
    androidResources { noCompress += "task" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("com.google.mediapipe:tasks-vision:0.10.14")
}
