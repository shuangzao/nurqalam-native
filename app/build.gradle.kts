plugins { alias(libs.plugins.android.application); alias(libs.plugins.kotlin.android) }
android {
    namespace = "my.id.nurqalam.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "my.id.nurqalam.app"
        minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0.0"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }
    buildTypes { release { signingConfig = signingConfigs.getByName("debug"); isMinifyEnabled = true; isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = true; buildConfig = true }
    splits { abi { isEnable = false } }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    implementation(libs.androidx.core.ktx); implementation(libs.androidx.appcompat); implementation(libs.material)
    implementation(libs.androidx.fragment.ktx); implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx); implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
