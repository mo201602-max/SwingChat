plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "jp.swingchat"
    compileSdk = 35
    defaultConfig {
        val standalone = providers.gradleProperty("standaloneDiagnostic").isPresent
        applicationId = if (standalone) "jp.swingchat.stable" else "jp.swingchat"
        manifestPlaceholders["appName"] = if (standalone) "SwingChat 安定版" else "SwingChat"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "0.5.1"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
