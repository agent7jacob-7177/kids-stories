import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.code7.kidsstories"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 1
            }
    }

    defaultConfig {
        applicationId = "com.code7.kidsstories"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("ANDROID_VERSION_CODE")?.toInt() ?: 1
        versionName = System.getenv("ANDROID_VERSION_NAME") ?: "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val ksKeystore = providers.environmentVariable("KS_KEYSTORE").orNull
        val ksKeystorePassword = providers.environmentVariable("KS_KEYSTORE_PASSWORD").orNull
        val ksKeyAlias = providers.environmentVariable("KS_KEY_ALIAS").orNull
        val ksKeyPassword = providers.environmentVariable("KS_KEY_PASSWORD").orNull
        if (ksKeystore != null && ksKeystorePassword != null &&
            ksKeyAlias != null && ksKeyPassword != null
        ) {
            create("release") {
                storeFile = file(ksKeystore)
                storePassword = ksKeystorePassword
                keyAlias = ksKeyAlias
                keyPassword = ksKeyPassword
            }
        }
        // Play upload key: set only by .github/workflows/android-release.yml (docs/ANDROID_RELEASE.md).
        val uploadKeystore = providers.environmentVariable("ANDROID_UPLOAD_KEYSTORE").orNull
        if (uploadKeystore != null) {
            create("upload") {
                storeFile = file(uploadKeystore)
                storeType = "pkcs12"
                storePassword = providers.environmentVariable("ANDROID_UPLOAD_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("ANDROID_UPLOAD_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("ANDROID_UPLOAD_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            // Upload key for Play (ANDROID_UPLOAD_*), else the test key (KS_*, scripts/publish_test_apk.sh), else unsigned, as in CI.
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("user.timezone", "UTC")
                it.maxHeapSize = "3g"
            }
        }
    }

    lint {
        abortOnError = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ktlint {
    version.set(libs.versions.ktlint)
    android.set(true)
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.files("config/detekt/detekt.yml"))
    source.setFrom("src/main/java", "src/test/java")
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.cmp.components.resources)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
