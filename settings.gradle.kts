pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google {
            content {
                includeGroupByRegex("com[.]android.*")
                includeGroupByRegex("androidx[.].*")
                includeGroup("com.google.testing.platform")
            }
        }
        mavenCentral()
        exclusiveContent {
            forRepository { maven("https://api.xposed.info/") }
            filter { includeGroup("de.robv.android.xposed") }
        }
    }
}
rootProject.name = "QD3"
include(":app", ":probe")
