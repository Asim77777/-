import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// BundledModelTest reads the wake-word model's tokens.txt when it has been downloaded
// (tools/sherpa/fetch.sh); CI sets AVSHISHI_REQUIRE_SHERPA=1 to make it mandatory.
tasks.test {
    inputs.property("requireSherpa", providers.environmentVariable("AVSHISHI_REQUIRE_SHERPA").orElse(""))
    inputs.files(rootProject.file("third_party/sherpa/assets/kws/tokens.txt")).withPropertyName("kwsTokens").optional()
}
