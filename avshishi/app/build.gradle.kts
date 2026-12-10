plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val versionCodeFromCi = (System.getenv("AVSHISHI_VERSION_CODE") ?: "1").toInt()
val keystorePath: String? = System.getenv("AVSHISHI_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
val keystorePassword: String? = System.getenv("AVSHISHI_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }

// Wake word: native sherpa-onnx libraries and the keyword model, fetched with pinned SHA-256 by
// tools/sherpa/fetch.sh (in CI). A local build without them still compiles; the app then says the
// wake word is unavailable. CI sets AVSHISHI_REQUIRE_SHERPA=1 so a release can never ship without them.
val sherpaDir = rootProject.file("third_party/sherpa")
val sherpaPresent = sherpaDir.resolve("jniLibs/arm64-v8a/libsherpa-onnx-jni.so").isFile &&
    sherpaDir.resolve("assets/kws/encoder.onnx").isFile && sherpaDir.resolve("assets/kws/tokens.txt").isFile
if (System.getenv("AVSHISHI_REQUIRE_SHERPA") == "1" && !sherpaPresent) {
    throw GradleException("Wake-word files are missing: run tools/sherpa/fetch.sh first")
}

android {
    namespace = "com.avshishi.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.avshishi.assistant"
        minSdk = 31
        targetSdk = 36
        versionCode = versionCodeFromCi
        versionName = "0.2.$versionCodeFromCi"
        ndk { abiFilters += "arm64-v8a" }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePath != null && keystorePassword != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = "avshishi"
                keyPassword = keystorePassword
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            // Kept off on purpose: LiteRT-LM uses JNI and reflection, and an over-eager shrinker
            // would only fail on the phone, where it cannot be debugged.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    packaging {
        // Compressed inside the APK: a smaller download on the phone; Android extracts them at install.
        jniLibs { useLegacyPackaging = true }
        dex { useLegacyPackaging = true }
        resources { excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*", "META-INF/NOTICE*") }
    }

    testOptions { unitTests.isIncludeAndroidResources = true }

    sourceSets {
        getByName("main") {
            jniLibs.srcDir(sherpaDir.resolve("jniLibs"))
            assets.srcDir(sherpaDir.resolve("assets"))
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher)
    implementation(libs.androidx.sqlite)
    implementation(libs.datastore.preferences)
    implementation(libs.biometric)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.litertlm)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
