import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

/**
 * Compose in an Android module, applied after its Android plugin: the
 * Compose compiler, the runtime it compiles against, and the BOM so every
 * module uses the same Compose. A library hands the runtime and the BOM on
 * with its API: its composables are part of it, and a module above it
 * (its test fixtures too) gets versions for the Compose it exposes.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        extensions.configure<CommonExtension> {
            buildFeatures.compose = true
        }

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        dependencies {
            val configuration = if (pluginManager.hasPlugin("com.android.library")) "api" else "implementation"
            add(configuration, platform(libs.findLibrary("compose-bom").get()))
            add(configuration, libs.findLibrary("compose-runtime").get())
        }
    }
}
