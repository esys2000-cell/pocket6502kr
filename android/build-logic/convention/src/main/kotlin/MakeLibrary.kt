import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * A shared library built by make, from a makefile of ours over sources
 * outside the build (an engine's checkout): make runs in [workingFolder],
 * puts its objects in [objects] and the library at [library] under
 * [libraries], and decides itself what to rebuild. The makefile is given
 * OBJDIR and OUT, then [arguments].
 */
abstract class MakeLibrary : DefaultTask() {
    @get:Inject abstract val exec: ExecOperations

    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val makefile: RegularFileProperty
    /** The folder make runs in (-C): where the makefile's relative paths start. */
    @get:Internal abstract val workingFolder: DirectoryProperty
    /** Every file the build reads, so a change to one builds again. */
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sources: ConfigurableFileCollection
    /** The makefile's own settings, as NAME=value. */
    @get:Input abstract val arguments: ListProperty<String>
    @get:Internal abstract val objects: DirectoryProperty
    @get:OutputDirectory abstract val libraries: DirectoryProperty
    /** The library's path under [libraries] ("arm64-v8a/libcore.so" for an app's jniLibs). */
    @get:Input abstract val library: Property<String>

    @TaskAction
    fun build() {
        exec.exec {
            commandLine(
                listOf(
                    "make", "-s", "-j${Runtime.getRuntime().availableProcessors()}",
                    "-C", workingFolder.get().asFile.path,
                    "-f", makefile.get().asFile.path,
                    "OBJDIR=${objects.get().asFile.path}",
                    "OUT=${libraries.get().file(library.get()).asFile.path}"
                ) + arguments.get()
            )
        }
    }
}
