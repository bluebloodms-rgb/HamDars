plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
}

// Export Room schemas for future migrations.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}


android {
    namespace = "com.hamdars.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hamdars.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // MediaPipe ships 4 ABIs (~108 MB); the test device — and every phone
        // this app targets — is arm64. One ABI keeps the APK lean and keeps
        // unaligned 32-bit .so files out of the 16KB-page-size scan.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            // Signed with the debug key so perf builds can be installed on the
            // test device (§13.1a). Not for distribution.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        // BuildConfig.DEBUG guards the D3 design gallery (debug-only route).
        buildConfig = true
    }
    // lintVital requires downloading lint-gradle, unavailable in offline builds;
    // full lint runs are done separately when online.
    lint {
        checkReleaseBuilds = false
    }
    // MigrationTestHelper reads the exported schemas (B5). The model-bench
    // fixtures live in test-evidence/fixtures (single checked-in copy).
    sourceSets {
        getByName("androidTest").assets.srcDirs("$projectDir/schemas", "$projectDir/../test-evidence/fixtures")
    }
    composeOptions {
        // Compose compiler matched to Kotlin 1.9.22.
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.02.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Core / lifecycle / activity
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.50")
    ksp("com.google.dagger:hilt-android-compiler:2.50")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // JSON for backup/export (M6)
    implementation("com.google.code.gson:gson:2.10.1")

    // Encrypted API-key storage (AI phase): Keystore-backed SharedPreferences.
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // On-device LLM inference (AI phase 4; 0.10.35 = first 16KB-aligned build,
    // the 0.10.20 .so triggered the Android 16KB-compat system warning).
    implementation("com.google.mediapipe:tasks-genai:0.10.35")

    // NOTE: WorkManager is intentionally NOT used. All scheduling goes through
    // AlarmManager + broadcast receivers (ReminderScheduler / BootReceiver), which keeps
    // the app fully offline: work-runtime would merge ACCESS_NETWORK_STATE into the
    // manifest and add an androidx.startup InitializationProvider on every cold start.

    // Tests
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // Migration guards (B5): runs on device via connectedDebugAndroidTest.
    androidTestImplementation("androidx.room:room-testing:2.6.1")
}
