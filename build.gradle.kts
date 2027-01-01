// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.DetektExtension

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
    alias(libs.plugins.detekt) apply false
}

subprojects {
    plugins.withId("dev.detekt") {
        val projectDir = layout.projectDirectory
        extensions.configure<DetektExtension> {
            config.setFrom(rootProject.file("config/detekt/detekt.yml"))
            baseline.set(projectDir.file("detekt-baseline.xml"))
            buildUponDefaultConfig.set(true)
            parallel.set(true)
        }
        tasks.withType<Detekt>().configureEach {
            jvmTarget.set("21")
            reports {
                checkstyle.required.set(false)
                html.required.set(true)
                sarif.required.set(true)
                markdown.required.set(false)
            }
        }
    }
}
