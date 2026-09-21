package com.manutsosi.v2.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.manutsosi.v2.R
import com.manutsosi.v2.system.PersistenceRecoveryController
import com.manutsosi.v2.system.PersistenceUiState
import com.manutsosi.v2.system.TransportSmokeController
import com.manutsosi.v2.system.TransportSmokeUiState
import com.manutsosi.v2.system.mockSystemState
import com.manutsosi.v2.ui.chart.ColoredMarketChart
import com.manutsosi.v2.ui.theme.FrameGray
import com.manutsosi.v2.ui.theme.MutedGray
import com.manutsosi.v2.ui.theme.PanelBlack

private enum class Tab(val label: String, val glyph: String) {
    DISCOVER("DISCOVER", "D"),
    CHART("CHART", "C"),
    PORT("PORT", "P"),
    ALERTS("ALERTS", "A"),
    SYSTEM("SYSTEM", "S")
}

@Composable
fun ManutSosiApp() {
    var selected by remember { mutableStateOf(Tab.DISCOVER) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = Color.Black,
                tonalElevation = 0.dp,
                modifier = Modifier.border(1.dp, FrameGray)
            ) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        icon = {
                            Surface(
                                color = if (selected == tab) Color.White else Color.Transparent,
                                contentColor = if (selected == tab) Color.Black else Color.White,
                                border = BorderStroke(1.dp, if (selected == tab) Color.White else FrameGray)
                            ) {
                                Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                                    Text(tab.glyph, fontWeight = FontWeight.Black)
                                }
                            }
                        },
                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Clip) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = Color.White,
                            indicatorColor = Color.Transparent,
                            unselectedIconColor = Color.White,
                            unselectedTextColor = MutedGray
                        )
                    )
                }
            }
        }
    ) { padding ->
        when (selected) {
            Tab.DISCOVER -> DiscoverScreen(padding)
            Tab.CHART -> ChartScreen(padding)
            Tab.PORT -> PortScreen(padding)
            Tab.ALERTS -> AlertsScreen(padding)
            Tab.SYSTEM -> SystemScreen(padding)
        }
    }
}

@Composable
private fun BrandHeader(section: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.manutsosi_logo),
            contentDescription = "manutSosi V2 logo",
            modifier = Modifier.size(54.dp).border(1.dp, Color.White),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("manutSosi V2", style = MaterialTheme.typography.titleLarge)
            Text("DISCIPLINE / DATA / DECISION", style = MaterialTheme.typography.labelSmall, color = MutedGray)
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(section, style = MaterialTheme.typography.headlineMedium)
    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MutedGray)
}

@Composable
private fun DiscoverScreen(padding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BrandHeader("DISCOVER", "CANDIDATE EVIDENCE · FAIL CLOSED") }
        item {
            MonoPanel {
                Text("DISCOVERY ENGINE", style = MaterialTheme.typography.titleMedium)
                Text("RUNTIME PROMOTION BLOCKED", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Pattern, SURGE, MTF and data-quality logic are implemented, but candidates are not presented as current Market setups until canonical Market authoring is verified.",
                    color = MutedGray
                )
            }
        }
        item {
            MonoPanel {
                Text("CANONICAL MARKET", style = MaterialTheme.typography.titleMedium)
                Text("UNAVAILABLE", style = MaterialTheme.typography.headlineMedium)
                Text("ORACLE_PARITY_UNVERIFIED", color = MutedGray)
                Text("No READY / WATCH / NO_SETUP result is fabricated in this state.", color = MutedGray)
            }
        }
        item {
            MonoPanel {
                Text("DATA QUALITY", style = MaterialTheme.typography.titleMedium)
                Text("Only fresh, complete, closed-bar candidates may be forwarded to Market. Stale, missing, or insufficient history is suppressed.", color = MutedGray)
            }
        }
    }
}

