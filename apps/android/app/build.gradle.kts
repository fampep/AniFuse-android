import java.util.Properties
import org.gradle.api.tasks.testing.Test

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties()
if (localPropertiesFile.exists()) {
    localPropertiesFile.inputStream().use { localProperties.load(it) }
}

fun configValue(property: String, env: String, default: String = ""): String {
    val fromGradle = project.findProperty(property) as String?
    return (fromGradle ?: localProperties.getProperty(property) ?: System.getenv(env) ?: default)
        .trim()
        .replace("\\", "")
        .replace("\"", "")
}

/** Shared release cut: repo-root `VERSION` (name=… / code=…). */
fun monorepoRelease(): Pair<String, Int> {
    val file = rootProject.file("../../VERSION")
    require(file.exists()) { "Missing monorepo VERSION at ${file.canonicalPath}" }
    val props = Properties()
    file.inputStream().use { props.load(it) }
    val name = props.getProperty("name")?.trim().orEmpty()
    val code = props.getProperty("code")?.trim()?.toIntOrNull()
    require(name.isNotEmpty() && code != null) { "VERSION must set name= and code=" }
    return name to code
}

/**
 * Client fields from a google-services.json, without the google-services
 * plugin (which fails the build when the file is missing). Empty map = off.
 */
fun firebaseClientConfig(packageName: String): Map<String, String> {
    val path = System.getenv("GOOGLE_SERVICES_JSON_PATH")?.trim().orEmpty()
    val file = if (path.isNotEmpty()) file(path) else file("google-services.json")
    if (!file.isFile) return emptyMap()
    return runCatching {
        @Suppress("UNCHECKED_CAST")
        val root = groovy.json.JsonSlurper().parse(file) as Map<String, Any?>
        val info = root["project_info"] as Map<String, Any?>
        val clients = root["client"] as List<Map<String, Any?>>
        val client = clients.firstOrNull { c ->
            val ci = c["client_info"] as Map<String, Any?>
            val android = ci["android_client_info"] as Map<String, Any?>?
            android?.get("package_name") == packageName
        } ?: clients.first()
        val clientInfo = client["client_info"] as Map<String, Any?>
        val keys = client["api_key"] as List<Map<String, Any?>>
        fun clean(v: Any?) = v?.toString()?.trim()?.replace("\"", "")?.replace("\\", "").orEmpty()
        mapOf(
            "projectId" to clean(info["project_id"]),
            "senderId" to clean(info["project_number"]),
            "appId" to clean(clientInfo["mobilesdk_app_id"]),
            "apiKey" to clean(keys.firstOrNull()?.get("current_key")),
        )
    }.getOrElse {
        logger.warn("google-services.json unreadable; FCM stays off")
        emptyMap()
    }
}

val (releaseName, releaseCode) = monorepoRelease()

