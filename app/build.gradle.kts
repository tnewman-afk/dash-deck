import com.android.build.api.artifact.SingleArtifact
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.Date
import java.util.zip.ZipFile
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Car screen mockups for the README (tools/mockups.sh): Paparazzi draws them on the JVM. Only with
// -Pmockups, so ordinary builds and CI don't carry it; it doesn't support the configuration cache here.
val mockups = providers.gradleProperty("mockups").isPresent
if (mockups) apply(plugin = libs.plugins.paparazzi.get().pluginId)

android {
    namespace = "net.prototux.aare"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "app.dashdeck"
        // Android 7. Newer features need newer Android: notification channels and foreground-
        // service start (8), car audio by screen capture and the modern Wi-Fi join (10), Shizuku
        // capture (12); older phones fall back or go without. A one-time notice on Android 7
        // (MainActivity) lists what's limited there.
        minSdk = 24
        targetSdk = 37
        // The released version, raised in the release commit (the release workflow checks that the
        // tag matches): F-Droid builds the tag and reads it from here. versionCode is
        // major * 10000 + minor * 100 + patch. -PversionName / -PversionCode still override it.
        versionCode = 600
        versionName = "0.6.0"
        providers.gradleProperty("versionCode").orNull?.let { versionCode = it.toInt() }
        providers.gradleProperty("versionName").orNull?.let { versionName = it }
        // A second copy next to the installed one, to try a first start: -Pdashdeck.idSuffix=.trial
        providers.gradleProperty("dashdeck.idSuffix").orNull?.let { applicationIdSuffix = it }
        // The check for a newer release on GitHub (UpdateChecker): off with -Paare.updateCheck=false,
        // for stores that update the app themselves (F-Droid). DashDeck: off unless asked for, as AARE's
        // releases are signed with another key and carry another application id.
        buildConfigField("boolean", "UPDATE_CHECK", (providers.gradleProperty("aare.updateCheck").orNull == "true").toString())
    }

    signingConfigs {
        // Release key from the environment (the release workflow's secrets). Without it the
        // release APK is unsigned: use the debug one locally.
        val keystore = providers.environmentVariable("AARE_KEYSTORE").orNull
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("AARE_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("AARE_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("AARE_KEY_PASSWORD").orNull
            }
        }
    }

    // DashDeck: Android refuses two apps that define the same permission, and AARE defines
    // android.car.permission.TEMPLATE_RENDERER too. "full" defines it (src/full); "beside" only
    // uses it, to install next to AARE.
    flavorDimensions += "install"
    productFlavors {
        create("full") { dimension = "install" }
        create("beside") { dimension = "install" }
    }

    buildTypes {
        release {
            // DashDeck: without a release key, this computer's debug key, so that a release build
            // installs. Debug builds draw the car screen noticeably slower.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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
        aidl = true
    }
    if (mockups) sourceSets["test"].kotlin.srcDir("src/mockups/java")
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/versions/**")
    }
    lint {
        // a sideloaded app: no Play Store policy checks
        disable += setOf("ProtectedPermissions", "QueryAllPackagesPermission")
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // CI's check on every pull request (-Paare.apiCheck): only calls the oldest supported
        // Android doesn't have, which crash there and nowhere else. Everything else lint finds,
        // missing translations included, waits for the release's own lint.
        if (providers.gradleProperty("aare.apiCheck").isPresent) checkOnly += "NewApi"
    }
}

// DashDeck: the phone certificate in the app (docs/certificates.md). Most factory head units only accept
// the one Google issued for Android Auto, so every build takes the current one from the repository the app
// updates it from (CertificateDownload), and stops when it isn't genuine or is about to expire. It is only
// ever in the build folder and the APK, never in git. -Pdashdeck.bundleCert=false builds without it.
val bundleCert = providers.gradleProperty("dashdeck.bundleCert").orNull != "false"

/** What a phone certificate has to pass, for the tasks below. The app's own check is CertificateDownload.check. */
abstract class PhoneCertificateTask : DefaultTask() {
    /** SHA-256 of the Google Automotive Link CA certificate that head units trust. */
    @get:Input abstract val caSha256: Property<String>
    /** An app that warns about its own certificate from the first day isn't worth building. */
    @get:Input abstract val minDaysLeft: Property<Int>

    /** Throws unless [certPem] was issued by the pinned CA, lasts long enough, and [keyPem] is its key. Returns its expiry. */
    protected fun check(certPem: String, keyPem: String): Date {
        val chain = CertificateFactory.getInstance("X.509").generateCertificates(certPem.byteInputStream()).map { it as X509Certificate }
        val leaf = chain.firstOrNull() ?: error("there is no certificate in it")
        val ca = chain.firstOrNull { c -> MessageDigest.getInstance("SHA-256").digest(c.encoded).joinToString("") { "%02x".format(it) } == caSha256.get() }
            ?: error("it doesn't come with Google Automotive Link's CA certificate")
        runCatching { leaf.verify(ca.publicKey) }.getOrElse { error("Google Automotive Link didn't sign it") }
        leaf.checkValidity()
        val left = (leaf.notAfter.time - System.currentTimeMillis()) / (24 * 60 * 60 * 1000L)
        check(left >= minDaysLeft.get()) { "it expires in $left days (${leaf.notAfter}), and at least ${minDaysLeft.get()} are needed" }
        val der = Base64.getMimeDecoder().decode(keyPem.lines().filter { !it.startsWith("-----") }.joinToString(""))
        val key = KeyFactory.getInstance(leaf.publicKey.algorithm).generatePrivate(PKCS8EncodedKeySpec(der))
        val alg = if (key.algorithm == "EC") "SHA256withECDSA" else "SHA256withRSA"
        val probe = "DashDeck".toByteArray()
        val signed = Signature.getInstance(alg).apply { initSign(key); update(probe) }.sign()
        check(Signature.getInstance(alg).apply { initVerify(leaf.publicKey); update(probe) }.verify(signed)) { "the key isn't this certificate's" }
        return leaf.notAfter
    }
}

/** Downloads the current certificate and key as assets, keeping the last good ones for a build without a network. */
@DisableCachingByDefault(because = "Asks a server what is current")
abstract class FetchPhoneCertificate : PhoneCertificateTask() {
    @get:Input abstract val source: Property<String>
    @get:Internal abstract val offline: Property<Boolean>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun fetch() {
        val dir = outputDir.get().asFile.resolve("phone_identity")
        val cert = dir.resolve("certificate.pem")
        val key = dir.resolve("private-key.pem")
        val version = dir.resolve("version.txt")
        val kept = runCatching { check(cert.readText(), key.readText()) }.isSuccess && version.isFile
        try {
            if (offline.get()) throw IOException("Gradle runs offline")
            val latest = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(get("metadata.json"))?.groupValues?.get(1)
                ?: throw GradleException("${source.get()}/metadata.json has no version")
            if (!kept || version.readText() != latest) {
                val newCert = get("certificate.pem")
                val newKey = get("private-key.pem")
                runCatching { check(newCert, newKey) }.onFailure {
                    throw GradleException("The phone certificate of Android Auto $latest can't go in the app: ${it.message}", it)
                }
                dir.deleteRecursively()
                dir.mkdirs()
                cert.writeText(newCert)
                key.writeText(newKey)
                version.writeText(latest)
            }
        } catch (e: IOException) {
            if (!kept) throw GradleException("Couldn't download the phone certificate (${e.message}). " +
                "Build with a network, or without the certificate: -Pdashdeck.bundleCert=false", e)
            logger.warn("Couldn't ask for a newer phone certificate (${e.message}): keeping Android Auto ${version.readText()}'s")
        }
        logger.lifecycle("Phone certificate: Android Auto ${version.readText()}, valid until ${check(cert.readText(), key.readText())}")
    }

    private fun get(file: String): String {
        val c = URI("${source.get()}/$file").toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "DashDeck-build")
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode} for $file")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}

/** Opens the finished APK: the certificate has to be in it, whole and genuine. */
@DisableCachingByDefault(because = "Has no output to keep")
abstract class CheckApkPhoneCertificate : PhoneCertificateTask() {
    @get:InputDirectory abstract val apkDir: DirectoryProperty

    @TaskAction
    fun check() {
        val apks = apkDir.get().asFile.walkTopDown().filter { it.extension == "apk" }.toList()
        check(apks.isNotEmpty()) { "no APK in ${apkDir.get()}" }
        for (apk in apks) ZipFile(apk).use { zip ->
            fun asset(name: String): String {
                val entry = zip.getEntry("assets/phone_identity/$name") ?: throw GradleException("${apk.name} has no phone certificate ($name)")
                return zip.getInputStream(entry).bufferedReader().use { it.readText() }
            }
            val until = runCatching { check(asset("certificate.pem"), asset("private-key.pem")) }
                .getOrElse { throw GradleException("The phone certificate in ${apk.name} is no good: ${it.message}", it) }
            check(asset("version.txt").isNotBlank()) { "${apk.name} doesn't say which Android Auto its certificate is from" }
            logger.lifecycle("${apk.name}: phone certificate of Android Auto ${asset("version.txt")}, valid until $until")
        }
    }
}

/** Hands the fetched certificate to the unit tests (BundledCertificateTest). */
class PhoneCertificateForTests(
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) val dir: Provider<Directory>,
) : CommandLineArgumentProvider {
    override fun asArguments() = listOf("-Ddashdeck.phoneCertificate=${dir.get().asFile.resolve("phone_identity").absolutePath}")
}

