plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.repform.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.repform.app"
        minSdk = 28
        targetSdk = 35
        testInstrumentationRunner = "com.repform.app.LockScreenChecks"
        versionCode = providers.gradleProperty("buildNumber").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("releaseName").orNull ?: "1.0.0"
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    if (System.getenv("REPFORM_STORE") != null) {
        val releaseKey = signingConfigs.create("repform") {
            storeFile = file(System.getenv("REPFORM_STORE"))
            storePassword = System.getenv("REPFORM_PASSWORD")
            keyAlias = System.getenv("REPFORM_ALIAS")
            keyPassword = System.getenv("REPFORM_KEY_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = releaseKey
    }
}
dependencies {
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.google.android.gms:play-services-wearable:20.0.1")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation:1.7.8")
    implementation("androidx.core:core-ktx:1.16.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
