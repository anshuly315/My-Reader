import java.net.URI
import java.security.MessageDigest

plugins {
    alias(libs.plugins.flowfolio.android.application)
    alias(libs.plugins.flowfolio.android.compose)
    alias(libs.plugins.flowfolio.hilt)
    alias(libs.plugins.androidx.baselineprofile)
}

val benchmarkBuildTypes = setOf("benchmarkRelease", "nonMinifiedRelease")

android {
    namespace = "com.flowfolio"

    defaultConfig {
        applicationId = "com.flowfolio"
        // ADR-0042: the release version lives in gradle.properties, so a release changes one file.
        versionCode = providers.gradleProperty("flowfolio.versionCode").get().toInt()
        versionName = providers.gradleProperty("flowfolio.versionName").get()
        // The adb hooks the measurement tools use (openBookId, importPath, startPage, gcNow): debug builds always
        // have them; of the release-like builds only the baseline-profile plugin's benchmark build types do.
        buildConfigField("boolean", "MEASUREMENT_HOOKS", "false")
        // ADR-0057: the processor types FlowFolio ships for. 32-bit x86 (53 MB that some prebuilt libraries bring) is
        // left out: no phone uses it, and x86_64 covers emulators.
        // -Pflowfolio.abis=arm64-v8a builds for one processor type only: the cloud build uses it to keep the APK small.
        ndk { abiFilters += (providers.gradleProperty("flowfolio.abis").orNull?.split(",") ?: SHIPPED_ABIS) }
    }

    // ADR-0057: a release is also built as one APK per processor type, beside the universal APK, so a phone downloads
    // only its own code (about 150 MB instead of 357 MB on arm64). Only for release builds: the debug APK handed over
    // for testing stays one file.
    val releasing = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
    splits {
        abi {
            isEnable = releasing
            reset()
            include(*SHIPPED_ABIS.toTypedArray())
            isUniversalApk = true
        }
    }

    buildFeatures { buildConfig = true }

    // Two editions of one app (owner, 2026-11-12), same package and key, so either updates the other in place:
    // Essential downloads the optional packs on request; Full carries them (fetchBundledPacks) and never asks.
    flavorDimensions += "edition"
    productFlavors {
        create("essential") {
            dimension = "edition"
            isDefault = true
        }
        create("full") { dimension = "edition" }
    }
    // The bundled models are already compressed or do not compress: stored as they are, read with one copy.
    androidResources {
        noCompress += listOf("gz")
        // The app speaks English only; without this, libraries bring their own texts in some 80 other languages.
        localeFilters += "en"
    }

    // Tables for two post-quantum ciphers (Picnic and SIKE, 4 MB) in the BouncyCastle that PDFBox brings. No PDF uses
    // them, and R8 drops the classes that would read them.
    packaging { resources { excludes += "/org/bouncycastle/pqc/**" } }

    // ADR-0036: one fixed key for the dev builds the owner sideloads, so each APK updates the last in place. It lives
    // outside the repo (`flowfolio.devSigning.*` in ~/.gradle/gradle.properties); without it (CI, other machines)
    // debug builds keep the SDK's own debug key.
    val devStore = providers.gradleProperty("flowfolio.devSigning.storeFile").orNull
    // Cloud builds have no ~/.gradle/gradle.properties, so they sign with the personal sideload key kept beside the
    // app (reader-dev.jks): every cloud APK then updates the last one in place instead of being a "different app".
    val sharedKey = file("reader-dev.jks").takeIf { it.exists() }
    val devSigning = when {
        devStore != null -> signingConfigs.create("dev") {
            storeFile = file(devStore)
            storePassword = providers.gradleProperty("flowfolio.devSigning.storePassword").get()
            keyAlias = providers.gradleProperty("flowfolio.devSigning.keyAlias").get()
            keyPassword = providers.gradleProperty("flowfolio.devSigning.keyPassword").get()
        }

        sharedKey != null -> signingConfigs.create("dev") {
            storeFile = sharedKey
            storePassword = "readerdev"
            keyAlias = "reader"
            keyPassword = "readerdev"
        }

        else -> null
    }

    // ADR-0042: the release key, also outside the repo (`flowfolio.releaseSigning.*`). Without it a release build
    // would come out unsigned, which `checkReleaseSigning` below turns into a failure rather than a surprise.
    val releaseStore = providers.gradleProperty("flowfolio.releaseSigning.storeFile").orNull
    val releaseSigning = releaseStore?.let {
        signingConfigs.create("release") {
            storeFile = file(it)
            storePassword = providers.gradleProperty("flowfolio.releaseSigning.storePassword").get()
            keyAlias = providers.gradleProperty("flowfolio.releaseSigning.keyAlias").get()
            keyPassword = providers.gradleProperty("flowfolio.releaseSigning.keyPassword").get()
            // v1 (JAR signing) is only needed below API 24 and minSdk is 29, so it is dead weight.
            // v3 is the one that matters here: it is the only scheme that can carry a rotation lineage,
            // so an APK without it can never nominate a successor key even while we still hold this one.
            // The first release key was lost with no way back (ADR-0049); this is what keeps that door open.
            enableV1Signing = false
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug {
            // Lets a debug build sit next to a future release build on the same device.
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            devSigning?.let { signingConfig = it }
        }
        release {
            releaseSigning?.let { signingConfig = it }
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The build sideloaded to the owner's phone (2026-11-23): the same app as debug (`.dev`, the same key, so it
        // updates in place and keeps the library), but shrunk and optimised like a release: R8 removes unused code
        // and resources, which takes the APK from about 220 MB to well under half and makes it start faster.
        create("sideload") {
            initWith(getByName("release"))
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            matchingFallbacks += listOf("release")
            signingConfig = devSigning ?: signingConfigs.getByName("debug")
        }
        // Created by the baseline-profile plugin from `release`: installable (debug key) and drivable from adb, so
        // :benchmark can open a book. Never shipped.
        configureEach {
            if (name in benchmarkBuildTypes) signingConfig = signingConfigs.getByName("debug")
        }
    }
}

/**
 * A release must be signed with the release key, and nothing else (ADR-0042).
 *
 * Without `flowfolio.releaseSigning.*` the release build type simply has no signing config, and `assembleRelease`
 * hands back an unsigned APK with no complaint -- which is how 0.3.0-alpha.2 came to be signed by hand with the dev
 * key. The dev key signs every sideloaded build and lives on a development machine; it must never become the
 * identity users update against. So the build stops instead, and says what is missing.
 */
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    val keyed = providers.gradleProperty("flowfolio.releaseSigning.storeFile").orNull != null
    doLast {
        check(keyed) {
            "No release signing key. Set flowfolio.releaseSigning.storeFile, .storePassword, .keyAlias and " +
                ".keyPassword in ~/.gradle/gradle.properties, pointing at the keystore for " +
                "CN=FlowFolio Release (ADR-0042). Never sign a release with the dev key: Android treats a " +
                "differently signed APK as a different app, so no existing install can upgrade."
        }
    }
}

tasks.matching {
    it.name.startsWith("package") && it.name.endsWith("Release") && "Benchmark" !in it.name && "NonMinified" !in it.name
}.configureEach { dependsOn(checkReleaseSigning) }

/**
 * Downloads the Full edition's packs (`bundled-packs.tsv`) into its assets, each checked against its pinned SHA-256.
 * Files already there with the right hash are kept, so this costs nothing after the first build.
 */
abstract class FetchBundledPacks : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun fetch() {
        val root = outputDir.get().asFile.resolve("packs")
        manifest.get().asFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
            val (group, url, sha) = line.split('\t')
            val target = root.resolve(group).resolve(url.substringAfterLast('/'))
            if (target.isFile && sha256(target) == sha) return@forEach
            target.parentFile.mkdirs()
            val part = File(target.path + ".part")
            URI(url).toURL().openStream().use { input -> part.outputStream().use { input.copyTo(it) } }
            check(sha256(part) == sha) { "${target.name} does not match its pinned SHA-256" }
            target.delete()
            check(part.renameTo(target))
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

val fetchBundledPacks = tasks.register<FetchBundledPacks>("fetchBundledPacks") {
    manifest.set(layout.projectDirectory.file("bundled-packs.tsv"))
    outputDir.set(layout.buildDirectory.dir("bundledPacks"))
}

/**
 * Copies the repository's `CHANGELOG.md` into the APK's assets (ADR-0052), so What's new reads this build's own notes
 * on the phone, offline, instead of asking the releases page.
 */
abstract class CopyChangelog : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val changelog: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.mkdirs()
        changelog.get().asFile.copyTo(out.resolve("CHANGELOG.md"), overwrite = true)
    }
}

