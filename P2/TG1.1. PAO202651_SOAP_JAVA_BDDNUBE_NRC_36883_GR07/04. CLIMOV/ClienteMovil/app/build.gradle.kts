plugins {
    id("com.android.application")
}

android {
    namespace = "ec.edu.monster.eurekabank.movil"
    compileSdk = 34

    defaultConfig {
        applicationId = "ec.edu.monster.eurekabank.movil"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // Sirve la interfaz del mashup desde https://appassets.androidplatform.net (sitio seguro: camara y ubicacion)
    implementation("androidx.webkit:webkit:1.12.1")
    testImplementation("junit:junit:4.13.2")
    // org.json de verdad para las pruebas en la JVM (en Android ya viene incluido)
    testImplementation("org.json:json:20240303")
}
