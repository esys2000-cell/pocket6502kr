pluginManagement {
    // The convention plugins: the Android settings every module shares.
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Pocket6502"
include(":apps:pocket6502")
include(":shared:core")
include(":shared:design")
include(":shared:media")
include(":shared:roms")
include(":shared:input")
include(":shared:saves")
include(":shared:library")
include(":shared:words")
include(":shared:controls")
include(":shared:family")
include(":shared:ui")
include(":shared:online")
include(":shared:libretro")
include(":shared:libretro-fakecore")
include(":shared:sound")
include(":families:apple")
include(":families:apple-asimov")
include(":families:commodore")
include(":families:atari")
include(":families:atari-online")
include(":families:amiga")
include(":families:amiga-online")
