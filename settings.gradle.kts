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

rootProject.name = "QRScanner"

include(":app")
include(":core:model")
include(":core:domain")
include(":core:data")
include(":core:barcode")
include(":core:designsystem")
include(":core:testing")
include(":feature:scanner")
include(":feature:create")
include(":feature:history")
include(":feature:result")
include(":feature:settings")
