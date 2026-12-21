import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.PathSensitivity

plugins {
    `java-library`
    `maven-publish`
}

dependencies {
    api("gg.grounds:library-gui:1.0.1-stage.20261221.1")
    api("gg.grounds:scene-format:0.1.0")

    testImplementation(kotlin("test"))
    testImplementation(gradleTestKit())
}

java { withSourcesJar() }

val generatedNpcSources = layout.buildDirectory.dir("generated/sources/npc/kotlin")
val syncNpcSources by
    tasks.registering(Sync::class) {
        dependsOn(rootProject.tasks.named("compileNpcModels"))
        from(rootProject.layout.buildDirectory.dir("generated/npc-models/catalog-kotlin"))
        into(generatedNpcSources)
    }

val generatedCatalogSources = layout.buildDirectory.dir("generated/sources/catalog/kotlin")
val generatedCatalogResources = layout.buildDirectory.dir("generated/resources/catalog")

val generateCatalogBuildInfo by
    tasks.registering(Copy::class) {
        inputs.property("catalogVersion", provider { rootProject.version.toString() })
        from(rootProject.layout.projectDirectory.file("version.txt"))
        into(generatedCatalogSources.map { it.dir("gg/grounds/resourcepacks/catalog") })
        rename { "CatalogBuildInfo.kt" }
        filter { "// Catalog version: ${rootProject.version}" }
    }

val generateCatalogVersionResource by
    tasks.registering(Copy::class) {
        inputs.property("catalogVersion", provider { rootProject.version.toString() })
        from(rootProject.layout.projectDirectory.file("version.txt"))
        into(generatedCatalogResources.map { it.dir("gg/grounds/resourcepacks/catalog") })
        rename { "catalog-version.txt" }
        filter { rootProject.version.toString() }
    }

kotlin {
    sourceSets.named("main") {
        kotlin.srcDir(generatedCatalogSources)
        kotlin.srcDir(generatedNpcSources)
    }
}

sourceSets.named("main") { resources.srcDir(generatedCatalogResources) }

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    dependsOn(syncNpcSources)
    dependsOn(generateCatalogBuildInfo)
    dependsOn(generateCatalogVersionResource)
}

tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
    dependsOn(syncNpcSources)
    dependsOn(generateCatalogBuildInfo)
    dependsOn(generateCatalogVersionResource)
    from(rootProject.layout.projectDirectory.file("LICENSES/Apache-2.0.txt")) {
        into("META-INF")
        rename { "LICENSE" }
    }
}

tasks.withType<org.gradle.language.jvm.tasks.ProcessResources>().configureEach {
    dependsOn(rootProject.tasks.named("compileNpcModels"))
    dependsOn(generateCatalogVersionResource)
}

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    val repositoryImages =
        rootProject.fileTree(rootProject.projectDir) {
            include(
                "**/*.png",
                "**/*.jpg",
                "**/*.jpeg",
                "**/*.gif",
                "**/*.webp",
                "**/*.tga",
                "**/*.bmp",
            )
            exclude(
                ".git/**",
                ".gradle/**",
                ".idea/**",
                ".worktrees/**",
                ".superpowers/**",
                ".cursor/**",
                "node_modules/**",
                "**/build/**",
            )
        }
    inputs
        .files(repositoryImages)
        .withPropertyName("repositoryArtworkInventory")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(rootProject.file("art/platform"))
        .withPropertyName("platformArtworkContracts")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(rootProject.file("art/content"))
        .withPropertyName("contentArtworkContracts")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(
            rootProject.file(
                "resourcepacks-product/src/main/resources/gg/grounds/resourcepacks/product/queue-source"
            )
        )
        .withPropertyName("queueFontSourceContracts")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(
            rootProject.file(
                "resourcepacks-dialogue-runtime/src/main/resources/grounds-dialogue/theme"
            )
        )
        .withPropertyName("dialogueThemeArtwork")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootProject.file("README.md")).withPropertyName("repositoryLicenseNotice")
    inputs
        .file(rootProject.file("resourcepacks-product/LICENSE"))
        .withPropertyName("productLicenseNotice")
    inputs
        .file(
            rootProject.file(
                "resourcepacks-product/src/main/resources/gg/grounds/resourcepacks/product/menu-pack/assets/grounds/licenses/vanilla-settings-texture-provenance.json"
            )
        )
        .withPropertyName("nativeTextureProvenance")
    val approvedExampleArtwork = rootProject.file("../library-gui/examples/theme-demo/art")
    inputs
        .files(
            provider {
                if (approvedExampleArtwork.isDirectory) approvedExampleArtwork
                else emptyList<File>()
            }
        )
        .withPropertyName("approvedExampleArtworkSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    dependsOn(tasks.named("jar"))
    systemProperty("catalog.version", rootProject.version.toString())
    doFirst {
        systemProperty(
            "catalog.jar",
            tasks.named<org.gradle.jvm.tasks.Jar>("jar").get().archiveFile.get().asFile.absolutePath,
        )
    }
}

