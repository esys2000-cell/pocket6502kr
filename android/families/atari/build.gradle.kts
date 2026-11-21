plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
    alias(libs.plugins.pocket.libretro.pc.tests)
}

// libretro-atari800, put in the repository root by tools/fetch-engines.sh.
val atari800Source: File = rootDir.parentFile.resolve("atari800-libretro")

android {
    namespace = "com.rainbowdev.pocket.atari"

    defaultConfig {
        externalNativeBuild {
            ndkBuild {
                arguments += "ATARI800_SRC=${atari800Source.absolutePath}"
                arguments += "POCKET_EXTENSIONS=${pocketLibretroExtensions.absolutePath}"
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

// The word list and profile tests read the assets from disk: they're the
// tests' inputs, so a change to any of them runs the tests again.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("assets")
    // The user's own Atari ROMs (never in the repository): the tests that boot on them skip without.
    val roms = rootDir.parentFile.resolve("roms/atari8/os")
    systemProperty("pocket.atari.roms", roms.path)
    inputs.files(fileTree(roms)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("roms")
    // The user's own Atari disks (never in the repository): the tests that read them skip without.
    val disks = rootDir.parentFile.resolve("roms/atari8/unpacked")
    systemProperty("pocket.atari.disks", disks.path)
    inputs.files(fileTree(disks)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("disks")
}

// The core built for the PC, for pcTest, by a makefile of ours
// (src/test/cpp/atari800) that writes nothing into the checkout. make
// decides what to rebuild.
val pcCore: Provider<RegularFile> = layout.buildDirectory.file("pc-core/atari800_libretro.so")
val buildPcCore = tasks.register<Exec>("buildPcCore") {
    description = "Builds libretro-atari800 for the PC, for pcTest."
    onlyIf("libretro-atari800 is fetched (tools/fetch-engines.sh)") { atari800Source.isDirectory }
    commandLine(
        "make", "-s", "-j${Runtime.getRuntime().availableProcessors()}",
        "-f", file("src/test/cpp/atari800/Makefile").path,
        "CORE_DIR=" + atari800Source.path,
        "POCKET_EXTENSIONS=" + pocketLibretroExtensions.path,
        "OBJDIR=" + layout.buildDirectory.dir("pc-core/objects").get().asFile.path,
        "TARGET=" + pcCore.get().asFile.path
    )
    outputs.file(pcCore)
    outputs.upToDateWhen { false }
}

// The tests skip, saying so, without the core. The core is an input, so a
// change to it (a patch, a new pin) runs them again.
tasks.named<Test>("pcTest") {
    dependsOn(buildPcCore)
    systemProperty("pocket.atari800.core", pcCore.get().asFile.path)
    inputs.files(pcCore).withPropertyName("core").withPathSensitivity(PathSensitivity.NONE)
}
