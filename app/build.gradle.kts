plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.elt7.pingestavel"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.elt7.pingestavel"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.0.2"
        resourceConfigurations += listOf("pt", "en")
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("PING_ESTAVEL_STORE_FILE")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = System.getenv("PING_ESTAVEL_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("PING_ESTAVEL_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("PING_ESTAVEL_KEY_PASSWORD") ?: ""
                storeType = if (storePath.endsWith(".p12") || storePath.endsWith(".pkcs12")) {
                    "PKCS12"
                } else {
                    "JKS"
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            val releaseStore = signingConfigs.getByName("release").storeFile
            signingConfig = if (releaseStore != null && releaseStore.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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
        viewBinding = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/*.kotlin_module",
                "kotlin/**",
                "DebugProbesKt.bin",
            )
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    testImplementation("junit:junit:4.13.2")
}