@Composable
private fun ChartScreen(padding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BrandHeader("CHART", "MARKET DATA MAY USE NORMAL TRADING COLORS") }
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PEPE/USDT", style = MaterialTheme.typography.titleLarge)
                    Text("PRESENTATION FIXTURE · NOT A SIGNAL", style = MaterialTheme.typography.labelSmall, color = MutedGray)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("0.0000124", style = MaterialTheme.typography.titleLarge)
                    Text("+12.4%", color = com.manutsosi.v2.ui.theme.ChartUp)
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                listOf("1m", "5m", "15m", "1h", "4h", "1D").forEach { tf ->
                    MiniChip(tf, selected = tf == "1h")
                }
            }
        }
        item { ColoredMarketChart() }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Legend("UP", com.manutsosi.v2.ui.theme.ChartUp)
                Legend("DOWN", com.manutsosi.v2.ui.theme.ChartDown)
                Legend("REFERENCE", com.manutsosi.v2.ui.theme.ChartLevel)
            }
        }
        item {
            MonoPanel {
                Text("CHART AUTHORITY", style = MaterialTheme.typography.titleMedium)
                Text("Candles and indicators may be colorful. This screen renders data only; it must not compute READY, WATCH, structure, targets, or feasibility.", color = MutedGray)
            }
        }
    }
}

@Composable
private fun PortScreen(padding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BrandHeader("PORT", "CAPITAL PROTECTION FIRST · PAPER ONLY") }
        item {
            MonoPanel {
                Text("PORTFOLIO RISK ENGINE", style = MaterialTheme.typography.titleMedium)
                Text("POLICY READY · RUNTIME INPUT BLOCKED", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Risk-distance sizing, capital floor, concentration limits and add-to-winner policy are implemented. No risk permission is shown without a canonical Market snapshot.",
                    color = MutedGray
                )
            }
        }
        item {
            TwoMetricRow("CASH", "—", "EQUITY", "—")
            Spacer(Modifier.height(8.dp))
            TwoMetricRow("CAPITAL FLOOR", "—", "RISK PERMISSION", "UNAVAILABLE")
        }
        item {
            MonoPanel {
                Text("EXECUTION SIMULATOR", style = MaterialTheme.typography.titleMedium)
                Text("PAPER ONLY", style = MaterialTheme.typography.headlineMedium)
                Text("Simulation requires Portfolio ALLOWED. No live order or authenticated trading path exists.", color = MutedGray)
            }
        }
    }
}

@Composable
private fun AlertsScreen(padding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BrandHeader("ALERTS", "CANONICAL TRANSITIONS ONLY") }
        item {
            MonoPanel {
                Text("ALERT ENGINE V2", style = MaterialTheme.typography.titleMedium)
                Text("POLICY READY · INPUT UNAVAILABLE", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Transition, dedupe and cooldown logic are implemented. Production alert evaluation requires a canonical Market snapshot, so no READY alert is emitted while parity is unverified.",
                    color = MutedGray
                )
            }
        }
        item { AlertShellRow("SYSTEM", "Transport and recovery diagnostics remain available in SYSTEM", "LOCAL") }
        item { AlertShellRow("MARKET", "Canonical snapshot unavailable", "BLOCKED") }
        item { AlertShellRow("ALERT", "No canonical transition to evaluate", "SUPPRESSED") }
    }
}

