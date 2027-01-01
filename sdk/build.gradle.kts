// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

import kotlinx.validation.KotlinApiBuildTask
import kotlinx.validation.KotlinApiCompareTask
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.detekt)
    `maven-publish`
    signing
    id("org.jetbrains.kotlinx.binary-compatibility-validator")
}

extra["artifact"] = "assistant-sdk"

extra["about"] =
    "Lets Android apps share context, vocabulary, actions and signals with the Veya on-device " +
        "assistant over a binder protocol."

android {
    namespace = "org.prauga.assistant.sdk"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        minSdk = 23
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { aidl = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    publishing {
        singleVariant("release") {
            withSourcesJar()
            withJavadocJar()
        }
    }
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    add("bcv-rt-jvm-cp", libs.kotlin.metadata.jvm)
}

// The validator does not see AGP's built-in Kotlin, so its tasks are wired to the release classes
// here. AIDL classes are left out: ProtocolCompatTest pins them, and their generated shape changes
// with build tools.
val apiBuild =
    tasks.register<KotlinApiBuildTask>("apiBuild") {
        inputClassesDirs.from(
            tasks.named<KotlinCompile>("compileReleaseKotlin").flatMap { it.destinationDirectory }
        )
        runtimeClasspath.from(configurations.named("bcv-rt-jvm-cp-resolver"))
        outputApiFile.set(layout.buildDirectory.file("api/sdk.api"))
        doLast {
            val file = outputApiFile.get().asFile
            file.writeText(file.readText().trimEnd() + "\n")
        }
    }

tasks.register<Sync>("apiDump") {
    group = "verification"
    description = "Records the public API in api/sdk.api."
    from(apiBuild.flatMap { it.outputApiFile })
    into(layout.projectDirectory.dir("api"))
}

val apiCheck =
    tasks.register<KotlinApiCompareTask>("apiCheck") {
        group = "verification"
        description = "Fails if the public API differs from api/sdk.api."
        projectApiFile.set(layout.projectDirectory.file("api/sdk.api"))
        generatedApiFile.set(apiBuild.flatMap { it.outputApiFile })
        mustRunAfter("apiDump")
    }

tasks.named("check") { dependsOn(apiCheck) }

apply(from = rootProject.file("gradle/publishing.gradle.kts"))
