import groovy.json.JsonSlurper
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties().apply {
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}
val newsApiKey = localProperties.getProperty("NEWS_API_KEY", "").trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val newsApiBaseUrl = localProperties.getProperty("NEWS_API_BASE_URL", "https://api.toobrief.com")
    .trim()
    .trimEnd('/')
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val useFakeNews = localProperties.getProperty("USE_FAKE_NEWS", "false").trim()
    .equals("true", ignoreCase = true)
val googleServicesConfig = file("google-services.json").takeIf { it.exists() }
    ?.let { JsonSlurper().parse(it) as Map<*, *> }
val configuredAndroidClient = (googleServicesConfig?.get("client") as? List<*>)
    ?.filterIsInstance<Map<*, *>>()
    ?.firstOrNull { client ->
        val info = client["client_info"] as? Map<*, *>
        val androidInfo = info?.get("android_client_info") as? Map<*, *>
        androidInfo?.get("package_name") == "com.prod.contentnews"
    }
val configuredWebClientId = (configuredAndroidClient?.get("oauth_client") as? List<*>)
    ?.filterIsInstance<Map<*, *>>()
    ?.firstOrNull { (it["client_type"] as? Number)?.toInt() == 3 }
    ?.get("client_id") as? String ?: ""
val googleWebClientId = localProperties.getProperty("GOOGLE_WEB_CLIENT_ID", "")
    .trim().ifBlank { configuredWebClientId }
    .replace("\\", "\\\\").replace("\"", "\\\"")
val firebaseAppId = localProperties.getProperty("FIREBASE_APP_ID", "").trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val firebaseApiKey = localProperties.getProperty("FIREBASE_API_KEY", "").trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val firebaseProjectId = localProperties.getProperty("FIREBASE_PROJECT_ID", "").trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val hasGoogleServices = file("google-services.json").exists()
val hasLocalFirebaseConfig = firebaseAppId.isNotBlank() &&
    firebaseApiKey.isNotBlank() &&
    firebaseProjectId.isNotBlank()
val hasFirebase = hasGoogleServices || hasLocalFirebaseConfig

dependencies {
    implementation(projects.shared)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.ktor.client.android)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.messaging)
    implementation(libs.google.signin)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.app.update)
    implementation(libs.play.app.update.ktx)
    implementation(libs.play.review)
    implementation(libs.play.review.ktx)

    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-database:1.5.1")
    implementation("androidx.media3:media3-datasource:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")

    testImplementation(libs.junit)
}

android {
    namespace = "com.prod.contentnews"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.prod.contentnews"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 32
        versionName = "1.6.22"

        buildConfigField("String", "NEWS_API_BASE_URL", "\"$newsApiBaseUrl\"")
        buildConfigField("String", "NEWS_API_KEY", "\"$newsApiKey\"")
        buildConfigField("boolean", "USE_FAKE_NEWS", useFakeNews.toString())
        buildConfigField("boolean", "ENABLE_CRASHLYTICS", hasGoogleServices.toString())
        buildConfigField("boolean", "ENABLE_FIREBASE", hasFirebase.toString())
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$firebaseAppId\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKey\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")

        // Injected by google-services plugin when google-services.json has a Web client (type 3).
        // Also inject from local.properties when JSON is missing OR lacks client_type 3.
        val googleServicesFile = file("google-services.json")
        val jsonHasWebClient = googleServicesFile.exists() &&
            googleServicesFile.readText().contains(Regex("\"client_type\"\\s*:\\s*3"))
        if (googleWebClientId.isNotBlank() && !jsonHasWebClient) {
            resValue("string", "default_web_client_id", googleWebClientId)
        }

        resourceConfigurations += listOf("en", "hi", "mr", "ml", "te")
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "USE_FAKE_NEWS", useFakeNews.toString())
        }
        getByName("release") {
            buildConfigField("boolean", "USE_FAKE_NEWS", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

if (hasGoogleServices) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

// A production app must never silently ship with push disabled or registration unauthenticated.
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        check(hasFirebase) { "Release requires google-services.json or complete Firebase configuration" }
        check(newsApiKey.isNotBlank()) { "Release requires NEWS_API_KEY for device registration" }
    }
}
