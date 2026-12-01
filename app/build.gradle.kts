plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.groupe7app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.groupe7app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = file("keystore/teqgastos.jks")
            storePassword = "C0ntr4s3n4"
            keyAlias = "teqgastos"
            keyPassword = "C0ntr4s3n4"
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true      // reporte de cobertura de las pruebas unitarias
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = false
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
    testOptions {
        unitTests.isReturnDefaultValues = true // si algo de Android se cuela en una prueba, no la bota
    }
}

dependencies {
    // Tus dependencias originales
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // --- NUEVAS DEPENDENCIAS PARA EL TÉCNICO ---

    // ViewModel y navegación en Compose
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit)          // cliente HTTP
    implementation(libs.retrofit.gson)     // JSON ↔ data class
    implementation(libs.okhttp.logging)    // ver las peticiones en Logcat

    // Íconos extendidos
    implementation("androidx.compose.material:material-icons-extended:1.6.8")

    // Room Database (usando KSP)
// Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.coil.compose)              // mostrar la foto
    implementation(libs.play.services.location)    // GPS
    // Corrutinas
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    // --- FIN NUEVAS DEPENDENCIAS ---

    // Pruebas unitarias: JUnit + MockK (objetos simulados) + corrutinas de prueba
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}