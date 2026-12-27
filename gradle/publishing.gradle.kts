// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

// Publishes a library module as its `artifact` extra names it, described by `about`.

group = "org.prauga.assistant"

val artifact = extra["artifact"] as String
val about = extra["about"] as String

configure<PublishingExtension> {
    publications {
        register<MavenPublication>("release") {
            artifactId = artifact
            afterEvaluate { from(components["release"]) }
            pom {
                name = artifact
                description = about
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
    repositories {
        maven(layout.buildDirectory.dir("staging")) { name = "staging" }
        providers.gradleProperty("releaseRepo").orNull?.let { maven(it) { name = "release" } }
    }
}

// Keys come only from Gradle properties or ORG_GRADLE_PROJECT_* variables, so none is committed.
// Without one, publishing stays unsigned and centralBundle refuses to run.
val signingKey = providers.gradleProperty("signingInMemoryKey")

configure<SigningExtension> {
    isRequired = false
    if (signingKey.isPresent) {
        useInMemoryPgpKeys(
            providers.gradleProperty("signingInMemoryKeyId").orNull,
            signingKey.get(),
            providers.gradleProperty("signingInMemoryKeyPassword").orNull,
        )
    }
    sign(the<PublishingExtension>().publications["release"])
}

tasks.register<Zip>("centralBundle") {
    group = "publishing"
    description = "Packs the signed release for upload to the Maven Central Portal."
    dependsOn("publishReleasePublicationToStagingRepository")
    val signed = signingKey.isPresent
    doFirst { check(signed) { "centralBundle needs signingInMemoryKey; see docs/releasing.md" } }
    from(layout.buildDirectory.dir("staging")) {
        include("org/prauga/assistant/$artifact/$version/**")
    }
    destinationDirectory = layout.buildDirectory.dir("distributions")
    archiveFileName = "$artifact-$version-bundle.zip"
}
