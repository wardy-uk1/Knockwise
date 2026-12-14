package com.wardy.knockwise.ui.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.ui.common.appContainer
import com.wardy.knockwise.ui.common.formatDate
import com.wardy.knockwise.ui.result.PlayRow
import com.wardy.knockwise.ui.result.SeverityBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(a: Long, b: Long, onBack: () -> Unit) {
    val c = appContainer()
    val itemA by remember(a) { c.recordings.observe(a) }.collectAsStateWithLifecycle(null)
    val itemB by remember(b) { c.recordings.observe(b) }.collectAsStateWithLifecycle(null)
    DisposableEffect(Unit) { onDispose { c.player.stop() } }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Compare") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val x = itemA; val y = itemB
            if (x == null || y == null) { Text("One of these recordings was deleted."); return@Column }
            Button(onClick = { runCatching { c.player.playSequence(listOf(x.audioFile, y.audioFile)) } },
                modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("Play A then B") }
            BoxWithConstraints {
                if (maxWidth > 600.dp) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Side("A", x, Modifier.weight(1f)); Side("B", y, Modifier.weight(1f))
                } else Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Side("A", x, Modifier.fillMaxWidth()); Side("B", y, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Side(label: String, item: RecordingItem, modifier: Modifier) {
    val player = appContainer().player
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("$label · ${formatDate(item.createdAt)}", style = MaterialTheme.typography.titleMedium)
            val d = item.diagnosis
            if (d == null) Text("Not analysed", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                SeverityBanner(d)
                d.causes.take(3).forEachIndexed { i, cause ->
                    Text("${i + 1}. ${cause.name} — ${(cause.confidence * 100).toInt()}%", style = MaterialTheme.typography.bodyLarge)
                }
            }
            PlayRow(item, player)
        }
    }
}
