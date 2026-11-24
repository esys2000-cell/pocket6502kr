plugins {
    alias(libs.plugins.pocket.android.library)
    alias(libs.plugins.pocket.libretro.pc.tests)
}

// Amiberry, put in the repository root by tools/fetch-engines.sh. Its core
// is built by a makefile of ours over its own (src/main/cpp/Makefile), for
// the phone and for the PC tests, with nothing written into the checkout.
val amiberrySource: File = rootDir.parentFile.resolve("amiberry")

android {
    namespace = "com.rainbowdev.pocket.amiga"
}

dependencies {
    api(project(":shared:core"))
    api(project(":shared:design"))
    api(project(":shared:family"))
    api(project(":shared:library"))
    api(project(":shared:libretro"))
    api(project(":shared:roms"))
    implementation(project(":shared:media"))
    testImplementation(libs.junit)
    // The family as an app takes it (AppMachines), and its profiles as the shared code reads them.
    testImplementation(project(":shared:controls"))
    testImplementation(project(":shared:input"))
    testImplementation(project(":shared:ui"))
    testImplementation(testFixtures(project(":shared:core")))
    testImplementation(testFixtures(project(":shared:libretro")))
}

// The user's own Kickstarts and disks (never in the repository): the tests
// that need them skip without.
tasks.withType<Test>().configureEach {
    val roms = rootDir.parentFile.resolve("roms/amiga")
    systemProperty("pocket.amiga.roms", roms.path)
    inputs.files(fileTree(roms)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("roms")
    val disks = rootDir.parentFile.resolve("disks/amiga")
    systemProperty("pocket.amiga.disks", disks.path)
    inputs.files(fileTree(disks)).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("disks")
}

/** The core's build: [platform] as Amiberry's makefile names it, into this module's build folder. */
fun TaskContainer.registerCoreBuild(name: String, platform: String, folder: String, library: String) =
    register<MakeLibrary>(name) {
        onlyIf("Amiberry is fetched (tools/fetch-engines.sh)") { amiberrySource.resolve("libretro").isDirectory }
        makefile.set(file("src/main/cpp/Makefile"))
        workingFolder.set(amiberrySource.resolve("libretro"))
        sources.from(fileTree(amiberrySource) {
            include("src/**", "libretro/**", "external/floppybridge/**", "external/lhasa/**")
            exclude("**/*.o", "**/*.d")
        })
        arguments.add("platform=$platform")
        objects.set(layout.buildDirectory.dir("$folder/objects"))
        libraries.set(layout.buildDirectory.dir("$folder/libraries"))
        this.library.set(library)
    }

// The phone's core, in the app's native libraries (the engine process opens
// it by name). Built for Android 9 (API 28), the core's own minimum: the
// family is offered from Android 9 only (SHARED_MODULES_DESIGN.md 17.2, AM-d).
val phoneCore = tasks.registerCoreBuild("buildPhoneCore", "android-arm64", "phone-core", "arm64-v8a/libamiberry_libretro_android.so")
phoneCore.configure {
    arguments.add(androidComponents.sdkComponents.ndkDirectory.map { "ANDROID_NDK_ROOT=${it.asFile.path}" })
}
androidComponents.onVariants { variant ->
    variant.sources.jniLibs?.addGeneratedSourceDirectory(phoneCore, MakeLibrary::libraries)
}

// The core built for the PC, for pcTest. The tests skip, saying so, without
// it; it's an input, so a new pin or a change to our makefile runs them again.
val pcCore = tasks.registerCoreBuild("buildPcCore", "unix", "pc-core", "amiberry_libretro.so")
tasks.named<Test>("pcTest") {
    dependsOn(pcCore)
    val core = pcCore.flatMap { it.libraries.file(it.library) }
    systemProperty("pocket.amiberry.core", core.get().asFile.path)
    inputs.files(core).withPropertyName("core").withPathSensitivity(PathSensitivity.NONE)
}