val copyChangelog = tasks.register<CopyChangelog>("copyChangelog") {
    changelog.set(rootProject.layout.projectDirectory.file("../CHANGELOG.md"))
}

// The plugin copies `release` into these build types after the DSL runs, so the flag is set per variant instead.
androidComponents {
    // The Full edition exists as a release build only: debug builds, tests, lint and benchmarks are the Essential
    // edition's, so they never download the packs (about 180 MB).
    beforeVariants { variant ->
        if (variant.flavorName == "full" && variant.buildType != "release") variant.enable = false
    }
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyChangelog, CopyChangelog::outputDir)
        if (variant.flavorName == "full") {
            variant.sources.assets?.addGeneratedSourceDirectory(fetchBundledPacks, FetchBundledPacks::outputDir)
        }
        if (variant.buildType in benchmarkBuildTypes) {
            variant.buildConfigFields?.put(
                "MEASUREMENT_HOOKS",
                com.android.build.api.variant.BuildConfigField("boolean", "true", "adb hooks for :benchmark")
            )
        }
    }
}

baselineProfile {
    // Profiles are recorded on a device by hand (see CLAUDE.md), then committed; builds never record one.
    automaticGenerationDuringBuild = false
}

dependencies {
    baselineProfile(projects.benchmark)
    implementation(libs.androidx.profileinstaller)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.feature.library)
    implementation(projects.feature.reader)
    implementation(projects.feature.reader.riffle)
    implementation(projects.feature.tools)
    implementation(projects.core.ai)
    implementation(projects.core.pdftools)
    implementation(projects.core.catalog)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

/** The processor types a release ships for (ADR-0057). */
val SHIPPED_ABIS: List<String> get() = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
