// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
}

group = "org.prauga.assistant"

version = "0.4.0"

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
    publishing { singleVariant("release") { withSourcesJar() } }
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = project.group.toString()
            artifactId = "assistant-sdk"
            version = project.version.toString()
            afterEvaluate { from(components["release"]) }
            pom {
                name = "Veya assistant SDK"
                description =
                    "Lets Android apps share context, vocabulary and actions with the Veya " +
                        "on-device assistant over a binder protocol."
                url = "https://github.com/PVOT-OSS/Veya-sdk"
                licenses {
                    license {
                        name = "Apache-2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                        distribution = "repo"
                    }
                }
                developers {
                    developer {
                        id = "danascape"
                        name = "Saalim Quadri"
                        email = "danascape@gmail.com"
                    }
                }
                scm {
                    url = "https://github.com/PVOT-OSS/Veya-sdk"
                    connection = "scm:git:https://github.com/PVOT-OSS/Veya-sdk.git"
                    developerConnection = "scm:git:ssh://git@github.com/PVOT-OSS/Veya-sdk.git"
                }
            }
        }
    }
}
