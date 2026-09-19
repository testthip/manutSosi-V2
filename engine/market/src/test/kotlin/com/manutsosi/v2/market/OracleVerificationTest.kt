package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OracleVerificationTest {

    private fun decision(
        id: String = "snap-1",
        status: SetupStatus = SetupStatus.WATCH,
        score: Int = 58,
        direction: MarketDirection = MarketDirection.LONG,
        target3: Boolean = true,
        target4: Boolean = false,
        reasons: List<String> = listOf("R1", "R2")
    ) = GoldenDecision(
        snapshotId = id,
        setupStatus = status,
        score = score,
        direction = direction,
        target3Feasible = target3,
        target4Feasible = target4,
        reasonCodes = reasons
    )

    @Test
    fun V09_P2C_001_frozenOracleIdentityConstantsStayLocked() {
        assertEquals(
            "manutSosi-RC1-FC2-FINAL-FROZEN.zip",
            FrozenRc1OracleIdentity.ARCHIVE_NAME
        )
        assertEquals(
            "2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438",
            FrozenRc1OracleIdentity.ARCHIVE_SHA256
        )
        assertEquals(4, FrozenRc1OracleIdentity.SOURCE_SHA256.size)
        assertEquals(
            "FC1_EMPIRICAL_REST90D_ATR3_H16_S16",
            FrozenRc1OracleIdentity.CALIBRATION_VERSION
        )
    }

    @Test
    fun V09_P2C_002_sha256VerifierMatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256Hex.digest("abc".encodeToByteArray())
        )
    }

    @Test
    fun V09_P2C_003_sourceSetVerifierFailsClosedOnMissingOrMismatch() {
        val expected = mapOf(
            "a.js" to Sha256Hex.digest("A".encodeToByteArray()),
            "b.js" to Sha256Hex.digest("B".encodeToByteArray())
        )
        val report = SourceSetHashVerifier.verify(
            expectedSha256 = expected,
            sourceFiles = mapOf("a.js" to "WRONG".encodeToByteArray())
        )

        assertFalse(report.verified)
        assertEquals(setOf("b.js"), report.missingPaths)
        assertEquals(setOf("a.js"), report.mismatchedPaths)
    }

    @Test
    fun V09_P2C_004_emptyGoldenSetCanNeverVerifyParity() {
        val report = GoldenParityVerifier.verify(emptyList(), emptyList())
        assertFalse(report.verified)
    }

    @Test
    fun V09_P2C_005_anyGoldenFieldMismatchFailsExactParity() {
        val expected = listOf(decision())
        val actual = listOf(decision(score = 59))

        val report = GoldenParityVerifier.verify(expected, actual)

        assertFalse(report.verified)
        assertEquals(setOf("snap-1"), report.mismatchedSnapshotIds)
    }

    @Test
    fun V09_P2C_006_exactGoldenVectorsVerifyIndependentOfVectorOrdering() {
        val a = decision(id = "a")
        val b = decision(id = "b", score = 72, reasons = listOf("X"))

        val report = GoldenParityVerifier.verify(
            expected = listOf(a, b),
            actual = listOf(b, a)
        )

        assertTrue(report.verified)
    }

    @Test
    fun V09_P2C_007_duplicateOrMissingGoldenIdentityFailsClosed() {
        val a = decision(id = "a")
        val report = GoldenParityVerifier.verify(
            expected = listOf(a),
            actual = listOf(a, a)
        )

        assertFalse(report.verified)
        assertEquals(setOf("a"), report.duplicateActualSnapshotIds)
    }

    @Test
    fun V09_P2C_008_oraclePromotionRequiresIdentityAndGoldenParityTogether() {
        val unverifiedIdentity = FrozenRc1OracleIdentity.verify(emptyMap())
        val golden = GoldenParityVerifier.verify(
            expected = listOf(decision()),
            actual = listOf(decision())
        )

        val evidence = OracleParityEvidence(
            identityReport = unverifiedIdentity,
            goldenReport = golden
        )

        assertTrue(golden.verified)
        assertFalse(unverifiedIdentity.verified)
        assertEquals(OracleParityState.UNVERIFIED, evidence.state)
    }

    @Test
    fun V09_P2C_009_suppliedArchiveHashMismatchInvalidatesIdentity() {
        val report = OracleIdentityReport(
            expectedArchiveName = FrozenRc1OracleIdentity.ARCHIVE_NAME,
            archiveProvided = true,
            archiveHashMatches = false,
            missingSourcePaths = emptySet(),
            mismatchedSourcePaths = emptySet(),
            matchedSourcePaths = FrozenRc1OracleIdentity.SOURCE_SHA256.keys
        )

        assertFalse(report.verified)
    }

    @Test
    fun V09_P2C_010_reasonCodeOrderingIsPartOfExactParity() {
        val expected = listOf(decision(reasons = listOf("R1", "R2")))
        val actual = listOf(decision(reasons = listOf("R2", "R1")))

        val report = GoldenParityVerifier.verify(expected, actual)

        assertFalse(report.verified)
        assertEquals(setOf("snap-1"), report.mismatchedSnapshotIds)
    }
}
