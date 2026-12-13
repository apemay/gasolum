// SPDX-License-Identifier: GPL-3.0-only

/*
 * Development tool (not packaged in the app): measures the performance of the
 * embedded BRouter engine on a real segment.
 */
plugins {
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":thirdparty:brouter"))
    implementation(project(":core:osm"))
    implementation("org.openstreetmap.osmosis:osmosis-osm-binary:0.48.3")
}

application {
    mainClass.set("io.github.apemay.gasolum.spike.RoutingSpike")
}

tasks.named<JavaExec>("run") {
    // Default paths; they can be overridden with -Pspike.segmentDir=...
    args = listOf(
        providers.gradleProperty("spike.segmentDir").getOrElse(
            rootProject.layout.projectDirectory.dir("dsh/tmp/segments").asFile.absolutePath,
        ),
        providers.gradleProperty("spike.profileDir").getOrElse(
            rootProject.layout.projectDirectory
                .dir("thirdparty/brouter/src/main/resources/profiles2").asFile.absolutePath,
        ),
        providers.gradleProperty("spike.profile").getOrElse("car-fast"),
    )
}

tasks.register<JavaExec>("osmSpike") {
    group = "verification"
    description = "Extract streets and places from a .osm.pbf with the real extractor"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("io.github.apemay.gasolum.spike.OsmExtractSpike")
    args = listOf(
        providers.gradleProperty("spike.pbf").getOrElse(
            rootProject.layout.projectDirectory.dir("dsh/tmp/pbf/madrid.osm.pbf").asFile.absolutePath,
        ),
    )
}

tasks.register<JavaExec>("pbfSpike") {
    group = "verification"
    description = "Measure street extraction from a .osm.pbf"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("io.github.apemay.gasolum.spike.PbfSpike")
    args = listOf(
        providers.gradleProperty("spike.pbf").getOrElse(
            rootProject.layout.projectDirectory.dir("dsh/tmp/pbf/madrid.osm.pbf").asFile.absolutePath,
        ),
    )
}
