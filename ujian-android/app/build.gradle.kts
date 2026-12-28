plugins {
    id("com.android.application")
}
android {
    namespace = "dev.wap.ujian"
    compileSdk = 35
    defaultConfig {
        applicationId = "dev.wap.ujian"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "ujian-1"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { testImplementation("junit:junit:4.13.2") }
