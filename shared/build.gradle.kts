plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

private val iosMinVersion = "16.0"

kotlin {
    android {
        namespace = "com.code7.kidsstories.shared"
        compileSdk {
            version =
                release(37) {
                    minorApiLevel = 1
                }
        }
        minSdk = 26

        withHostTest {
            isIncludeAndroidResources = true
        }

        // Compose Multiplatform resources are packaged as Android assets.
        androidResources {
            enable = true
        }

        lint {
            abortOnError = true
            warningsAsErrors = false
        }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.compilerOptions {
            freeCompilerArgs.add("-Xoverride-konan-properties=osVersionMin.${target.konanTarget.name}=$iosMinVersion")
        }
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.cmp.runtime)
            implementation(libs.cmp.foundation)
            implementation(libs.cmp.ui)
            implementation(libs.cmp.ui.tooling.preview)
            implementation(libs.cmp.material3)
            implementation(libs.cmp.components.resources)
            implementation(libs.cmp.lifecycle.viewmodel.compose)
            implementation(libs.cmp.lifecycle.runtime.compose)
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)
            // The live camera picture in "Voices and drawings" (task 1979).
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.compose)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.kotlinx.coroutines.android)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.androidx.test.core)
        }
    }
}

// The committed sources stay in stories/ and kit/ at the repo root. This task copies them into a generated
// Compose resources directory under build/, so Res.readBytes("files/stories/<id>.json") and
// Res.readBytes("files/kit.json") work on Android and iOS without a second copy in git.
val copyBundledContent =
    tasks.register<Sync>("copyBundledContent") {
        // customDirectory below replaces src/commonMain/composeResources, so merge the committed resources
        // (drawables, fonts, sound clips) in here together with the bundled stories and kit.
        from(layout.projectDirectory.dir("src/commonMain/composeResources"))
        from(rootProject.layout.projectDirectory.dir("stories/samples/edited")) {
            include("*.json")
            into("files/stories")
        }
        from(rootProject.layout.projectDirectory.file("kit/kit.json")) {
            into("files")
            // Matt and Misha stay in the kit (their art is in the app; a family pack needs them), but their names do
            // not: the bundled copy has an empty name for each family-only friend, and the app shows the id with a
            // capital instead, only when an installed family pack uses the friend (task 1984).
            filter { line ->
                if ("\"packs\": [\"family\"]" in
                    line
                ) {
                    line.replace(Regex("\"name\": \"[^\"]*\""), "\"name\": \"\"")
                } else {
                    line
                }
            }
        }
        into(layout.buildDirectory.dir("generated/bundledContent"))
        doLast {
            val storiesOut = destinationDir.resolve("files/stories")
            val ids =
                storiesOut
                    .listFiles { file -> file.extension == "json" && file.name != "index.json" }
                    ?.map { it.nameWithoutExtension }
                    ?.sorted()
                    .orEmpty()
            storiesOut.resolve("index.json").writeText(
                ids.joinToString(prefix = "[\n", postfix = "\n]\n", separator = ",\n") { "  \"$it\"" },
            )
        }
    }

compose.resources {
    packageOfResClass = "com.code7.kidsstories.resources"
    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = copyBundledContent.map { layout.projectDirectory.dir(it.destinationDir.absolutePath) },
    )
}

tasks.withType<Test>().configureEach {
    systemProperty("user.timezone", "UTC")
    maxHeapSize = "3g"
}

ktlint {
    version.set(libs.versions.ktlint)
    filter { exclude { it.file.path.contains("/build/generated/") } }
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt/detekt.yml"))
    source.setFrom(
        "src/commonMain/kotlin",
        "src/commonTest/kotlin",
        "src/androidMain/kotlin",
        "src/androidHostTest/kotlin",
        "src/iosMain/kotlin",
        "src/iosTest/kotlin",
    )
}
