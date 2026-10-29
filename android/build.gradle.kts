plugins {
    id("com.android.application") version "9.5.0" apply false
    // AGP 9 compiles Kotlin itself (built-in Kotlin): no kotlin.android plugin.
    // The Compose compiler is a Kotlin plugin; its version is the Kotlin version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
