import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** The Java every module is compiled for, and the PC tests run on. */
internal const val JAVA_RELEASE = 17

/** The SDK's CMake, for every module's native code and the PC tests'. */
internal const val CMAKE_VERSION = "3.22.1"

/** The Android settings every module shares, apps and libraries alike. */
internal fun Project.configureAndroid(android: CommonExtension) {
    android.apply {
        // 37: the 2026.09 Compose BOM and lifecycle 2.11 need it to build. Only
        // which APIs can be called: phones still run the app as targetSdk 36.
        compileSdk = 37
        // Every module's native code must come from the same NDK: the app
        // keeps one libc++_shared.so, so all copies have to be identical.
        // NDK 28 and later also link at 16 KB pages by default.
        ndkVersion = "29.0.14206865"

        defaultConfig.apply {
            minSdk = 26
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            ndk.abiFilters += "arm64-v8a"
        }

        compileOptions.apply {
            sourceCompatibility = JavaVersion.toVersion(JAVA_RELEASE)
            targetCompatibility = JavaVersion.toVersion(JAVA_RELEASE)
        }
    }

    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions.jvmTarget.set(JvmTarget.fromTarget(JAVA_RELEASE.toString()))
    }
}
