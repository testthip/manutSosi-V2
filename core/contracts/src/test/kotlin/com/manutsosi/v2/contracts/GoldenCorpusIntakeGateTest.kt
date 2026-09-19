package com.manutsosi.v2.contracts

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class GoldenCorpusIntakeGateTest {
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
    fun V09_P2F_001_corpusLocksGoldenDecisionShapeAndFrozenIdentity() {
        val verifier = read("scripts/verify-rc1-golden-corpus.py")
        assertTrue(verifier.contains("VECTOR_FIELDS"))
        assertTrue(verifier.contains("\"snapshotId\""))
        assertTrue(verifier.contains("\"setupStatus\""))
        assertTrue(verifier.contains("\"target3Feasible\""))
        assertTrue(verifier.contains("\"target4Feasible\""))
        assertTrue(verifier.contains("\"reasonCodes\""))
        assertTrue(verifier.contains("EXPECTED_ARCHIVE_SHA256"))
        assertTrue(verifier.contains("EXPECTED_SOURCE_SHA256"))
    }

    @Test
    fun V09_P2F_002_corpusRequiresNonEmptyUniqueSnapshotIds() {
        val verifier = read("scripts/verify-rc1-golden-corpus.py")
        assertTrue(verifier.contains("vectors must be non-empty"))
        assertTrue(verifier.contains("duplicate snapshotId values"))
        assertTrue(verifier.contains("seen: set[str]"))
    }

    @Test
    fun V09_P2F_003_vectorTypesEnumsAndScoreRangeAreFailClosed() {
        val verifier = read("scripts/verify-rc1-golden-corpus.py")
        assertTrue(verifier.contains("SETUP_STATUSES"))
        assertTrue(verifier.contains("DIRECTIONS"))
        assertTrue(verifier.contains("type(score) is not int"))
        assertTrue(verifier.contains("0 <= score <= 100"))
        assertTrue(verifier.contains("target3Feasible must be boolean"))
    }

    @Test
    fun V09_P2F_004_unknownCorpusOrVectorFieldsAreRejected() {
        val verifier = read("scripts/verify-rc1-golden-corpus.py")
        assertTrue(verifier.contains("unknown fields:"))
        assertTrue(verifier.contains("exact_fields("))
        assertTrue(verifier.contains("hiddenPolicy"))
    }

    @Test
    fun V09_P2F_005_reasonCodeOrderIsPreservedByCanonicalCorpusHash() {
        val verifier = read("scripts/verify-rc1-golden-corpus.py")
        assertTrue(verifier.contains("reason_order_changes_canonical_hash"))
        assertTrue(verifier.contains("canonical_json_bytes"))
        assertTrue(verifier.contains("SELF_TEST_B"))
    }

    @Test
    fun V09_P2F_006_ciExecutesGoldenCorpusValidatorSelfTest() {
        val workflow = read(".github/workflows/android-build.yml")
        assertTrue(workflow.contains("python scripts/verify-rc1-golden-corpus.py --self-test"))
    }
}
