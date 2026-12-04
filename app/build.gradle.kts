plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// sherpa-onnx native runtime for the embedded recognizer (arm64 only). Fetched at build time so the
// repository holds no binaries; the Hebrew model is downloaded by Prepare, never bundled (E04-REQ-06).
val sherpaVersion = "v2.0.3"
val sherpaDir = layout.buildDirectory.dir("sherpa")
val downloadSherpa by tasks.registering {
    val out = sherpaDir
    outputs.dir(out)
    doLast {
        val dir = out.get().asFile
        val marker = File(dir, "jniLibs/arm64-v8a/libsherpa-onnx-jni.so")
        if (marker.exists()) return@doLast
        dir.mkdirs()
        val archive = File(dir, "android.tar.bz2")
        uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/$sherpaVersion/sherpa-onnx-$sherpaVersion-android.tar.bz2")
            .toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
        ProcessBuilder("tar", "xjf", archive.absolutePath, "-C", dir.absolutePath, "--wildcards", "*arm64-v8a*")
            .inheritIO().start().waitFor().also { check(it == 0) { "tar failed" } }
        archive.delete()
    }
}

android {
    namespace = "com.ozen.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ozen.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        // Committed debug keystore: every CI build is signed the same, so updates install over each other (AD-13).
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("debug") }
    }

    buildFeatures { compose = true }

    // sherpa-onnx and the ONNX Runtime AAR both ship libonnxruntime.so. One copy must serve both:
    // the sherpa build is newer than the AAR's API level, so the Java API stays compatible (see NllbTranslator).
    packaging.jniLibs.pickFirsts += "**/libonnxruntime.so"

    sourceSets.getByName("main").jniLibs.directories.add(sherpaDir.get().dir("jniLibs").asFile.absolutePath)
    defaultConfig.ndk.abiFilters += "arm64-v8a"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests {
            isReturnDefaultValues = true
            isIncludeAndroidResources = true
            all { test ->
                // Optional: run Robolectric from a local jar directory instead of downloading it.
                System.getProperty("robolectric.dependency.dir")?.let { dir ->
                    test.systemProperty("robolectric.offline", "true")
                    test.systemProperty("robolectric.dependency.dir", dir)
                }
                // Optional: the downloaded NLLB files, for the tests that run the real model on the JVM.
                System.getProperty("ozen.nllb.dir")?.let { test.systemProperty("ozen.nllb.dir", it) }
                val shots = System.getProperty("ozen.screenshots")
                if (shots != null) test.systemProperty("ozen.screenshots", shots)
                else test.filter.excludeTestsMatching("*ScreenshotTest*") // opt-in: needs the Android framework jar
            }
        }
    }
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach { dependsOn(downloadSherpa) }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.mlkit.translate)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play)
    implementation(libs.onnxruntime.android)
    implementation(libs.gson)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.onnxruntime.jvm) // opt-in NLLB test against the real model on the JVM
}
