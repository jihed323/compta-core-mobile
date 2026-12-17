plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.jihed.comptacore"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jihed.comptacore"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    // Firebase : la BoM fixe des versions compatibles entre elles pour toutes les bibliothèques Firebase
    implementation(platform("com.google.firebase:firebase-bom:34.17.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    // Cloud Storage exige le plan Blaze (voir Constants.STORAGE_ENABLED) ; la dépendance reste présente pour activer l'option sans rien changer d'autre
    implementation("com.google.firebase:firebase-storage")

    // Interface
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity:1.9.3")
    implementation("androidx.fragment:fragment:1.8.5")
    implementation("androidx.core:core:1.15.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.2.0")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("com.google.android.material:material:1.12.0")

    // Graphiques du tableau de bord (JitPack)
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")

    // Extension E1 (scan de facture) : reconnaissance de texte ML Kit, à activer plus tard
    // implementation("com.google.mlkit:text-recognition:16.0.1")
}
