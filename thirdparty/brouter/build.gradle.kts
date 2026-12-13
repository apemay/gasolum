/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * Módulo que empaqueta el motor de rutas BRouter (MIT). El código original
 * conserva su licencia y cabeceras; ver NOTICE.md en esta carpeta.
 */
plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

sourceSets {
    named("main") {
        java.setSrcDirs(
            listOf(
                "src/util/java",
                "src/codec/java",
                "src/expressions/java",
                "src/mapaccess/java",
                "src/core/java",
            ),
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(11)
    options.encoding = "UTF-8"
}
