plugins {
    id("com.android.application")
}

android {
    namespace = "com.wdbj.notes"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.wdbj.notes"
        minSdk = 21
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += "mode"
    productFlavors {
        create("web") {
            dimension = "mode"
            applicationIdSuffix = ".web"
            resValue("string", "app_name", "wdbj-网页")
            buildConfigField("String", "APP_MODE", "\"web\"")
        }
        create("sync") {
            dimension = "mode"
            applicationIdSuffix = ".sync"
            resValue("string", "app_name", "wdbj-直连")
            buildConfigField("String", "APP_MODE", "\"sync\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
