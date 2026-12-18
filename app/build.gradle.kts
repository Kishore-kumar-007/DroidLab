plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    id("org.jetbrains.kotlin.kapt")
}
android {
    namespace = "com.nammagamingtamil.droidlab"
    compileSdk = 34
    ndkVersion = "27.1.12297006"
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.30.5"
        }
    }
    defaultConfig {
        applicationId = "com.nammagamingtamil.droidlab"
        externalNativeBuild {
            cmake { targets += "filelabarchive" }
        }
        minSdk = 29
        targetSdk = 34
        versionCode = 17
        testInstrumentationRunner = "com.nammagamingtamil.droidlab.feature.filelab.ArchiveVerification"
        versionName = "0.8.3-alpha"
    }
    buildTypes {
        release {
            isDebuggable = false
            isJniDebuggable = false
            // Private compatibility candidate only. Default release output is unsigned.
            if (providers.gradleProperty("droidlabTransitionalSigning").orNull == "true") {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = libs.versions.compiler.get() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
kapt { arguments { arg("room.schemaLocation", "$projectDir/schemas") } }

dependencies {
    implementation(libs.room.runtime)
    kapt(libs.room.compiler)
    implementation(platform(libs.compose.bom))
    implementation(libs.material)
    implementation(libs.icons)
    implementation(libs.activity)
    implementation(libs.lifecycle)
    implementation(libs.viewmodel)
    implementation(libs.datastore)
    implementation(libs.gson)
    testImplementation(libs.junit)
    testImplementation(libs.sqlite.jdbc)
}
