// Root build file — versions pinned here so builds stay reproducible (risk I6).
plugins {
    id("com.android.application") version "8.5.2" apply false
    // Kotlin 2.2.21 (was 2.0.20): LiteRT-LM 0.16.1 ships Kotlin metadata 2.3,
    // which the 2.0 compiler can't read — CI failure on the owned-brain
    // branch 2026-12-01. Kotlin 2.2.x reads metadata up to 2.3.0.
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false
}
