import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Kunci tetap di luar projek. Tanpa kunci yang sama, phone tolak update dan data hilang bila uninstall.
val folderKunci = File(System.getProperty("user.home"), ".wap-kunci")
val kataKunci = File(folderKunci, "kunci.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use(::load) }.getProperty("kata") }

android {
    namespace = "dev.wap"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.wap" // nama lama kekal: kalau ditukar, phone anggap app lain dan data tak ikut
        minSdk = 29
        targetSdk = 36
        versionCode = 11
        versionName = "0.9"
    }
    signingConfigs {
        create("tetap") {
            storeFile = File(folderKunci, "wap.jks"); storePassword = kataKunci; keyAlias = "wap"; keyPassword = kataKunci
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs["tetap"]; isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "simpan.pro") }
        debug { applicationIdSuffix = ".debug" }
    }
    buildFeatures { compose = true }
    // mampatkan semua dalam APK, supaya ia bawah had 30 MB untuk dihantar ke phone
    packaging { jniLibs { useLegacyPackaging = true }; dex { useLegacyPackaging = true } }
    // satu APK setiap jenis pemproses: arm64 untuk phone, x86_64 untuk emulator
    splits { abi { isEnable = true; reset(); include("arm64-v8a", "x86_64"); isUniversalApk = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}

ksp { arg("room.schemaLocation", "$projectDir/skema") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.12.2")
    implementation("androidx.room:room-runtime:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    implementation(files("libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar")) // enjin transcript offline, dari GitHub k2-fsa/sherpa-onnx
    testImplementation("org.json:json:20250517") // dalam phone org.json datang dari Android
    testImplementation("junit:junit:4.13.2")
}

// kedua-duanya tulis fail skema yang sama, jadi jangan jalan serentak
tasks.matching { it.name == "kspReleaseKotlin" }.configureEach { mustRunAfter("kspDebugKotlin") }
