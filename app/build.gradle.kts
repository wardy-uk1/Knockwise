plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val robolectricAndroidAll: Configuration by configurations.creating
val robolectricDepsDir = layout.buildDirectory.dir("robolectric-deps")
val copyRobolectricDeps = tasks.register<Copy>("copyRobolectricDeps") {
    from(robolectricAndroidAll)
    into(robolectricDepsDir)
    // Maven Central rate-limits the jar Robolectric 4.16 asks for on this network; the newer
    // Android 15 build is the same SDK level and instrumentation version (i7), so use it under the expected name.
    rename { "android-all-instrumented-15-robolectric-13954326-i7.jar" }
}

android {
    namespace = "com.wardy.knockwise"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.wardy.knockwise"
        minSdk = 26
        targetSdk = 36
        versionCode = 5
        versionName = "1.3.1"
    }

    // Release builds are signed with Alan's Knockwise key when KNOCKWISE_KEYSTORE is set (GitHub Actions
    // secrets), so every release can install over the previous one. Without it they fall back to the debug key.
    val releaseKeystore = System.getenv("KNOCKWISE_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (releaseKeystore != null) create("release") {
            storeFile = releaseKeystore
            storePassword = System.getenv("KNOCKWISE_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KNOCKWISE_KEY_ALIAS") ?: "knockwise"
            keyPassword = System.getenv("KNOCKWISE_KEY_PASSWORD") ?: System.getenv("KNOCKWISE_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // Room migration tests (Robolectric) read the exported schemas from the debug assets.
    sourceSets["debug"].assets.srcDir("$projectDir/schemas")
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Robolectric's own downloader gets rate-limited here; Gradle fetches the Android jar instead.
            it.dependsOn(copyRobolectricDeps)
            it.systemProperty("robolectric.offline", "true")
            it.systemProperty("robolectric.dependency.dir", robolectricDepsDir.get().asFile.absolutePath)
        }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.room.testing)
    robolectricAndroidAll("org.robolectric:android-all-instrumented:15-robolectric-14663667-i7")
}
