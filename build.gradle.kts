// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

buildscript {
    // Pins the Kotlin that AGP's built-in Kotlin support compiles with to the one Veya uses.
    dependencies {
        classpath(libs.kotlin.gradlePlugin)
        classpath(libs.binaryCompatibilityValidator.gradlePlugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
}
