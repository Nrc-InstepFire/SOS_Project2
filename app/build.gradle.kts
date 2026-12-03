plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.sos_project2"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.sos_project2"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-location:21.0.1")
    // RxAndroid 라이브러리 추가 (AndroidSchedulers를 사용하기 위함)
    implementation("io.reactivex.rxjava2:rxandroid:2.1.1")
    // ESP32-C3와 블루투스 통신을 쉽게 도와주는 라이브러리
    implementation("com.polidea.rxandroidble2:rxandroidble:1.18.1")
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
}