plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.wattwise.domain"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 26
    }
}

dependencies {
    implementation(libs.coroutines.android)
    testImplementation(libs.junit)
}
