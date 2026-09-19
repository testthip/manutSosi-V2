package com.manutsosi.v2.contracts

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OracleIntakeGateTest {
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
    fun V09_P2E_001_cliLocksFrozenRc1IdentityConstants() {
        val verifier = read("scripts/verify-rc1-oracle.py")
        assertTrue(verifier.contains("EXPECTED_ARCHIVE_NAME = \"manutSosi-RC1-FC2-FINAL-FROZEN.zip\""))
        assertTrue(verifier.contains("EXPECTED_ARCHIVE_SHA256 = \"2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438\""))
        assertTrue(verifier.contains("EXPECTED_CALIBRATION = \"FC1_EMPIRICAL_REST90D_ATR3_H16_S16\""))
        assertTrue(verifier.contains("2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d"))
        assertTrue(verifier.contains("9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4"))
        assertTrue(verifier.contains("12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89"))
        assertTrue(verifier.contains("1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef"))
    }

    @Test
    fun V09_P2E_002_sourceRootVerificationFailsClosedOnMissingOrMismatch() {
        val verifier = read("scripts/verify-rc1-oracle.py")
        assertTrue(verifier.contains("def verify_source_map("))
        assertTrue(verifier.contains("\"verified\": not missing and not mismatched"))
        assertTrue(verifier.contains("EXPECTED_SOURCE_SHA256"))
    }

    @Test
    fun V09_P2E_003_suppliedArchiveRequiresExactFrozenHash() {
        val verifier = read("scripts/verify-rc1-oracle.py")
        assertTrue(verifier.contains("archive_hash == EXPECTED_ARCHIVE_SHA256"))
        assertTrue(verifier.contains("and resolution[\"verified\"]"))
        assertTrue(verifier.contains("and source_report[\"verified\"]"))
    }

    @Test
    fun V09_P2E_004_archiveMemberResolutionRejectsAmbiguousRequiredPaths() {
        val verifier = read("scripts/verify-rc1-oracle.py")
        assertTrue(verifier.contains("elif not matches:"))
        assertTrue(verifier.contains("ambiguous[required] = sorted(matches)"))
        assertTrue(verifier.contains("not ambiguous"))
    }

    @Test
    fun V09_P2E_005_ciExecutesOfflineOracleVerifierSelfTest() {
        val workflow = read(".github/workflows/android-build.yml")
        assertTrue(workflow.contains("python scripts/verify-rc1-oracle.py --self-test"))
    }

    @Test
    fun V09_P2E_006_zipVerificationNeverExtractsArchiveMembers() {
        val verifier = read("scripts/verify-rc1-oracle.py")
        assertTrue(verifier.contains("archive.read(member_name)"))
        assertFalse(verifier.contains(".extract("))
        assertFalse(verifier.contains(".extractall("))
    }
}
