import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val commitShaProp: String = (project.findProperty("commitSha") as String?)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: "local-dev"

val repoNameProp: String = (project.findProperty("repoName") as String?)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: "owner/pixl"

val buildNumberProp: Int = (project.findProperty("buildNumber") as String?)
    ?.trim()
    ?.toIntOrNull()
    ?.coerceAtLeast(1)
    ?: 1

val keystorePathEnv: String? = System.getenv("KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val keystorePassEnv: String? = System.getenv("KS_PASS")?.takeIf { it.isNotBlank() }
val keyAliasEnv: String? = System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() }
val keyPassEnv: String? = System.getenv("KEY_PASS")?.takeIf { it.isNotBlank() }
val hasReleaseKeystore: Boolean = keystorePathEnv != null &&
    keystorePassEnv != null &&
    keyAliasEnv != null &&
    keyPassEnv != null &&
    File(keystorePathEnv).exists()

android {
    namespace = "com.pixl.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.pixl.app"
        minSdk = 26
        targetSdk = 34
        versionCode = buildNumberProp
        versionName = "1.0.$buildNumberProp"

        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "COMMIT_SHA", "\"$commitShaProp\"")
        buildConfigField("String", "REPO", "\"$repoNameProp\"")
        buildConfigField("int", "BUILD", "$buildNumberProp")
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = File(keystorePathEnv!!)
                storePassword = keystorePassEnv
                keyAlias = keyAliasEnv
                keyPassword = keyPassEnv
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ""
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
