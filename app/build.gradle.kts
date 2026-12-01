import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val keyStrokeProperties = Properties().apply {
    val file = rootProject.file("keystroke.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "dev.cloudholic.ieumgeul"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "dev.cloudholic.ieumgeul"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (!keyStrokeProperties.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keyStrokeProperties.getProperty("storeFile"))
                storePassword = keyStrokeProperties.getProperty("storePassword")
                keyAlias = keyStrokeProperties.getProperty("keyAlias")
                keyPassword = keyStrokeProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = true
            }
        }
    }

    buildFeatures {
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":core-hangul"))
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
}