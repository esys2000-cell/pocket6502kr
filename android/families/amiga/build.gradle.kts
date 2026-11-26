plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.android.native)
    alias(libs.plugins.pocket.libretro.pc.tests)
}

// PUAE (libretro-uae), put in the repository root by tools/fetch-engines.sh
// with our patches (tools/patches/libretro-uae).
// Its core is built by our Android.mk for the phone and our makefile for the
// PC tests, over its own source lists, with nothing written into the checkout.
val puaeSource: File = rootDir.parentFile.resolve("libretro-uae")

android {
    namespace = "com.rainbowdev.pocket.amiga"

    defaultConfig {
        externalNativeBuild {
            ndkBuild {
                arguments += "PUAE_SRC=${puaeSource.absolutePath}"
                arguments += "POCKET_EXTENSIONS=${pocketLibretroExtensions.absolutePath}"
            }
        }
    }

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
    // The family as an app takes it (AppMachines), and its profiles as the shared code reads them.
    testImplementation(project(":shared:controls"))
    testImplementation(project(":shared:input"))
    testImplementation(project(":shared:ui"))
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:libretro")))
}

tasks.withType<Test>().configureEach {
    // The word list and profile tests read the assets from disk: they're the
    // tests' inputs, so a change to any of them runs the tests again.
    inputs.dir("src/main/assets")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .withPropertyName("assets")
    // The user's own Kickstarts and disks (never in the repository): the tests
    // that need them skip without.
    val roms = rootDir.parentFile.resolve("roms/amiga")
    systemProperty("pocket.amiga.roms", roms.path)
    inputs.files(fileTree(roms)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("roms")
    val disks = rootDir.parentFile.resolve("disks/amiga")
    systemProperty("pocket.amiga.disks", disks.path)
    inputs.files(fileTree(disks)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("disks")
    // A spread of WHDownload's games, fetched by tools/amiga/sample_whdload.py into the
    // online library tools' cache: the WHDLoad sample test skips without them.
    val cache = System.getenv("AMIGA_ONLINE_CACHE") ?: "${System.getProperty("user.home")}/.cache/pocket6502/amiga"
    val sample = file("$cache/whdload_sample")
    systemProperty("pocket.amiga.whdloadSample", sample.path)
    inputs.files(fileTree(sample)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("whdloadSample")
}

// The core built for the PC, for pcTest. The tests skip, saying so, without
// it; it's an input, so a new pin or a change to our makefile runs them again.
val pcCore: Provider<RegularFile> = layout.buildDirectory.file("pc-core/puae_libretro.so")
val buildPcCore = tasks.register<Exec>("buildPcCore") {
    description = "Builds PUAE for the PC, for pcTest."
    onlyIf("libretro-uae is fetched (tools/fetch-engines.sh)") { puaeSource.isDirectory }
    commandLine(
        "make", "-s", "-j${Runtime.getRuntime().availableProcessors()}",
        "-f", file("src/test/cpp/puae/Makefile").path,
        "CORE_DIR=" + puaeSource.path,
        "POCKET_EXTENSIONS=" + pocketLibretroExtensions.path,
        "OBJDIR=" + layout.buildDirectory.dir("pc-core/objects").get().asFile.path,
        "TARGET=" + pcCore.get().asFile.path
    )
    outputs.file(pcCore)
    outputs.upToDateWhen { false }
}

tasks.named<Test>("pcTest") {
    dependsOn(buildPcCore)
    systemProperty("pocket.puae.core", pcCore.get().asFile.path)
    inputs.files(pcCore).withPropertyName("core").withPathSensitivity(PathSensitivity.NONE)
}