@Composable
private fun SystemScreen(padding: PaddingValues) {
    val state = mockSystemState
    val context = LocalContext.current.applicationContext
    val controller = remember(context) { TransportSmokeController(context) }
    val persistenceController = remember(context) { PersistenceRecoveryController(context) }
    var smoke by remember { mutableStateOf(TransportSmokeUiState()) }
    var persistence by remember { mutableStateOf(PersistenceUiState()) }
    DisposableEffect(controller, persistenceController) {
        persistenceController.load { persistence = it }
        onDispose { controller.close(); persistenceController.close() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BrandHeader("SYSTEM", "STEP 5 · ROOM / PERSISTENCE / RECOVERY") }
        item {
            MonoPanel {
                SystemRow("Monitoring", state.monitoring.name)
                SystemRow("Market Engine", state.marketEngine)
                SystemRow("Portfolio Engine", state.portfolioEngine)
                SystemRow("Persistence", state.persistence)
            }
        }
        item {
            MonoPanel {
                Text("PUBLIC TRANSPORT SMOKE", style = MaterialTheme.typography.titleMedium)
                Text("Manual diagnostic only. It does not start signal evaluation, orders or continuous background monitoring.", color = MutedGray)
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !smoke.running,
                    onClick = { controller.run { next ->
                        smoke = next
                        if (!next.running) persistenceController.load { persistence = it }
                    } },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(if (smoke.running) "RUNNING…" else "RUN PUBLIC TRANSPORT SMOKE", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            MonoPanel {
                SystemRow("Result", smoke.summary)
                SystemRow("Binance REST", smoke.rest)
                SystemRow("WebSocket", smoke.webSocket)
                SystemRow("Trading Spot USDT", smoke.spotUsdtCount)
                SystemRow("Closed history", smoke.closedHistory)
                SystemRow("Used weight 1m", smoke.usedWeight)
                SystemRow("Evidence save", smoke.evidenceSave)
                SystemRow("Last error", smoke.lastError)
            }
        }
        item {
            MonoPanel {
                Text("ROOM / RECOVERY", style = MaterialTheme.typography.titleMedium)
                Text("Persisted evidence is historical only and never becomes current READY/market health after restart.", color = MutedGray)
                Spacer(Modifier.height(8.dp))
                SystemRow("Database", persistence.database)
                SystemRow("Schema", persistence.schema)
                SystemRow("Stored smoke", persistence.storedSmoke)
                SystemRow("Recovery", persistence.recovery)
                SystemRow("BTC candle rows", persistence.candleRows)
                SystemRow("Unresolved gaps", persistence.unresolvedGaps)
                SystemRow("Persistence error", persistence.lastError)
                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = !persistence.running,
                    onClick = { persistenceController.runRecoverySmoke { persistence = it } },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Text(if (persistence.running) "RECOVERING…" else "RUN PERSISTENCE RECOVERY SMOKE", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text("NO API KEY · NO LIVE ORDER · NO FUTURES · NO LEVERAGE", style = MaterialTheme.typography.labelSmall, color = MutedGray)
        }
    }
}

@Composable
private fun MonoPanel(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PanelBlack),
        border = BorderStroke(1.dp, FrameGray)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
    }
}

@Composable
private fun MiniChip(text: String, selected: Boolean = false) {
    Surface(
        color = if (selected) Color.White else Color.Black,
        contentColor = if (selected) Color.Black else Color.White,
        border = BorderStroke(1.dp, if (selected) Color.White else FrameGray)
    ) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusChip(status: String) {
    val selected = status == "READY"
    Surface(
        color = if (selected) Color.White else Color.Black,
        contentColor = if (selected) Color.Black else Color.White,
        border = BorderStroke(1.dp, Color.White)
    ) {
        Text(status, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun TwoMetricRow(labelA: String, valueA: String, labelB: String, valueB: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MonoPanelMetric(labelA, valueA, Modifier.weight(1f))
        MonoPanelMetric(labelB, valueB, Modifier.weight(1f))
    }
}

@Composable
private fun MonoPanelMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.border(1.dp, FrameGray).padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedGray)
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun AlertShellRow(type: String, body: String, state: String) {
    Column(modifier = Modifier.fillMaxWidth().border(1.dp, FrameGray).padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(type, fontWeight = FontWeight.Bold)
            Text(state, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(5.dp))
        Text(body, color = MutedGray, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SystemRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MutedGray, style = MaterialTheme.typography.bodySmall)
        Text(value, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
    }
}
