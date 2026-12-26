plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.repform.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.repform.app"
        minSdk = 30
        targetSdk = 35
        versionCode = providers.gradleProperty("buildNumber").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("releaseName").orNull ?: "1.0.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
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
    implementation("com.google.android.gms:play-services-wearable:20.0.1")
}

android.sourceSets["main"].java.srcDir(rootProject.file("app/src/main/java/com/repform/app/i18n"))

val exerciseCatalog by tasks.registering(Copy::class) {
    from(rootProject.file("app/src/main/assets/exercises.json"))
    into(layout.buildDirectory.dir("generated/wear-catalog"))
}
android.sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/wear-catalog"))
tasks.named("preBuild").configure { dependsOn(exerciseCatalog) }
