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
    alias(libs.plugins.spotless)
}

val generated =
    listOf("**/build/**", ".gradle/**", ".kotlin/**", ".claude/**", ".idea/**", "*/dependencies/**")

fun sources(vararg patterns: String, excluded: List<String> = generated) =
    fileTree(rootDir) {
        include(*patterns)
        exclude(excluded)
    }

spotless {
    kotlin {
        target(sources("**/*.kt"))
        ktfmt().kotlinlangStyle()
    }
    kotlinGradle {
        target(sources("**/*.gradle.kts"))
        ktfmt().kotlinlangStyle()
    }
    format("text") {
        target(
            sources(
                "**/*.md",
                "**/*.xml",
                "**/*.yml",
                "**/*.yaml",
                "**/*.toml",
                "**/*.txt",
                "**/*.properties",
                "**/*.pro",
                "**/*.bp",
                "**/.gitignore",
                excluded = generated + ".git/**",
            ),
        )
        trimTrailingWhitespace()
        endWithNewline()
    }
}
