import java.util.Properties

// Kalıcı imza anahtarı (proje klasöründeki "imza" klasörü). Kaybetme, paylaşma!
val signProps = Properties().apply {
    val f = rootProject.file("imza/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.myapplication"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.matkampus.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 40
        versionName = "3.3.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // İmza klasörü yoksa (örneğin depoyu GitHub'dan indiren biri) Android Studio'nun kendi anahtarı kullanılır
    val hasSigning = signProps.getProperty("storeFile") != null

    signingConfigs {
        if (hasSigning) create("matkampus") {
            storeFile = file(signProps.getProperty("storeFile"))
            storePassword = signProps.getProperty("storePassword")
            keyAlias = signProps.getProperty("keyAlias")
            keyPassword = signProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Telefona Run ile yüklenen sürüm de akıcı çalışsın ve paylaşılabilir imzayla imzalansın
            isDebuggable = false
            if (hasSigning) signingConfig = signingConfigs.getByName("matkampus")
        }
        release {
            if (hasSigning) signingConfig = signingConfigs.getByName("matkampus")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}