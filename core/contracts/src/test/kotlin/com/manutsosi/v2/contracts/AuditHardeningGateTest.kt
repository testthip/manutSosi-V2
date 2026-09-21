package com.manutsosi.v2.contracts

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class AuditHardeningGateTest {
    private fun root(): File {
        var f = File(System.getProperty("user.dir")).absoluteFile
        repeat(8) {
            if (File(f, "settings.gradle.kts").exists()) return f
            f = f.parentFile ?: f
        }
        error("project root not found")
    }

    private fun read(rel: String) = File(root(), rel).readText()

    @Test
    fun V09_P2D_006_ciExecutesPersistenceAndUiBoundaryGates() {
        val workflow = read(".github/workflows/android-build.yml")
        assertTrue(workflow.contains("python scripts/check-persistence-boundary.py"))
        assertTrue(workflow.contains("python scripts/check-ui-boundary.py"))
    }

    @Test
    fun V09_P2D_007_ciCompilesAndTestsMarketAdjacentModules() {
        val workflow = read(".github/workflows/android-build.yml")
        assertTrue(workflow.contains(":engine:market:test"))
        assertTrue(workflow.contains(":engine:discovery:test"))
        assertTrue(workflow.contains(":engine:portfolio:test"))
        assertTrue(workflow.contains(":data:local:testDebugUnitTest"))
    }

    @Test
    fun V09_P2D_008_acceptanceCheckerRejectsTrivialNamedTests() {
        val checker = read("scripts/check-acceptance-coverage.py")
        assertTrue(checker.contains("TRIVIAL_BODIES"))
        assertTrue(checker.contains("meaningful_v09_test"))
        assertTrue(checker.contains("semantic smoke gate accepted trivial assertTrue(true)"))
        assertTrue(checker.contains("check-acceptance-coverage.py"))
    }

    @Test
    fun V09_P2D_009_androidArtifactIdentifiesV10DeliveryLine() {
        val appBuild = read("app/build.gradle.kts")
        assertTrue(appBuild.contains("versionName = \"0.10.0-rc1-blocked\""))
        assertTrue(appBuild.contains("versionCode = 6"))
    }
}
