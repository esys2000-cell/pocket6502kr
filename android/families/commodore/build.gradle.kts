plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
    alias(libs.plugins.pocket.libretro.pc.tests)
}

// vice-libretro, put in the repository root by tools/fetch-engines.sh.
val viceSource: File = rootDir.parentFile.resolve("vice-libretro")
// The libretro host's extensions to libretro.h (pocket_libretro.h), which our patches to the core use.
val pocketExtensions: File = rootDir.resolve("shared/libretro/src/main/cpp/extensions")

android {
    namespace = "com.rainbowdev.pocket.commodore"

    defaultConfig {
        externalNativeBuild {
            ndkBuild {
                arguments += "VICE_SRC=${viceSource.absolutePath}"
                arguments += "POCKET_EXTENSIONS=${pocketExtensions.absolutePath}"
            }
        }
    }

    // ndk-build, not CMake: the core's source lists are its Makefile.common.
    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:design"))
    api(project(":shared:family"))
    api(project(":shared:library"))
    api(project(":shared:libretro"))
    api(project(":shared:roms"))
    api(project(":shared:words"))
    implementation(project(":shared:media"))
    testImplementation(libs.junit)
    // The family as an app takes it (AppMachines), and its profiles and controls as the shared code reads them.
    testImplementation(project(":shared:controls"))
    testImplementation(project(":shared:input"))
    testImplementation(project(":shared:ui"))
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:libretro")))
}

// The core built for the PC, for pcTest: vice-libretro's own Makefile, with
// our config.h ahead of theirs as on the phone (src/main/cpp/include), and
// everything it writes kept out of the checkout. make decides what to rebuild.
val pcCore: Provider<RegularFile> = layout.buildDirectory.file("pc-core/vice_x64sc_libretro.so")
val buildPcCore = tasks.register<Exec>("buildPcCore") {
    description = "Builds vice-libretro's x64sc for the PC, for pcTest."
    onlyIf("vice-libretro is fetched (tools/fetch-engines.sh)") { viceSource.isDirectory }
    val ours = "-I" + file("src/main/cpp/include").absolutePath + " -I" + pocketExtensions.absolutePath
    environment("CFLAGS", ours)
    environment("CXXFLAGS", ours)
    workingDir(viceSource)
    commandLine(
        "make", "-s", "-j${Runtime.getRuntime().availableProcessors()}", "EMUTYPE=x64sc", "platform=unix",
        "OBJDIR=" + layout.buildDirectory.dir("pc-core/objects").get().asFile.path,
        "TARGET=" + pcCore.get().asFile.path
    )
    outputs.file(pcCore)
    outputs.upToDateWhen { false }
}

// The word list and profile tests read the assets from disk: they're the
// tests' inputs, so a change to any of them runs the tests again. The ROM
// tests read the user's ROMs (never in the repository), skipping without them.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("assets")
    val roms = rootDir.parentFile.resolve("roms/c64")
    systemProperty("pocket.c64.roms", roms.path)
    inputs.files(fileTree(roms)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("roms")
}

// The tests skip, saying so, without the core or the ROMs (never in the repository).
tasks.named<Test>("pcTest") {
    dependsOn(buildPcCore)
    systemProperty("pocket.vice.core", pcCore.get().asFile.path)
    inputs.files(pcCore).withPropertyName("core").withPathSensitivity(PathSensitivity.NONE)
}
