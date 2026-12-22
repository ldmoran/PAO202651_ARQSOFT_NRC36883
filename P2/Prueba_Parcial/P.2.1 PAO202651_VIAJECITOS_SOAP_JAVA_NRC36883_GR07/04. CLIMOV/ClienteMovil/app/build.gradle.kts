plugins { id("com.android.application") }

android {
    namespace = "ec.edu.monster.viajecitos"
    compileSdk = 34
    defaultConfig {
        applicationId = "ec.edu.monster.viajecitos.soapjava"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "1.4"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.12.1")
}
