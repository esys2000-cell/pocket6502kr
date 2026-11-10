import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * A CMake project built for the PC, with the Android SDK's CMake and Ninja:
 * native code the PC tests load into their JVM. Its shared libraries all go
 * in [libraries], the JVM's library path.
 */
abstract class PcCmakeBuild : DefaultTask() {
    @get:Inject abstract val exec: ExecOperations

    /** The folder with the project's CMakeLists.txt. */
    @get:Internal abstract val cmakeProject: DirectoryProperty
    /** Every file the build reads, the CMakeLists among them. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sources: ConfigurableFileCollection
    /** The SDK's cmake/<version>/bin. */
    @get:Internal abstract val tools: DirectoryProperty
    /** The JDK whose JNI headers the code is built with: the one that runs the tests. */
    @get:Input abstract val jdk: Property<String>
    @get:Internal abstract val buildFolder: DirectoryProperty
    @get:OutputDirectory abstract val libraries: DirectoryProperty

    @TaskAction
    fun build() {
        val cmake = tools.file("cmake").get().asFile.path
        val folder = buildFolder.get().asFile.path
        exec.exec {
            commandLine(
                cmake, "-S", cmakeProject.get().asFile.path, "-B", folder, "-G", "Ninja",
                "-DCMAKE_MAKE_PROGRAM=${tools.file("ninja").get().asFile.path}",
                "-DCMAKE_BUILD_TYPE=Debug",
                "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY=${libraries.get().asFile.path}",
                "-DPOCKET_JDK=${jdk.get()}"
            )
        }
        exec.exec { commandLine(cmake, "--build", folder) }
    }
}
