package com.manutsosi.v2.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.manutsosi.v2.system.TransportSmokeController
import com.manutsosi.v2.system.TransportSmokeUiState
import com.manutsosi.v2.system.mockSystemState

private data class ChangeItem(
    val symbol: String,
    val change: String,
    val whyItMatters: String,
    val watchNext: String,
    val invalidation: String,
    val mockMarketLabel: String
)

private enum class Tab(val label: String) {
    DISCOVER("DISCOVER"), CHART("CHART"), PORT("PORT"), ALERTS("ALERTS"), SYSTEM("SYSTEM")
}

@Composable
fun ManutSosiApp() {
    var selected by remember { mutableStateOf(Tab.DISCOVER) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        icon = { Text(tab.label.take(1), fontWeight = FontWeight.Bold) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        when (selected) {
            Tab.DISCOVER -> DiscoverScreen(padding)
            Tab.CHART -> PlaceholderScreen(padding, "CHART", "Decision explanation + market structure will live here.")
            Tab.PORT -> PlaceholderScreen(padding, "PORT", "PAPER ONLY · Capital Floor · TP1/TP2 · Structure Trailing")
            Tab.ALERTS -> PlaceholderScreen(padding, "ALERTS", "Native notification rules, history, mute and cooldown will live here.")
            Tab.SYSTEM -> SystemScreen(padding)
        }
    }
}

@Composable
private fun DiscoverScreen(padding: PaddingValues) {
    val changes = listOf(
        ChangeItem(
            symbol = "PEPE",
            change = "WATCH → READY",
            whyItMatters = "Mock canonical transition for UI development only.",
            watchNext = "+3/+4 feasibility and resistance path",
            invalidation = "Bearish structure / canonical invalidation",
            mockMarketLabel = "READY"
        ),
        ChangeItem(
            symbol = "PNUT",
            change = "Compression → Expansion ↑",
            whyItMatters = "Mock Discovery SURGE event; Discovery cannot create READY.",
            watchNext = "Closed-bar confirmation",
            invalidation = "Expansion fails and structure weakens",
            mockMarketLabel = "WATCH"
        ),
        ChangeItem(
            symbol = "DOGE",
            change = "Setup invalidated",
            whyItMatters = "Mock transition demonstrates invalidation-first explanation.",
            watchNext = "Fresh canonical setup",
            invalidation = "Already invalidated",
            mockMarketLabel = "BLOCKED"
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("DISCOVER", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("WHAT CHANGED", style = MaterialTheme.typography.labelLarge)
            Text("UI PROTOTYPE · MOCK DATA", style = MaterialTheme.typography.labelSmall)
        }
        items(changes) { item ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(item.symbol, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(item.change, style = MaterialTheme.typography.titleMedium)
                Text("Market · ${item.mockMarketLabel} (MOCK)", fontWeight = FontWeight.SemiBold)
                Text("Why · ${item.whyItMatters}")
                Text("Watch · ${item.watchNext}")
                Text("Invalidates · ${item.invalidation}")
            }
            HorizontalDivider(modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun PlaceholderScreen(padding: PaddingValues, title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(body)
        Text("Implementation intentionally deferred by Technical Design v0.1.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SystemScreen(padding: PaddingValues) {
    val state = mockSystemState
    val controller = remember { TransportSmokeController() }
    var smoke by remember { mutableStateOf(TransportSmokeUiState()) }
    DisposableEffect(controller) { onDispose { controller.close() } }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("SYSTEM", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("STEP 4 · BINANCE PUBLIC MARKET DATA", style = MaterialTheme.typography.labelMedium)
        }
        item { SystemRow("Monitoring", state.monitoring.name) }
        item { SystemRow("Market Engine", state.marketEngine) }
        item { SystemRow("Portfolio Engine", state.portfolioEngine) }
        item { HorizontalDivider() }
        item {
            Text("TRANSPORT SMOKE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Manual diagnostic only. This does not start signal evaluation or background monitoring.", style = MaterialTheme.typography.bodySmall)
        }
        item {
            Button(enabled = !smoke.running, onClick = { controller.run { smoke = it } }) {
                Text(if (smoke.running) "RUNNING…" else "RUN PUBLIC TRANSPORT SMOKE")
            }
        }
        item { SystemRow("Result", smoke.summary) }
        item { SystemRow("Binance REST", smoke.rest) }
        item { SystemRow("WebSocket", smoke.webSocket) }
        item { SystemRow("Trading Spot USDT", smoke.spotUsdtCount) }
        item { SystemRow("Closed history", smoke.closedHistory) }
        item { SystemRow("Used weight 1m", smoke.usedWeight) }
        item { SystemRow("Last error", smoke.lastError) }
        item { HorizontalDivider() }
        item { SystemRow("Persistence", state.persistence) }
        item { Text("No signal and no data are intentionally represented as different states.") }
    }
}

@Composable
private fun SystemRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
