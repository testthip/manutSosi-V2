package com.manutsosi.v2.market

import java.security.MessageDigest

/**
 * Immutable identity of the reviewed RC1 FINAL/FROZEN Market oracle.
 *
 * P2C must verify recovered material against these values before it can be used
 * to establish canonical parity.
 */
internal object FrozenRc1OracleIdentity {
    const val ARCHIVE_NAME = "manutSosi-RC1-FC2-FINAL-FROZEN.zip"
    const val ARCHIVE_SHA256 = "2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438"
    const val CALIBRATION_VERSION = "FC1_EMPIRICAL_REST90D_ATR3_H16_S16"

    val SOURCE_SHA256: Map<String, String> = linkedMapOf(
        "src/decision/evaluate.js" to "2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d",
        "src/decision/gates.js" to "9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4",
        "src/decision/scoring.js" to "12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89",
        "src/decision/targets.js" to "1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef"
    )

    fun verify(
        sourceFiles: Map<String, ByteArray>,
        archiveBytes: ByteArray? = null
    ): OracleIdentityReport {
        val sourceReport = SourceSetHashVerifier.verify(SOURCE_SHA256, sourceFiles)
        val archiveProvided = archiveBytes != null
        val archiveHashMatches = archiveBytes?.let {
            Sha256Hex.digest(it) == ARCHIVE_SHA256
        }

        return OracleIdentityReport(
            expectedArchiveName = ARCHIVE_NAME,
            archiveProvided = archiveProvided,
            archiveHashMatches = archiveHashMatches,
            missingSourcePaths = sourceReport.missingPaths,
            mismatchedSourcePaths = sourceReport.mismatchedPaths,
            matchedSourcePaths = sourceReport.matchedPaths
        )
    }
}

internal data class OracleIdentityReport(
    val expectedArchiveName: String,
    val archiveProvided: Boolean,
    val archiveHashMatches: Boolean?,
    val missingSourcePaths: Set<String>,
    val mismatchedSourcePaths: Set<String>,
    val matchedSourcePaths: Set<String>
) {
    /**
     * Exact source identity is mandatory.
     * If an archive is supplied, its hash must also match the frozen archive identity.
     */
    val verified: Boolean
        get() = missingSourcePaths.isEmpty() &&
            mismatchedSourcePaths.isEmpty() &&
            matchedSourcePaths == FrozenRc1OracleIdentity.SOURCE_SHA256.keys &&
            (!archiveProvided || archiveHashMatches == true)
}

internal data class SourceSetHashReport(
    val matchedPaths: Set<String>,
    val missingPaths: Set<String>,
    val mismatchedPaths: Set<String>
) {
    val verified: Boolean
        get() = missingPaths.isEmpty() && mismatchedPaths.isEmpty()
}

internal object SourceSetHashVerifier {
    fun verify(
        expectedSha256: Map<String, String>,
        sourceFiles: Map<String, ByteArray>
    ): SourceSetHashReport {
        val matched = linkedSetOf<String>()
        val missing = linkedSetOf<String>()
        val mismatched = linkedSetOf<String>()

        expectedSha256.forEach { (path, expectedHash) ->
            val bytes = sourceFiles[path]
            when {
                bytes == null -> missing += path
                Sha256Hex.digest(bytes) == expectedHash.lowercase() -> matched += path
                else -> mismatched += path
            }
        }

        return SourceSetHashReport(
            matchedPaths = matched,
            missingPaths = missing,
            mismatchedPaths = mismatched
        )
    }
}

internal object Sha256Hex {
    fun digest(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { byte ->
                "%02x".format(byte.toInt() and 0xff)
            }
}
