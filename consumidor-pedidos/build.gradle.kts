// Consumidores de prueba del Content Provider de pedidos (Fase 6). No es una aplicación comercial:
// no tiene interfaz y solo contiene pruebas instrumentadas que se ejecutan con la identidad (UID y
// permisos) de cada variante.
// - autorizado: solicita LEER_PEDIDOS; firmado con la clave de depuración, como VeterinariaApp debug.
// - sinPermiso: no lo solicita.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "cl.duoc.veterinariaapp.consumidor"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.duoc.veterinariaapp.consumidor"
        minSdk = 23
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "acceso"
    productFlavors {
        create("autorizado") {
            dimension = "acceso"
            applicationIdSuffix = ".autorizado"
            buildConfigField("boolean", "AUTORIZADO", "true")
        }
        create("sinPermiso") {
            dimension = "acceso"
            applicationIdSuffix = ".sinpermiso"
            buildConfigField("boolean", "AUTORIZADO", "false")
        }
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
