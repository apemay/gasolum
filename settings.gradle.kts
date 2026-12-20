// SPDX-License-Identifier: GPL-3.0-only

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Gasolum"

include(":app")
include(":core:domain")
include(":core:data-parsers")
include(":core:osm")
include(":thirdparty:brouter")
include(":tools:price-archive")
