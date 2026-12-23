plugins { id("com.android.application"); kotlin("plugin.compose") }
android {
    namespace = "game.next.app"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig { applicationId = "game.next.app"; minSdk = 26; targetSdk = 36; versionCode = 21; versionName = "0.12.1" }
    // The far rooms stay shut until the build is told where they are.
    defaultConfig { for (n in listOf("CLOUD_KEY", "CLOUD_DB")) buildConfigField("String", n, "\"" + System.getenv(n).orEmpty() + "\"") }
    // Test key only, kept in the repository secrets. The store key will never be here.
    val key = System.getenv("TEST_KEY_FILE")?.takeIf { it.isNotBlank() }
    if (key != null) signingConfigs.create("test") { storeFile = file(key); storePassword = System.getenv("TEST_KEY_PASS"); keyAlias = "test"; keyPassword = System.getenv("TEST_KEY_PASS"); storeType = "PKCS12" }
    buildTypes {
        release { signingConfig = signingConfigs.findByName("test"); isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
}
dependencies {
    implementation(project(":puzzle-engine"))
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
}
