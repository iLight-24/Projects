pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "HifzPath"

// App module
include(":app")

// Core modules
include(":core:common")
include(":core:model")
include(":core:data")
include(":core:database")
include(":core:network")
include(":core:ui")
include(":core:notifications")

// Feature modules
include(":feature:home")
include(":feature:recitation")
include(":feature:progress")
include(":feature:settings")
include(":feature:quiz")
include(":feature:azkar")
include(":feature:leaderboard")
include(":feature:mushaf")
include(":feature:notifications")
include(":feature:admin")

// Matching engine modules
include(":matching:core")
include(":matching:arabic")

// Speech recognition module
include(":speech")

// Gamification module
include(":gamification")
