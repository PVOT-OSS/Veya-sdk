// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    `maven-publish`
    signing
}

extra["artifact"] = "assistant-sdk-testing"

extra["about"] = "A stand-in for Veya, to test what an app offers through the Veya assistant SDK."

android {
    namespace = "org.prauga.assistant.sdk.testing"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig { minSdk = 23 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    publishing {
        singleVariant("release") {
            withSourcesJar()
            withJavadocJar()
        }
    }
}

kotlin { explicitApi() }

dependencies {
    api(project(":sdk"))
    testImplementation(libs.junit)
}

apply(from = rootProject.file("gradle/publishing.gradle.kts"))
