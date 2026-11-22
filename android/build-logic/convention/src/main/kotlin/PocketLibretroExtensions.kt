import org.gradle.api.Project
import java.io.File

/**
 * The libretro host's extensions to libretro.h (pocket_libretro.h, alone in
 * its folder): a core whose patches use them has this folder on its include
 * path, on the phone and on the PC.
 */
val Project.pocketLibretroExtensions: File
    get() = rootDir.resolve("shared/libretro/src/main/cpp/extensions")
