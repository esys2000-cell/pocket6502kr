import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * An app: the shared Android settings, the target SDK, release signing
 * from `keystore.properties` and the `.dev` debug build beside the
 * installed release.
 */
class AndroidAppConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")

        extensions.configure<ApplicationExtension> {
            configureAndroid(this)
            defaultConfig.targetSdk = 36

            val release = signingConfigs.create("release") {
                val keystore = keystoreProperties()
                val storeFile = rootProject.file(keystore.getProperty("storeFile") ?: "")
                if (storeFile.exists()) {
                    this.storeFile = storeFile
                    storePassword = keystore.getProperty("storePassword")
                    keyAlias = keystore.getProperty("keyAlias")
                    keyPassword = keystore.getProperty("keyPassword")
                }
            }

            buildTypes.getByName("debug") {
                applicationIdSuffix = ".dev"
                versionNameSuffix = "-dev"
            }
            buildTypes.getByName("release") {
                isMinifyEnabled = false
                signingConfig = release
            }
        }
    }

    /** The git-ignored signing secrets; empty on a machine without them. */
    private fun Project.keystoreProperties() = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use(::load)
    }
}
