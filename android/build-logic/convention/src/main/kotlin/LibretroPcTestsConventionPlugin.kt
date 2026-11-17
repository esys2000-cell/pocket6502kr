import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.project
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.gradle.process.CommandLineArgumentProvider

/**
 * Tests that run the engine's own native code on the PC (`@Category(PcHostTest::class)`,
 * in the module's src/test): the pcTest task runs them, each class in a
 * JVM of its own, since the host takes one game a process; the unit tests
 * leave them out. The host's libraries come from :shared:libretro
 * (pocket.libretro.pc-host); a family adds its core's own build to pcTest.
 */
class LibretroPcTestsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val declared = configurations.dependencyScope(LibretroPcTests.HOST)
        val host = configurations.resolvable(LibretroPcTests.HOST_LIBRARIES) { extendsFrom(declared.get()) }
        dependencies.add(
            LibretroPcTests.HOST,
            dependencies.project(LibretroPcTests.HOST_PROJECT, LibretroPcTests.HOST_ELEMENTS)
        )

        tasks.withType<Test>().matching { it.name == LibretroPcTests.UNIT_TESTS }.configureEach {
            useJUnit { excludeCategories(LibretroPcTests.CATEGORY) }
        }
        tasks.register<Test>(LibretroPcTests.TASK) {
            description = "Runs the PcHostTest classes on the engine's native code built for the PC, a JVM a class."
            group = LifecycleBasePlugin.VERIFICATION_GROUP
            val unitTests = tasks.named<Test>(LibretroPcTests.UNIT_TESTS).get()
            testClassesDirs = unitTests.testClassesDirs
            classpath = unitTests.classpath
            useJUnit { includeCategories(LibretroPcTests.CATEGORY) }
            forkEvery = 1
            javaLauncher.set(pcTestJavaLauncher())
            val libraries = host.get()
            inputs.files(libraries)
            jvmArgumentProviders += CommandLineArgumentProvider {
                listOf("-Djava.library.path=${libraries.singleFile.path}")
            }
        }
        Unit
    }
}
