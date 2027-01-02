import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.wallosapp.android"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.wallosapp.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 15
        versionName = "1.2.11-solo-zh"
    }

    // Release signing. Without a key the release build is left unsigned.
    // 1. CI (GitHub Releases): WALLOS_KEYSTORE (a file path), WALLOS_KEYSTORE_PASSWORD,
    //    WALLOS_KEY_ALIAS and WALLOS_KEY_PASSWORD, from the repository's secrets.
    // 2. Locally: the Google Play upload key in .cache/release, outside git.
    val upload = rootProject.file(".cache/release/upload.properties")
    val ciKeystore = System.getenv("WALLOS_KEYSTORE")
    if (ciKeystore != null) {
        signingConfigs.create("release") {
            storeFile = file(ciKeystore)
            storePassword = System.getenv("WALLOS_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("WALLOS_KEY_ALIAS")
            keyPassword = System.getenv("WALLOS_KEY_PASSWORD")
        }
    } else if (upload.exists()) {
        val keys = Properties().apply { upload.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = rootProject.file(".cache/release/" + keys.getProperty("file"))
            storePassword = keys.getProperty("password")
            keyAlias = keys.getProperty("alias")
            keyPassword = keys.getProperty("password")
        }
    }

    buildTypes {
        debug { applicationIdSuffix = ".previewfix" }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions { unitTests.isIncludeAndroidResources = true }

    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.16.1")
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.core.splashscreen)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.coil.svg)
    implementation(libs.work.runtime)
    implementation(libs.androidx.browser)
}

// Each native graphics configuration runs in its own Robolectric process.
tasks.withType<Test>().configureEach { forkEvery = 1 }
