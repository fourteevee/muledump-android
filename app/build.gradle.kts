import java.io.File
import javax.imageio.ImageIO
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.fourteevee.muledump"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.fourteevee.muledump"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "9.6.5-exalt.2-android.3"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

/**
 * Copies Muledump's game data (item table, sprite sheets, ST sets) into the APK's assets under data/.
 * Only these generated data files are copied: never accounts.js or any other credential file.
 *
 * renders.png (1000 x ~18000 px) is cut into horizontal strips, so the app can decode just the strip
 * a sprite is in instead of the whole sheet.
 */
abstract class SyncMuledumpData @Inject constructor(private val fs: FileSystemOperations) : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val libDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun sync() {
        fs.sync {
            from(libDir) {
                include("constants.js", "stsets.js", "enchantments.png")
            }
            into(outputDir.dir("data"))
        }
        val sheet = ImageIO.read(libDir.file("renders.png").get().asFile)
        val strips = outputDir.dir("data/renders").get().asFile.apply { mkdirs() }
        var top = 0
        var index = 0
        while (top < sheet.height) {
            //  each strip overlaps the next by one 40 px tile, so no sprite is ever split
            val height = minOf(STRIP + TILE, sheet.height - top)
            ImageIO.write(sheet.getSubimage(0, top, sheet.width, height), "png", File(strips, "$index.png"))
            top += STRIP
            index++
        }
    }

    companion object {
        const val STRIP = 400
        const val TILE = 40
    }
}

val muledumpWebDir = rootProject.layout.projectDirectory.dir(
    providers.gradleProperty("muledump.webDir").getOrElse("../muledump")
)

val syncMuledumpData = tasks.register<SyncMuledumpData>("syncMuledumpData") {
    libDir.set(muledumpWebDir.dir("lib"))
    outputDir.set(layout.buildDirectory.dir("generated/muledumpData"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(syncMuledumpData, SyncMuledumpData::outputDir)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material3.adaptive)
    implementation(libs.compose.material3.adaptive.layout)
    implementation(libs.compose.material3.adaptive.navigation)
    implementation(libs.compose.material3.navigation.suite)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
}
