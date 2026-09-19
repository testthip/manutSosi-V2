package com.manutsosi.v2.market

/**
 * Exact golden-vector verification for the frozen JS oracle -> Kotlin port.
 *
 * Vector list ordering is not significant; snapshotId is the vector identity.
 * Every GoldenDecision field, including reason-code order, must match exactly.
 */
internal data class GoldenParityReport(
    val expectedCount: Int,
    val actualCount: Int,
    val duplicateExpectedSnapshotIds: Set<String>,
    val duplicateActualSnapshotIds: Set<String>,
    val missingSnapshotIds: Set<String>,
    val unexpectedSnapshotIds: Set<String>,
    val mismatchedSnapshotIds: Set<String>
) {
    val verified: Boolean
        get() = expectedCount > 0 &&
            expectedCount == actualCount &&
            duplicateExpectedSnapshotIds.isEmpty() &&
            duplicateActualSnapshotIds.isEmpty() &&
            missingSnapshotIds.isEmpty() &&
            unexpectedSnapshotIds.isEmpty() &&
            mismatchedSnapshotIds.isEmpty()
}

internal object GoldenParityVerifier {
    fun verify(
        expected: List<GoldenDecision>,
        actual: List<GoldenDecision>
    ): GoldenParityReport {
        val duplicateExpected = duplicateIds(expected)
        val duplicateActual = duplicateIds(actual)

        val expectedById = expected.associateBy { it.snapshotId }
        val actualById = actual.associateBy { it.snapshotId }

        val missing = expectedById.keys - actualById.keys
        val unexpected = actualById.keys - expectedById.keys
        val shared = expectedById.keys intersect actualById.keys

        val mismatched = shared.filterTo(linkedSetOf()) { id ->
            expectedById.getValue(id) != actualById.getValue(id)
        }

        return GoldenParityReport(
            expectedCount = expected.size,
            actualCount = actual.size,
            duplicateExpectedSnapshotIds = duplicateExpected,
            duplicateActualSnapshotIds = duplicateActual,
            missingSnapshotIds = missing,
            unexpectedSnapshotIds = unexpected,
            mismatchedSnapshotIds = mismatched
        )
    }

    private fun duplicateIds(vectors: List<GoldenDecision>): Set<String> =
        vectors.groupingBy { it.snapshotId }
            .eachCount()
            .filterValues { it > 1 }
            .keys
}

internal data class OracleParityEvidence(
    val identityReport: OracleIdentityReport,
    val goldenReport: GoldenParityReport
) {
    val state: OracleParityState
        get() = if (identityReport.verified && goldenReport.verified) {
            OracleParityState.VERIFIED
        } else {
            OracleParityState.UNVERIFIED
        }
}
