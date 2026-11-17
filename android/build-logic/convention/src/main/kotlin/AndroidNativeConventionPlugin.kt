import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Native code in an Android module, applied after its Android plugin. The
 * module names its own CMakeLists (or Android.mk) and arguments. The
 * 16 KB page alignment comes from the NDK version (see [configureAndroid]).
 */
class AndroidNativeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        extensions.configure<CommonExtension> {
            // Shared, not static: several modules' native code can then
            // share the app's one libc++_shared.so.
            defaultConfig.externalNativeBuild.cmake.arguments += "-DANDROID_STL=c++_shared"
            defaultConfig.externalNativeBuild.ndkBuild.arguments += "APP_STL=c++_shared"
            externalNativeBuild.cmake.version = CMAKE_VERSION
        }
    }
}
