package com.wardy.knockwise.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wardy.knockwise.ui.common.RecordingRow
import com.wardy.knockwise.ui.common.appContainer
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onRecord: () -> Unit, onOpen: (Long) -> Unit, onHistory: () -> Unit, onSettings: () -> Unit) {
    val container = appContainer()
    val repo = container.recordings
    val recent by androidx.compose.runtime.remember { repo.observeAll().map { it.take(5) } }
        .collectAsStateWithLifecycle(emptyList())

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Knockwise", style = MaterialTheme.typography.titleLarge) },
            actions = { IconButton(onClick = onSettings, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.Settings, "Settings") } },
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                Button(
                    onClick = { container.draft.parentId = null; onRecord() }, shape = CircleShape, modifier = Modifier.size(180.dp),
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Mic, null, Modifier.size(64.dp))
                        Text("Record a noise", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onHistory, modifier = Modifier.height(48.dp)) { Text("See all") }
            }
            if (recent.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("No recordings yet. Hold your phone near the noise and tap Record.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recent, key = { it.id }) { item -> RecordingRow(item, onClick = { onOpen(item.id) }) }
            }
        }
    }
}
