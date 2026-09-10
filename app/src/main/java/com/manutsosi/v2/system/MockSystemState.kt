package com.manutsosi.v2.system

import com.manutsosi.v2.model.MonitoringState

data class SystemState(
    val monitoring: MonitoringState,
    val rest: String,
    val webSocket: String,
    val lastClosedCandle: String,
    val persistence: String,
    val marketEngine: String,
    val portfolioEngine: String
)

val mockSystemState = SystemState(
    monitoring = MonitoringState.STOPPED,
    rest = "NOT CONNECTED · skeleton",
    webSocket = "STOPPED",
    lastClosedCandle = "—",
    persistence = "ROOM SQLITE WIRED",
    marketEngine = "NOT PORTED",
    portfolioEngine = "NOT PORTED"
)
