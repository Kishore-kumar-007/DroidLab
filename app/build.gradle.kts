plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    id("org.jetbrains.kotlin.kapt")
}
android {
    namespace = "com.nammagamingtamil.droidlab"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.nammagamingtamil.droidlab"
        minSdk = 29
        targetSdk = 34
        versionCode = 3
        versionName = "0.3.0-alpha"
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
    testImplementation(libs.junit)
}
