plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mtlive.iptv"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.as4k.live"
        minSdk = 21
        targetSdk = 34
        // رقم النسخة يعتمد على وقت البناء (دقائق) حتى يكون دائماً أعلى من السابق
        // فينزل كل بناء جديد فوق القديم بدون تعارض، سواء من معاينة أو نشر
        val vcProp = (project.findProperty("appVersionCode") as String?)?.toIntOrNull()
        val vc = vcProp ?: ((System.currentTimeMillis() / 60000L) - 29_400_000L).toInt()
        versionCode = vc
        versionName = (project.findProperty("appVersionName") as String?) ?: "4K.$vc"
    }

    signingConfigs {
        create("stable") {
            storeFile = file("mtlive.jks")
            storePassword = "mtlive123"
            keyAlias = "mtlive"
            keyPassword = "mtlive123"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("stable")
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.cardview:cardview:1.0.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // Networking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")

    // Image loading
    implementation("io.coil-kt:coil:2.5.0")

    // QR + خادم إقران محلي (تسجيل دخول عبر الموبايل)
    implementation("com.google.zxing:core:3.5.3")
    implementation("org.nanohttpd:nanohttpd:2.3.1")

    // Media3 / ExoPlayer
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.3.1")
}
