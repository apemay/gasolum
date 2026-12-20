// SPDX-License-Identifier: GPL-3.0-only

plugins {
    application
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

application {
    mainClass.set("io.github.apemay.gasolum.tools.pricearchive.MainKt")
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data-parsers"))
    implementation(libs.ktor.client.cio)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`
}
