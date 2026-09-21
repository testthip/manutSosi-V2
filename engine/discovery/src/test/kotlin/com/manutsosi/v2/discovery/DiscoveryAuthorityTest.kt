package com.manutsosi.v2.discovery

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse

class DiscoveryAuthorityTest {
    private fun discoveryProductionText(): String {
        var root = File(System.getProperty("user.dir")).absoluteFile
        repeat(8) {
            if (File(root, "settings.gradle.kts").exists()) {
                return File(root, "engine/discovery/src/main")
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .joinToString("\n") { it.readText() }
            }
            root = root.parentFile ?: root
        }
        error("project root not found")
    }

    @Test
    fun P3B_009_discoveryDoesNotOwnMarketStatusOrActions() {
        val text = discoveryProductionText()
        listOf(
            "SetupStatus",
            "CanonicalDecisionSnapshot",
            "MarketDecisionAuthor",
            "CanonicalSnapshotAuthor"
        ).forEach { forbidden ->
            assertFalse(text.contains(forbidden), "Discovery authority violation: $forbidden")
        }
    }
}
