plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.teacherapp.muallimi"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.teacherapp.muallimi"   // same id + same keystore as the Capacitor app: installs over it
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "2.0"
    }

    signingConfigs {
        create("muallimi") {
            storeFile = file(System.getenv("MU_KEYSTORE") ?: "$rootDir/keystore/muallimi.keystore")
            storePassword = System.getenv("MU_STORE_PASS") ?: "muallimi-teacher"
            keyAlias = System.getenv("MU_KEY_ALIAS") ?: "muallimi"
            keyPassword = System.getenv("MU_KEY_PASS") ?: "muallimi-teacher"
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("muallimi") }
        release {
            signingConfig = signingConfigs.getByName("muallimi")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Google sign-in / Drive backup / reminders (added in later points)
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")   // real org.json for JVM unit tests (Android's is a stub there)
}
