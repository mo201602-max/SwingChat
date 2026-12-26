plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "jp.swingchat"
    compileSdk = 35
    defaultConfig {
        val standalone = providers.gradleProperty("standaloneDiagnostic").isPresent
        applicationId = if (standalone) "jp.swingchat.oneway" else "jp.swingchat"
        manifestPlaceholders["appName"] = if (standalone) "SwingChat OneWay" else "SwingChat"
        minSdk = 26
        targetSdk = 35
        versionCode = 12
        versionName = "0.7.3"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
