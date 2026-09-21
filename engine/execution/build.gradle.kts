plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:contracts"))
    implementation(project(":engine:portfolio"))
    testImplementation(project(":engine:discovery"))
    testImplementation(project(":engine:market"))
    testImplementation(project(":engine:alert"))
    testImplementation(kotlin("test"))
}
tasks.test { useJUnitPlatform() }
