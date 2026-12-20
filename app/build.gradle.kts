import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// --- version ------------------------------------------------------------------------------------
// versionName = "<APP_VERSION>+NNN", N = BUILD_NUMBER; versionCode = FORK_VERSION_CODE, a plain number
// one higher with every build, never reset. All three live in gradle.properties; buildFork raises the
// counter and the code after a successful build.
val appVersion = (project.findProperty("APP_VERSION") as String?)?.trim()
    ?: throw GradleException("APP_VERSION is missing from gradle.properties")
val buildNumber = (project.findProperty("BUILD_NUMBER") as String?)?.trim()?.toIntOrNull() ?: 0
val versionCodeProperty = (project.findProperty("FORK_VERSION_CODE") as String?)?.trim()?.toIntOrNull()
    ?: throw GradleException("FORK_VERSION_CODE is missing from gradle.properties")
// Zero-padded in the NAME only, so +002 sorts before +010.
val fullVersionName = "$appVersion+${buildNumber.toString().padStart(3, '0')}"

// --- release signing from a gitignored keystore.properties ---------------------------------------
// storeFile / keyAlias / storePasswordFile / keyPasswordFile. The password is read from a file
// outside the tree (mode 600), so it is never written in a tracked file or a command line.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}
val useKeystoreProperties = keystorePropertiesFile.exists()
fun keystoreSecret(name: String): String? =
    keystoreProperties.getProperty(name)
        ?: keystoreProperties.getProperty("${name}File")?.let { file(it).readText().trim() }

android {
    namespace = "shiroikuma.sosa"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "shiroikuma.sosa"
        // Android 8: java.time without desugaring, notification channels, adaptive icons.
        minSdk = 26
        targetSdk = 37
        versionCode = versionCodeProperty
        versionName = fullVersionName
        // CameraX and OpenCV bring native code; the phone is arm64, and the file name says so.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (useKeystoreProperties) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreSecret("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreSecret("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/versions/**")
    }
    lint {
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)
    implementation(libs.opencv)
    implementation(libs.onnxruntime)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// --- archive naming + the one build task ----------------------------------------------------------
base {
    archivesName = "shiroikuma-sosa_$fullVersionName"
}

tasks.register("buildFork") {
    group = "build"
    description = "Build the signed release APK, copy it to ~/tmp, and raise BUILD_NUMBER and FORK_VERSION_CODE for next time."
    dependsOn("assembleRelease")
    // Configuration-cache-safe: every project-derived value is captured HERE; the doLast lambda must
    // not touch `layout` / `rootProject` / other project services.
    val apkName = "shiroikuma-sosa_${fullVersionName}_arm64-v8a.apk"
    val outputDirProvider = layout.buildDirectory.dir("outputs/apk/release")
    val propsFile = rootProject.file("gradle.properties")
    val versionCode = versionCodeProperty
    val nextBuildNumber = buildNumber + 1
    val nextVersionCode = versionCodeProperty + 1
    val signed = useKeystoreProperties
    // An unsigned build is never a release, and must not land in ~/tmp under a release name.
    check(signed) { "keystore.properties is missing at the repository root — buildFork only produces the signed release." }
    doLast {
        val outputDir = outputDirProvider.get().asFile
        val targetDir = File(System.getProperty("user.home"), "tmp").apply { mkdirs() }
        val apk = outputDir.listFiles { _, name -> name.endsWith(".apk") && !name.contains("unsigned") }?.firstOrNull()
            ?: throw GradleException("No signed APK found in $outputDir")
        val target = File(targetDir, apkName)
        // Never overwrite a build: every build is a record.
        check(!target.exists()) { "$target already exists — a build number was reused. Raise BUILD_NUMBER." }
        apk.copyTo(target)
        println(">>> ${target.absolutePath}")
        println(">>> versionCode $versionCode")
        propsFile.writeText(propsFile.readText()
            .replace(Regex("(?m)^BUILD_NUMBER=.*$"), "BUILD_NUMBER=$nextBuildNumber")
            .replace(Regex("(?m)^FORK_VERSION_CODE=.*$"), "FORK_VERSION_CODE=$nextVersionCode"))
        println(">>> BUILD_NUMBER raised to $nextBuildNumber, FORK_VERSION_CODE to $nextVersionCode")
    }
}
