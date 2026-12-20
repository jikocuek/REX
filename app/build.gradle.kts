plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.zr.recorder"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.zr.recorder"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    val jks = rootProject.file("zr.jks")
    signingConfigs {
        create("zr") {
            if (jks.exists()) {
                storeFile = jks
                storePassword = "zrzrzr"
                keyAlias = "zr"
                keyPassword = "zrzrzr"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (jks.exists()) signingConfigs.getByName("zr")
                            else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
}
