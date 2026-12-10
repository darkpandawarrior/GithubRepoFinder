plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.pandalai.githubrepofinder.android"
    compileSdk {
        version =
            release(
                libs.versions.android.compileSdk
                    .get()
                    .toInt(),
            ) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.pandalai.githubrepofinder.android"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        versionCode = 1
        versionName = "1.0.0"
    }
}

dependencies {
    implementation(project(":cmp-shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation("com.siddharth.kmp:secure-store:1.0.0")
    implementation("com.siddharth.kmp:biometric:1.0.0")
    implementation(compose.material3)
}
