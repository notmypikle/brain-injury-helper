plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.bih.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.bih.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 12
        versionName = "0.5.3"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    // App lock (user request 2026-12-04): fingerprint or phone passcode
    // before B.I.H. opens. BiometricPrompt needs a FragmentActivity — NOT
    // AppCompatActivity: Theme.BIH isn't an AppCompat theme and
    // AppCompatActivity crashed the app on launch (v0.5.0 hotfix 0.5.1).
    implementation("androidx.fragment:fragment:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")
    // Phase A.5 (user decision 2026-12-01): the user-OWNED bigger brain —
    // LiteRT-LM runs open .litertlm models (Gemma 3 family) fully on-device.
    // 0.16.1 is the newest version whose Kotlin metadata (2.3) our Kotlin
    // 2.0.20 compiler can read; 0.17+ needs Kotlin 2.3+.
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
