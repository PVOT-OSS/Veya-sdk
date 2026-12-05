// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

plugins { alias(libs.plugins.android.application) }

android {
    namespace = "org.prauga.assistant.sample"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "org.prauga.assistant.sample"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        // The SHA-256 of Veya's signing certificate, so the SDK answers it: -PveyaSignerSha256=...
        resValue(
            "string",
            "veya_signer_sha256",
            providers.gradleProperty("veyaSignerSha256").orElse("").get(),
        )
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { resValues = true }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies { implementation(project(":sdk")) }
