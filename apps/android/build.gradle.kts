// Root build file — versions pinned here so builds stay reproducible (risk I6).
plugins {
    // 8.9.2 is the line that can compile against API 36 (Play's current
    // target for new apps). 8.5.2 stopped at 34.
    id("com.android.application") version "8.9.2" apply false
    // Kotlin 2.3.21: litertlm-android 0.18.1 (the runtime LFM3 was built for)
    // ships Kotlin metadata 2.4.0. A 2.2 compiler can only read metadata up
    // to 2.3.0 and refuses the AAR. 2.3.21 reads 2.4.0.
    id("org.jetbrains.kotlin.android") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.21" apply false
}
