// Throwaway test APK: KEGS 1.38 on a phone. Separate from the real app
// (own project, own app id). Build with the main project's wrapper:
//   android/gradlew -p tools/kegs-spike/android assembleDebug
pluginManagement {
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
rootProject.name = "KegsSpike"
include(":app")
