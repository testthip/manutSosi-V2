package com.manutsosi.v2.discovery

object DiscoveryLifecycleEngine {
    fun reconcile(
        key: DiscoveryMatchKey,
        previous: DiscoveryMatchState?,
        isActiveNow: Boolean,
        nowMs: Long
    ): DiscoveryTransition? {
        require(nowMs >= 0)
        require(previous == null || previous.key == key)
        require(previous == null || nowMs >= previous.lastSeenMs)

        if (isActiveNow) {
            val activeSince = if (previous?.active == true) previous.activeSinceMs!! else nowMs
            val state = DiscoveryMatchState(
                key = key,
                active = true,
                activeSinceMs = activeSince,
                lastSeenMs = nowMs
            )
            return DiscoveryTransition(
                lifecycle = if (previous?.active == true) DiscoveryLifecycle.STILL_ACTIVE else DiscoveryLifecycle.ENTERED,
                state = state,
                activeAgeMs = nowMs - activeSince
            )
        }

        if (previous?.active == true) {
            val state = DiscoveryMatchState(
                key = key,
                active = false,
                activeSinceMs = null,
                lastSeenMs = nowMs
            )
            return DiscoveryTransition(
                lifecycle = DiscoveryLifecycle.LEFT,
                state = state,
                activeAgeMs = null
            )
        }

        return null
    }
}
