package com.manutsosi.v2.ui

enum class RuntimeUiKind {
    LOADING,
    EMPTY,
    ERROR,
    OFFLINE,
    STALE,
    BLOCKED,
    CONTENT
}

enum class RuntimeUiSection {
    DISCOVER,
    CHART,
    PORT,
    ALERTS,
    SYSTEM
}

data class RuntimeUiState(
    val section: RuntimeUiSection,
    val kind: RuntimeUiKind,
    val reasonCode: String,
    val message: String
) {
    init {
        require(reasonCode.isNotBlank())
        require(message.isNotBlank())
    }
}

object RuntimeUiStatePolicy {
    fun loading(section: RuntimeUiSection) =
        RuntimeUiState(section, RuntimeUiKind.LOADING, "DATA_LOADING", "Loading current data.")

    fun empty(section: RuntimeUiSection, reasonCode: String = "NO_CURRENT_DATA") =
        RuntimeUiState(section, RuntimeUiKind.EMPTY, reasonCode, "No current data is available.")

    fun error(section: RuntimeUiSection, reasonCode: String = "DATA_ERROR") =
        RuntimeUiState(section, RuntimeUiKind.ERROR, reasonCode, "Current data could not be loaded.")

    fun offline(section: RuntimeUiSection) =
        RuntimeUiState(section, RuntimeUiKind.OFFLINE, "NETWORK_OFFLINE", "Public market data is unavailable while offline.")

    fun stale(section: RuntimeUiSection) =
        RuntimeUiState(section, RuntimeUiKind.STALE, "DATA_STALE", "Stored or aged data is not presented as current.")

    fun blocked(section: RuntimeUiSection, reasonCode: String, message: String) =
        RuntimeUiState(section, RuntimeUiKind.BLOCKED, reasonCode, message)

    fun content(section: RuntimeUiSection, reasonCode: String = "CURRENT_DATA_AVAILABLE", message: String = "Current data is available.") =
        RuntimeUiState(section, RuntimeUiKind.CONTENT, reasonCode, message)

    fun currentFailClosed(): Map<RuntimeUiSection, RuntimeUiState> = mapOf(
        RuntimeUiSection.DISCOVER to blocked(
            RuntimeUiSection.DISCOVER,
            "ORACLE_PARITY_UNVERIFIED",
            "Discovery evidence cannot be promoted to a canonical Market setup until frozen-oracle parity is verified."
        ),
        RuntimeUiSection.CHART to empty(
            RuntimeUiSection.CHART,
            "CANONICAL_MARKET_DATA_UNAVAILABLE"
        ),
        RuntimeUiSection.PORT to blocked(
            RuntimeUiSection.PORT,
            "CANONICAL_SNAPSHOT_UNAVAILABLE",
            "Portfolio risk permission requires a canonical Market snapshot."
        ),
        RuntimeUiSection.ALERTS to blocked(
            RuntimeUiSection.ALERTS,
            "CANONICAL_SNAPSHOT_UNAVAILABLE",
            "Alert transitions require a fresh canonical Market snapshot."
        ),
        RuntimeUiSection.SYSTEM to content(
            RuntimeUiSection.SYSTEM,
            "LOCAL_DIAGNOSTICS_AVAILABLE",
            "Local public-transport and persistence diagnostics are available."
        )
    )
}
