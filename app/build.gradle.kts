plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.kingdomwars.ultimate"
    compileSdk = 35
    defaultConfig { applicationId = "com.kingdomwars.ultimate"; minSdk = 23; targetSdk = 35; versionCode = 1; versionName = "1.0" }
}
