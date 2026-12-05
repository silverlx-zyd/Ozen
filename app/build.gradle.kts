import java.util.zip.ZipFile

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

// The ONNX Runtime AAR (for NLLB) and sherpa-onnx each ship libonnxruntime.so, in different versions, and Android
// refuses to link the AAR's JNI library against sherpa's newer copy ("cannot locate symbol OrtGetApiBase").
// So the AAR's runtime is repackaged under another name (same-length string swap in the ELF string table:
// the library's own soname and the JNI library's dependency on it), and the two runtimes live side by side.
val ortAar by configurations.creating
val ortDir = layout.buildDirectory.dir("ort")
val ortRenamed = "libortjava_rt0.so" // same length as libonnxruntime.so
val prepareOrt by tasks.registering {
    val out = ortDir
    inputs.files(ortAar)
    outputs.dir(out)
    doLast {
        val target = File(out.get().asFile, "jniLibs/arm64-v8a").apply { deleteRecursively(); mkdirs() }
        val from = "libonnxruntime.so".toByteArray()
        val to = ortRenamed.toByteArray()
        check(from.size == to.size)
        fun swap(data: ByteArray): ByteArray {
            var i = 0
            while (i <= data.size - from.size) {
                if ((from.indices).all { data[i + it] == from[it] }) { to.copyInto(data, i); i += from.size } else i++
            }
            return data
        }
        ZipFile(ortAar.singleFile).use { zip ->
            fun read(name: String) = zip.getInputStream(zip.getEntry("jni/arm64-v8a/$name")).use { it.readBytes() }
            File(target, ortRenamed).writeBytes(swap(read("libonnxruntime.so")))
            File(target, "libonnxruntime4j_jni.so").writeBytes(swap(read("libonnxruntime4j_jni.so")))
        }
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

    // Both the AAR and sherpa-onnx ship libonnxruntime.so: sherpa's wins that name, and the AAR's JNI library is
    // replaced by the repackaged one from prepareOrt (see above). CI checks the result.
    packaging.jniLibs.pickFirsts += listOf("**/libonnxruntime.so", "**/libonnxruntime4j_jni.so")

    sourceSets.getByName("main").jniLibs.directories.add(sherpaDir.get().dir("jniLibs").asFile.absolutePath)
    sourceSets.getByName("main").jniLibs.directories.add(ortDir.get().dir("jniLibs").asFile.absolutePath)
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

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach { dependsOn(downloadSherpa, prepareOrt) }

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
    ortAar("com.microsoft.onnxruntime:onnxruntime-android:${libs.versions.onnxruntime.get()}@aar")
    implementation(libs.gson)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.onnxruntime.jvm) // opt-in NLLB test against the real model on the JVM
}
