plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.sportstv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.sportstv"
        minSdk = 23
        targetSdk = 35
        versionCode = providers.gradleProperty("versionCodeOverride").orNull?.toIntOrNull() ?: 2
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val signingPath = System.getenv("SPORTSTV_KEYSTORE_PATH")
    if (signingPath != null) {
        signingConfigs.create("distribution") {
            storeFile = file(signingPath)
            storePassword = System.getenv("SPORTSTV_STORE_PASSWORD")
            keyAlias = System.getenv("SPORTSTV_KEY_ALIAS")
            keyPassword = System.getenv("SPORTSTV_KEY_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("distribution")
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.navigation3:navigation3-ui:1.0.0")
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.compose.ui:ui:1.10.0")
    implementation("androidx.compose.animation:animation:1.10.0")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.media3:media3-cast:1.8.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    listOf("exoplayer", "exoplayer-hls", "exoplayer-dash", "ui").forEach {
        implementation("androidx.media3:media3-$it:1.8.0")
    }
}
