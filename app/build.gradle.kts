import java.util.Properties

plugins { id("com.android.application") }

// Schluessel fuer Veroeffentlichungen, liegt nur beim Herausgeber. Ohne ihn entsteht ein Testbau mit dem Debug-Schluessel.
val signing = File(System.getProperty("user.home"), ".wandpanel/signatur.properties").takeIf { it.exists() }
    ?.let { f -> Properties().apply { f.inputStream().use(::load) } }

val panelVersion = rootProject.file("VERSION").readText().trim()

android {
    namespace = "de.lippert.wandpanel"
    compileSdk = 36
    defaultConfig {
        applicationId = "de.lippert.wandpanel"
        minSdk = 27
        targetSdk = 27 // Rahmen laeuft mit Android 8.1; kein Play Store
        versionCode = panelVersion.split(".").fold(0) { a, t -> a * 100 + t.toInt() } // 4.0.0 -> 40000
        versionName = panelVersion
    }
    signingConfigs {
        if (signing != null) create("panel") {
            storeFile = file(signing.getProperty("datei"))
            storePassword = signing.getProperty("passwort")
            keyAlias = signing.getProperty("name")
            keyPassword = signing.getProperty("passwort")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName(if (signing != null) "panel" else "debug")
        }
    }
    lint { disable += "ExpiredTargetSdkVersion" }
}

dependencies { testImplementation("junit:junit:4.13.2") }
