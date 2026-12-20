pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven {
            name = "MavenCentralCloudflare"
            url = java.net.URI.create("https://repo1.maven.org/maven2/")
        }
        maven {
            name = "MavenCentralGoogleMirror"
            url = java.net.URI.create("https://maven-central-eu.storage-download.googleapis.com/maven2/")
        }
        gradlePluginPortal {
            content {
                includeGroup("androidx.baselineprofile")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven {
            name = "MavenCentralCloudflare"
            url = java.net.URI.create("https://repo1.maven.org/maven2/")
        }
        maven {
            name = "MavenCentralGoogleMirror"
            url = java.net.URI.create("https://maven-central-eu.storage-download.googleapis.com/maven2/")
        }
    }
}

rootProject.name = "CineVaultTV"
include(":app")
include(":benchmark")
