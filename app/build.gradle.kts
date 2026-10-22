import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.gms.google.services)
}

android {
    namespace = "com.example.miplata"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.miplata"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Clave de Google Maps: se lee de local.properties (MAPS_API_KEY=...),
        // que no se sube a Git. Sin clave la app funciona igual, pero el
        // detalle de un movimiento no dibuja el mapa.
        val local = Properties()
        rootProject.file("local.properties").takeIf { it.exists() }
            ?.inputStream()?.use { local.load(it) }
        manifestPlaceholders["MAPS_API_KEY"] = local.getProperty("MAPS_API_KEY", "")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.firebase.database)
    implementation(libs.firebase.auth)
    implementation(libs.material)
    implementation(libs.play.services.location)
    implementation(libs.play.services.maps)
    implementation(libs.work.runtime)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")
    implementation("com.google.android.material:material:1.12.0")
}