val forbiddenRuntimeCoordinateFragments =
    listOf(
        "paper",
        "bukkit",
        "minestom",
        "velocity",
        "config",
        "portal",
        "testkit",
        "test-support",
        "junit",
        "kotest",
        "resource-pack-builder",
    )

tasks.register("verifyCatalogRuntimeClasspath") {
    group = "verification"
    description =
        "Rejects server, configuration, portal, test, and product dependencies from the catalog runtime graph."
    doLast {
        val forbiddenCoordinates =
            configurations.runtimeClasspath
                .get()
                .incoming
                .resolutionResult
                .allComponents
                .mapNotNull { it.moduleVersion }
                .map { "${it.group}:${it.name}:${it.version}" }
                .filter { coordinate ->
                    val normalizedCoordinate = coordinate.lowercase()
                    forbiddenRuntimeCoordinateFragments.any(normalizedCoordinate::contains)
                }

        check(forbiddenCoordinates.isEmpty()) {
            "Forbidden catalog runtime components: ${forbiddenCoordinates.sorted().joinToString()}."
        }
    }
}

tasks.named("check") { dependsOn("verifyCatalogRuntimeClasspath") }

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "resourcepacks-catalog"
            pom {
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                        distribution.set("repo")
                    }
                }
            }
        }
    }
    repositories {
        maven {
            name = "ReleaseStaging"
            url = layout.buildDirectory.dir("release-maven-staging").get().asFile.toURI()
        }
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/groundsgg/resourcepacks")
            credentials {
                username =
                    providers.gradleProperty("github.user").orNull
                        ?: System.getenv("GITHUB_ACTOR")
                        ?: ""
                password =
                    providers.gradleProperty("github.token").orNull
                        ?: System.getenv("GITHUB_TOKEN")
                        ?: ""
            }
        }
    }
}

val stageExactMavenPublication by
    tasks.registering {
        group = "publishing"
        description =
            "Stages exactly the four immutable Maven publication files for the decision gate."
        dependsOn(
            tasks.named("jar"),
            tasks.named("sourcesJar"),
            tasks.named("generatePomFileForMavenJavaPublication"),
            tasks.named("generateMetadataFileForMavenJavaPublication"),
        )
        doLast {
            val versionText = project.version.toString()
            val artifact = "resourcepacks-catalog"
            val target = layout.buildDirectory.dir("release-maven-staging").get().asFile.toPath()
            check(Files.notExists(target)) { "Maven staging directory already exists: $target" }
            val versionDirectory = target.resolve("gg/grounds/$artifact/$versionText")
            Files.createDirectories(versionDirectory)
            val files =
                mapOf(
                    layout.buildDirectory
                        .file("libs/$artifact-$versionText.jar")
                        .get()
                        .asFile
                        .toPath() to versionDirectory.resolve("$artifact-$versionText.jar"),
                    layout.buildDirectory
                        .file("libs/$artifact-$versionText-sources.jar")
                        .get()
                        .asFile
                        .toPath() to versionDirectory.resolve("$artifact-$versionText-sources.jar"),
                    layout.buildDirectory
                        .file("publications/mavenJava/pom-default.xml")
                        .get()
                        .asFile
                        .toPath() to versionDirectory.resolve("$artifact-$versionText.pom"),
                    layout.buildDirectory
                        .file("publications/mavenJava/module.json")
                        .get()
                        .asFile
                        .toPath() to versionDirectory.resolve("$artifact-$versionText.module"),
                )
            files.forEach { (source, destination) ->
                Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES)
            }
        }
    }

tasks.matching { it.name == "spotlessKotlin" }.configureEach { dependsOn(syncNpcSources) }

spotless { kotlin { targetExclude("build/generated/**") } }