android {
    namespace = "site.anikitty.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "site.anikitty.app"
        minSdk = 26
        targetSdk = 35
        versionCode = releaseCode
        versionName = releaseName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Public AniList client id. Sign-in is the implicit grant, so the APK has no secret.
        val anilistClientId = configValue("anilistClientId", "ANILIST_CLIENT_ID", "56768")
        buildConfigField("String", "ANILIST_CLIENT_ID", "\"$anilistClientId\"")
        // Public TMDB key. A gradle property, local.properties, or TMDB_API_KEY overrides it.
        // A blank override keeps this default. Settings can still replace it on the phone.
        val tmdbApiKey = configValue(
            "tmdbApiKey",
            "TMDB_API_KEY",
            "d708d48abb71e5352958f6e17209f960",
        ).ifBlank { "d708d48abb71e5352958f6e17209f960" }
        val fanartApiKey = configValue("fanartApiKey", "FANART_API_KEY")
        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbApiKey\"")
        buildConfigField("String", "FANART_API_KEY", "\"$fanartApiKey\"")
        // Crash reporting DSN: Gradle property `sentryDsn`, local.properties, or
        // the SENTRY_DSN CI secret. Never committed; blank = Sentry stays off.
        val sentryDsn = configValue("sentryDsn", "SENTRY_DSN")
        buildConfigField("String", "SENTRY_DSN", "\"$sentryDsn\"")
        // Firebase (FCM new-episode push): read from google-services.json at
        // app/google-services.json or $GOOGLE_SERVICES_JSON_PATH (CI writes it
        // from the GOOGLE_SERVICES_JSON secret). Never committed. Without it
        // every field is blank, Firebase never starts, and alerts stay local.
        val firebase = firebaseClientConfig("site.anikitty.app")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebase["projectId"].orEmpty()}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${firebase["appId"].orEmpty()}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${firebase["apiKey"].orEmpty()}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${firebase["senderId"].orEmpty()}\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        debug {
            // Same id/name as release so sideloaded APKs stay "AniKitty 1.0.0"
            // instead of site.anikitty.app.debug / 0.x-local-debug.
            isDebuggable = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Prefer release keystore when present; otherwise sign with the
            // debug key so a clean 1.0.0 APK is still installable.
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            // Robolectric screenshot renders need the merged res/ (drawables, fonts).
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    sourceSets {
        getByName("main") {
            // Provider resolvers live in the extensions repo tree so that
            // folder is the place to build the extension version.
            java.srcDir("../../../extensions/providers/anikoto")
            java.srcDir("../../../extensions/providers/gotaku")
            java.srcDir("../../../extensions/providers/reanime")
            java.srcDir("../../../extensions/providers/mkissa")
            java.srcDir("../../../extensions/providers/kaa")
            java.srcDir("../../../extensions/providers/animex")
            java.srcDir("../../../extensions/providers/xanime")
            java.srcDir("../../../extensions/providers/aninz")
            java.srcDir("../../../extensions/providers/anipm")
            java.srcDir("../../../extensions/providers/gogoanime")
            java.srcDir("../../../extensions/providers/anizone")
            java.srcDir("../../../extensions/providers/aniwaves")
            java.srcDir("../../../extensions/providers/animegg")
            java.srcDir("../../../extensions/providers/anigato")
            java.srcDir("../../../extensions/providers/anihosts")
            java.srcDir("../../../extensions/providers/oneko")
            java.srcDir("../../../extensions/providers/anirex")
            java.srcDir("../../../extensions/providers/animeheaven")
            java.srcDir("../../../extensions/providers/2dhive")
            java.srcDir("../../../extensions/providers/hinatatv")
            java.srcDir("../../../extensions/providers/mmani")
            java.srcDir("../../../extensions/providers/animenexus")
            java.srcDir("../../../extensions/providers/miruro")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.0")
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.0")
    implementation("androidx.media3:media3-database:1.5.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.media3:media3-ui:1.5.0")
    implementation("androidx.media3:media3-session:1.5.0")
    implementation("androidx.media3:media3-cast:1.5.0")
    implementation("dev.chrisbanes.haze:haze:1.2.2")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("androidx.appcompat:appcompat:1.7.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-gif:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Crash reporting; initialised by hand only when a DSN is configured.
    implementation("io.sentry:sentry-android-core:8.67.0")
    // FCM for new-episode push; inert unless the build has Firebase config.
    implementation("com.google.firebase:firebase-messaging:24.1.0")
    // Home-screen widgets.
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("com.google.zxing:core:3.5.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    testImplementation("junit:junit:4.13.2")
    // Android's unit-test stub replaces org.json with methods that throw.
    // The real parser lets resolver fixture tests read recorded JSON.
    testImplementation("org.json:json:20240303")
    // JVM screenshot renders (no device): Robolectric + Roborazzi. Only run with -Pshots.
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.40.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.40.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    implementation("androidx.browser:browser:1.8.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Screenshot renders live in site.anikitty.app.screenshots and only run with
// `./gradlew :app:testDebugUnitTest -Pshots` (the Screenshots workflow).
// Normal unit-test runs skip them.
val recordShots = project.hasProperty("shots")
tasks.withType<Test>().configureEach {
    if (recordShots) {
        filter { includeTestsMatching("site.anikitty.app.screenshots.*") }
        systemProperty("roborazzi.test.record", "true")
        systemProperty("anifuse.shots.dir", rootProject.file("../../docs/screenshots/renders").absolutePath)
        maxHeapSize = "3g"
        ignoreFailures = true
        // Stream progress into the job log; a render run is long and talks to AniList.
        testLogging {
            events("started", "passed", "failed")
            showStandardStreams = true
        }
    } else {
        exclude("**/screenshots/**")
    }
}

// android.jar's org.json is a stub that throws. Put the real parser first.
tasks.withType<Test>().configureEach {
    doFirst {
        val json = classpath.files.firstOrNull { it.name.startsWith("json-") } ?: return@doFirst
        classpath = project.files(json) + classpath
    }
}
