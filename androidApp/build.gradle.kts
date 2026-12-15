import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.ksp)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.firebaseCrashlytics)
}

val javaVersion = JavaVersion.toVersion(libs.versions.javaVersion.get())

kotlin {
    target {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(javaVersion.toString()))
        }
    }

    dependencies {
        implementation(libs.androidx.appfunctions)
        implementation(libs.kotlinx.coroutines.core)
        implementation(projects.shared)
        implementation(projects.common.platformSpecific)
    }
}

dependencies {
    ksp(libs.androidx.appfunctions.compiler)
}

android {
    val appId = "com.security.chat.multiplatform.android"
    val signingProperties = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) {
            file.inputStream().use(::load)
        }
    }
    val releaseStoreFilePath = signingProperties.getProperty("storeFile")
        ?: providers.gradleProperty("RELEASE_STORE_FILE").orNull
    val releaseStorePassword = signingProperties.getProperty("storePassword")
        ?: providers.gradleProperty("RELEASE_STORE_PASSWORD").orNull
    val releaseKeyAlias = signingProperties.getProperty("keyAlias")
        ?: providers.gradleProperty("RELEASE_KEY_ALIAS").orNull
    val releaseKeyPassword = signingProperties.getProperty("keyPassword")
        ?: providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull
    val hasReleaseSigning = !releaseStoreFilePath.isNullOrBlank() &&
            !releaseStorePassword.isNullOrBlank() &&
            !releaseKeyAlias.isNullOrBlank() &&
            !releaseKeyPassword.isNullOrBlank()

    namespace = appId
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = appId
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = libs.versions.appVersionCode.get().toInt()
        versionName = libs.versions.appVrersionName.get()
    }
    androidResources {
        localeFilters += listOf("en", "ru")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "DebugProbesKt.bin"
        }
    }

    val variantNameRelease = "release"

    signingConfigs {
        create(variantNameRelease) {
            if (hasReleaseSigning) {
                storeFile = file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        getByName(variantNameRelease) {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName(variantNameRelease)
            }
            configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = true
            }
        }
        getByName("debug") {
            configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }
}
