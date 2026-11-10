import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/**
 * The libretro host built for the PC (the module's src/test/pc): its own
 * libraries, the pretend core and the tests' reach into the host, for the
 * pcTest tasks (pocket.libretro.pc-tests). :shared:libretro's alone; the
 * libraries are its [LibretroPcTests.HOST_ELEMENTS].
 */
class LibretroPcHostConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val sdk = extensions.getByType<LibraryAndroidComponentsExtension>().sdkComponents.sdkDirectory
        val build = tasks.register<PcCmakeBuild>("buildPcHost") {
            description = "Builds the libretro host for the PC, for the pcTest tasks."
            cmakeProject.set(layout.projectDirectory.dir("src/test/pc"))
            sources.from("src/main/cpp", "src/test/pc", "src/test/native")
            tools.set(sdk.map { it.dir("cmake/$CMAKE_VERSION/bin") })
            jdk.set(pcTestJavaLauncher().map { it.metadata.installationPath.asFile.path })
            buildFolder.set(layout.buildDirectory.dir("pc-host/build"))
            libraries.set(layout.buildDirectory.dir("pc-host/lib"))
        }
        configurations.consumable(LibretroPcTests.HOST_ELEMENTS)
        artifacts.add(LibretroPcTests.HOST_ELEMENTS, build.flatMap { it.libraries })
        Unit
    }
}
