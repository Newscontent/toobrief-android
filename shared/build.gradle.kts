import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    androidLibrary {
        namespace = "com.prod.contentnews.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.datastore.preferences)
                implementation(libs.androidx.room.ktx)
                implementation(libs.androidx.room.runtime)
                implementation(libs.compose.uiToolingPreview)
                implementation(libs.ktor.client.android)
                implementation(libs.androidx.core.ktx)
                implementation(libs.firebase.auth)
                // Pin versions — platform()/BOM is not available inside KMP sourceSet deps.
            implementation(libs.firebase.messaging)
            implementation(libs.google.signin)
            implementation(libs.kotlinx.coroutines.play.services)
            implementation(libs.play.review)
            implementation(libs.play.review.ktx)
            implementation("androidx.media3:media3-exoplayer:1.5.1")
            implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
            implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
            implementation("androidx.media3:media3-database:1.5.1")
            implementation("androidx.media3:media3-datasource:1.5.1")
            implementation("androidx.media3:media3-ui:1.5.1")
        }
        commonMain.dependencies {
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(compose.materialIconsExtended)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.core)
        }
        iosMain {
            kotlin.srcDir(layout.buildDirectory.dir("generated/iosSecrets"))
            dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.prod.contentnews.shared.generated.resources"
}

val generateIosSecrets by tasks.registering {
    val outputDir = layout.buildDirectory.dir("generated/iosSecrets")
    val localPropertiesFile = rootProject.file("local.properties")
    inputs.file(localPropertiesFile).optional()
    outputs.dir(outputDir)
    doLast {
        val props = Properties()
        if (localPropertiesFile.exists()) {
            localPropertiesFile.inputStream().use { props.load(it) }
        }
        fun escape(value: String): String =
            value.replace("\\", "\\\\").replace("\"", "\\\"")
        val apiKey = escape(props.getProperty("NEWS_API_KEY", "").trim())
        val apiUrl = escape(
            props.getProperty("NEWS_API_BASE_URL", "https://api.toobrief.com")
                .trim()
                .trimEnd('/'),
        ).ifBlank { "https://api.toobrief.com" }
        val useFake = false
        val dir = outputDir.get().asFile
        dir.mkdirs()
        dir.resolve("IosGradleSecrets.kt").writeText(
            """
            package com.prod.contentnews

            internal object IosGradleSecrets {
                const val NEWS_API_BASE_URL = "$apiUrl"
                const val NEWS_API_KEY = "$apiKey"
                const val USE_FAKE_NEWS = $useFake
            }

            """.trimIndent() + "\n",
        )
    }
}

tasks.withType(org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile::class.java).configureEach {
    if (name.contains("Ios", ignoreCase = true)) {
        dependsOn(generateIosSecrets)
    }
}

tasks.matching { it.name.contains("embedAndSignAppleFrameworkForXcode", ignoreCase = true) }.configureEach {
    dependsOn(generateIosSecrets)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    androidRuntimeClasspath(libs.compose.uiTooling)
}
