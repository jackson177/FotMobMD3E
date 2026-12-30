plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.flux.fotmob.md3e"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.flux.fotmob.md3e"
        minSdk = 31
        targetSdk = 35
        versionCode = 10
        versionName = "1.6.4"
    }

    signingConfigs {
        create("stable") {
            val ks = file("signing.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "fotmobmd3e"
                keyAlias = "fotmobmd3e"
                keyPassword = "fotmobmd3e"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val stable = signingConfigs.getByName("stable")
            signingConfig = if (file("signing.jks").exists()) stable else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    compileOnly("de.robv.android.xposed:api:82")
}
