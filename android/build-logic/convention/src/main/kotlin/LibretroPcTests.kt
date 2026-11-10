import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.getByType

/** What the libretro host's PC build (pocket.libretro.pc-host) and its users (pocket.libretro.pc-tests) agree on. */
internal object LibretroPcTests {
    /** The module whose host is built for the PC. */
    const val HOST_PROJECT = ":shared:libretro"
    /** Its built libraries: one folder, consumed as a dependency. */
    const val HOST_ELEMENTS = "pcHostElements"
    /** A user's dependency on them, declared. */
    const val HOST = "pcHost"
    /** That dependency resolved: the folder. */
    const val HOST_LIBRARIES = "pcHostLibraries"
    /** The JUnit category of the tests that run on the PC host (:shared:libretro's test fixtures). */
    const val CATEGORY = "com.rainbowdev.pocket.libretro.PcHostTest"
    /** The unit tests whose classes pcTest runs, and which leave those tests out. */
    const val UNIT_TESTS = "testDebugUnitTest"
    const val TASK = "pcTest"
}

/** The JVM that runs the PC tests, and whose JNI headers the host is built with. */
internal fun Project.pcTestJavaLauncher(): Provider<JavaLauncher> =
    extensions.getByType<JavaToolchainService>().launcherFor {
        languageVersion.set(JavaLanguageVersion.of(JAVA_RELEASE))
    }
