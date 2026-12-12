plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.bih.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bih.app"
        minSdk = 26
        // API 36 is required for new Google Play apps.
        targetSdk = 36
        versionCode = 23
        versionName = "0.5.14"
    }

    val uploadStore = System.getenv("BIH_UPLOAD_STORE_FILE")
    val debugStore = System.getenv("BIH_DEBUG_STORE_FILE")
    signingConfigs {
        if (!uploadStore.isNullOrBlank()) {
            create("upload") {
                storeFile = file(uploadStore)
                storePassword = System.getenv("BIH_UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("BIH_UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("BIH_UPLOAD_KEY_PASSWORD")
            }
        }
        getByName("debug") {
            if (!debugStore.isNullOrBlank()) {
                storeFile = file(debugStore)
                storePassword = System.getenv("BIH_DEBUG_STORE_PASSWORD")
                keyAlias = System.getenv("BIH_DEBUG_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("BIH_DEBUG_KEY_PASSWORD")
                    ?: System.getenv("BIH_DEBUG_STORE_PASSWORD")
            } else {
                // Same debug key on every machine, including CI, so sideload
                // updates install over each other. Not used for Play.
                storeFile = file("debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.dependsOn("stageRobolectricJars")
            it.systemProperty(
                "maven.repo.local",
                layout.buildDirectory.dir("robolectric-maven").get().asFile.absolutePath,
            )
        }
    }

    buildTypes {
        debug {
            // Point at the config above (committed keystore, or BIH_DEBUG_*).
            // Without this, AGP can keep the machine's throwaway debug key.
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            if (!uploadStore.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("upload")
            }
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Robolectric downloads its Android jars itself, with Java's HTTP client.
// Maven Central rejects that client from GitHub Actions, so the launch
// tests failed and no debug APK was uploaded. Gradle can download the same
// jars. Two configurations are required: they are the same module at two
// versions, and one configuration would keep only the newer jar.
fun robolectricSdkConfig(name: String) = configurations.create(name) {
    isCanBeResolved = true
    isCanBeConsumed = false
    isTransitive = false
}
val robolectricSdk34 = robolectricSdkConfig("robolectricSdk34")
val robolectricSdk35 = robolectricSdkConfig("robolectricSdk35")
val robolectricMavenRepo = layout.buildDirectory.dir("robolectric-maven")
val stageRobolectricJars = tasks.register<Copy>("stageRobolectricJars") {
    from(robolectricSdk34, robolectricSdk35)
    into(robolectricMavenRepo.map { it.dir("org/robolectric/android-all-instrumented") })
    include("android-all-instrumented-*.jar")
    eachFile {
        val version = name.removePrefix("android-all-instrumented-").removeSuffix(".jar")
        relativePath = org.gradle.api.file.RelativePath(true, version, name)
    }
    includeEmptyDirs = false
}
tasks.withType<Test>().configureEach {
    dependsOn(stageRobolectricJars)
    systemProperty("maven.repo.local", robolectricMavenRepo.get().asFile.absolutePath)
    // Screenshot drawing needs native graphics and is not part of CI.
    if (System.getenv("BIH_SCREENSHOTS").isNullOrBlank()) {
        filter {
            excludeTestsMatching("com.bih.app.ThemeScreenshots")
        }
    }
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showStackTraces = true
    }
}

tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    doFirst {
        if (System.getenv("BIH_UPLOAD_STORE_FILE").isNullOrBlank()) {
            throw GradleException(
                "A Play release needs the upload key. Set BIH_UPLOAD_STORE_FILE, " +
                    "BIH_UPLOAD_STORE_PASSWORD, BIH_UPLOAD_KEY_ALIAS, and " +
                    "BIH_UPLOAD_KEY_PASSWORD. See docs/PLAY_RELEASE.md. " +
                    "Never commit the keystore.",
            )
        }
    }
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
    // ProcessLifecycleOwner: unload the on-device brain when B.I.H. is
    // backgrounded, without treating a rotation as leaving the app.
    implementation("androidx.lifecycle:lifecycle-process:2.8.4")
    // App lock (user request 2026-12-04): fingerprint or phone passcode
    // before B.I.H. opens. BiometricPrompt needs a FragmentActivity — NOT
    // AppCompatActivity: Theme.BIH isn't an AppCompat theme and
    // AppCompatActivity crashed the app on launch (v0.5.0 hotfix 0.5.1).
    implementation("androidx.fragment:fragment:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")
    // Phase A.5 (user decision 2026-12-01): the user-OWNED bigger brain.
    // 0.18.1 is the runtime the LFM3 1.7B bundle was exported and verified
    // against. 0.16.1 aborted in native code when that file was loaded
    // (v0.5.0 crash, risk P19).
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    // Robolectric 4.14.1: API 34 is 14-10818077, API 35 is 15-12650502.
    add("robolectricSdk34", "org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    add("robolectricSdk35", "org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