if (bundleCert) {
    tasks.withType<PhoneCertificateTask>().configureEach {
        caSha256.set("49e52efc13ad2ed09f204c3b10698bd84bb7105f510558aa14b8119a5c4ad17f")
        minDaysLeft.set(14) // CertificateUpdates.WARN_DAYS
    }
    val fetchPhoneCertificate = tasks.register<FetchPhoneCertificate>("fetchPhoneCertificate") {
        group = "build"
        description = "Downloads and checks the phone certificate that goes in the app"
        source.set("https://raw.githubusercontent.com/iscle/android-auto-certificates/main/android-auto/latest")
        offline.set(gradle.startParameter.isOffline)
        outputs.upToDateWhen { false } // every build asks; unchanged files leave the rest up to date
    }
    androidComponents {
        onVariants { variant ->
            variant.sources.assets?.addGeneratedSourceDirectory(fetchPhoneCertificate, FetchPhoneCertificate::outputDir)
            val name = variant.name.replaceFirstChar { it.uppercase() }
            val checkApk = tasks.register<CheckApkPhoneCertificate>("check${name}ApkPhoneCertificate") {
                group = "verification"
                description = "Checks the phone certificate inside the $name APK"
                apkDir.set(variant.artifacts.get(SingleArtifact.APK))
            }
            tasks.matching { it.name == "assemble$name" }.configureEach { dependsOn(checkApk) }
        }
    }
    tasks.withType<Test>().configureEach {
        jvmArgumentProviders.add(PhoneCertificateForTests(fetchPhoneCertificate.flatMap { it.outputDir }))
    }
}
dependencies {
    implementation(project(":aap"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.projected)
    implementation(libs.media3.session)
    // The car screen's own video player (local videos, Jellyfin).
    implementation(libs.media3.exoplayer)
    // Jellyfin re-encodes heavy files for the car as HLS.
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.kotlinx.coroutines.android)
    // Car audio without the screen-capture consent: through Shizuku (adb rights), or Android's
    // audio-policy interface when installed as a privileged app (tools/magisk).
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.hiddenapibypass)
    testImplementation(libs.junit)
    // vehicles.json and Jellyfin answers are parsed with the platform's org.json, which unit tests only see as a stub.
    testImplementation(libs.org.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
