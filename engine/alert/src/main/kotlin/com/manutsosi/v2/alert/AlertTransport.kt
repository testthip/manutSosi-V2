package com.manutsosi.v2.alert

data class AlertEvent(
    val kind: AlertKind,
    val dedupeKey: String,
    val reasonCode: String
) {
    init {
        require(dedupeKey.isNotBlank())
        require(reasonCode.isNotBlank())
    }
}

fun interface AlertTransport {
    fun send(event: AlertEvent)
}

/**
 * Transport-neutral delivery boundary. Production integrations may be added later,
 * but this module contains no network, account, or real-person destination.
 */
object AlertDeliveryCoordinator {
    fun deliver(decision: AlertDecision, transport: AlertTransport): Boolean {
        if (!decision.emit) return false
        val kind = decision.kind ?: return false
        val key = decision.dedupeKey ?: return false
        transport.send(AlertEvent(kind, key, decision.reasonCode))
        return true
    }
}
