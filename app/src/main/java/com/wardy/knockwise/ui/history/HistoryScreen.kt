package com.wardy.knockwise.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wardy.knockwise.ui.common.RecordingRow
import com.wardy.knockwise.ui.common.appContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, onCompare: (Long, Long) -> Unit, onBack: () -> Unit) {
    val c = appContainer()
    val vm: HistoryViewModel = viewModel(factory = viewModelFactory { initializer { HistoryViewModel(c.recordings) } })
    val items by vm.visible.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val canCompare by vm.canCompare.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("History") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
        },
        bottomBar = {
            if (selection.isNotEmpty()) Button(
                onClick = { if (canCompare) onCompare(selection[0], selection[1]) },
                enabled = canCompare,
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(64.dp),
            ) { Text(if (canCompare) "Compare these two" else "Tick one more to compare") }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                androidx.compose.material3.FilterChip(selected = filter == HistoryFilter.ALL, onClick = { vm.setFilter(HistoryFilter.ALL) },
                    label = { Text("All") }, modifier = Modifier.height(48.dp))
                androidx.compose.material3.FilterChip(selected = filter == HistoryFilter.OPEN, onClick = { vm.setFilter(HistoryFilter.OPEN) },
                    label = { Text("Open faults") }, modifier = Modifier.height(48.dp))
            }
            if (items.isEmpty()) Text(if (filter == HistoryFilter.OPEN) "No open faults." else "No recordings yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Text("Tick two recordings to compare them.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { item ->
                    RecordingRow(item, onClick = { onOpen(item.id) }) {
                        Checkbox(checked = item.id in selection, onCheckedChange = { vm.toggleSelect(item.id) })
                        IconButton(onClick = { toDelete = item.id }) { Icon(Icons.Filled.Delete, "Delete") }
                    }
                }
            }
        }
    }

    toDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this recording?") },
            text = { Text("The sound and its result will be removed.") },
            confirmButton = { TextButton(onClick = { vm.delete(id); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}
