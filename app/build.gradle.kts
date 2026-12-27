plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.ustaad.app"
    compileSdk = 36

    // Keep the checked-in resources available (manifest themes, launcher icon,
    // and app artwork), while allowing optimized generated resources to overlay
    // them when that preprocessing output exists.
    sourceSets.getByName("main").res.setSrcDirs(
        listOf(
            "src/main/res",
            layout.buildDirectory.dir("generated/ustaadOptimizedRes")
        )
    )

    defaultConfig {
        applicationId = "com.ustaad.app.v2"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "2.0.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures { compose = true }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric downloads its Android SDK jars at test runtime. Use the
        // canonical Maven Central endpoint instead of repo1, which is blocked
        // by some CI network routes and causes every Robolectric test to fail
        // before the test code is executed.
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
}


kapt {
    correctErrorTypes = true
}
