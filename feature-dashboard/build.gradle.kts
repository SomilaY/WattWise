plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)   // turns on Compose for this module
    alias(libs.plugins.ksp)              // needed by Hilt's code generator
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.wattwise.feature.dashboard"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
}

dependencies {
    // A feature may use domain and design-system. It must NEVER use another feature.
    implementation(project(":domain"))
    implementation(project(":design-system"))

    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.coroutines.android)
}