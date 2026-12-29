plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.android); alias(libs.plugins.ksp); alias(libs.plugins.hilt) }

// Signing rilis TETAP dari GitHub Actions secret (jangan debug key:
// tiap runner CI bikin debug key baru -> update bentrok tanda tangan).
val releaseKeystore = System.getenv("NURQALAM_KEYSTORE_PATH")
android {
    namespace = "my.id.nurqalam.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "my.id.nurqalam.app"
        minSdk = 26; targetSdk = 35; versionCode = 47; versionName = "2.6.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }
    signingConfigs {
        if (!releaseKeystore.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("NURQALAM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NURQALAM_KEY_ALIAS")
                keyPassword = System.getenv("NURQALAM_KEY_PASSWORD")
            }
        }
    }
    buildTypes { release {
        signingConfig = if (!releaseKeystore.isNullOrBlank()) signingConfigs.getByName("release")
            else signingConfigs.getByName("debug")
        isMinifyEnabled = true; isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = true; buildConfig = true }
    testOptions { unitTests { isIncludeAndroidResources = true
        all { it.testLogging { showStandardStreams = true } } } }
    splits { abi { isEnable = false } }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    implementation(libs.androidx.core.ktx); implementation(libs.androidx.appcompat); implementation(libs.material)
    implementation(libs.androidx.fragment.ktx); implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx); implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android); ksp(libs.hilt.compiler)
    implementation(libs.room.runtime); implementation(libs.room.ktx); ksp(libs.room.compiler)
    implementation(libs.work.runtime.ktx); implementation(libs.datastore.preferences)
    implementation(libs.retrofit); implementation(libs.retrofit.gson); implementation(libs.coil)
    implementation(libs.okhttp)
    implementation(libs.androidx.media)
    implementation(libs.sentry.android.core)
    implementation(libs.clarity)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
