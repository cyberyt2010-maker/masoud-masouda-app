plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"
}

android {
    namespace = "com.masoudmasouda.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.masoudmasouda.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.6"
    }

    // توقيع ثابت: التحديثات تثبت فوق القديمة بلا حذف الحزمة المنزلة
    signingConfigs {
        create("masoud") {
            val ks = System.getenv("MASOUD_KEYSTORE_PATH")
            if (!ks.isNullOrBlank()) {
                storeFile = file(ks)
                storePassword = System.getenv("MASOUD_KEYSTORE_PASS")
                keyAlias = "masoud"
                keyPassword = System.getenv("MASOUD_KEYSTORE_PASS")
            }
        }
    }
    buildTypes {
        debug {
            if (!System.getenv("MASOUD_KEYSTORE_PATH").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("masoud")
            }
        }
        release {
            if (!System.getenv("MASOUD_KEYSTORE_PATH").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("masoud")
            }
        }
    }

    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
}
