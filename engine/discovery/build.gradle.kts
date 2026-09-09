plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
dependencies { testImplementation(kotlin("test")) }
tasks.test { useJUnitPlatform() }
dependencies { implementation(project(":core:model")); implementation(project(":core:contracts")); implementation(project(":engine:market")) }
