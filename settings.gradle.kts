pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}

rootProject.name = "manutSosiV2"
include(":app")
include(":core:model")
include(":core:contracts")
include(":engine:market")
include(":engine:discovery")
include(":engine:portfolio")
include(":engine:alert")
include(":engine:fundamental")
include(":engine:valuation")
include(":engine:sentiment")
include(":engine:research")
include(":engine:execution")

include(":data:binance")
include(":data:local")
