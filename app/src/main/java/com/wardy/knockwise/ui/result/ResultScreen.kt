package com.wardy.knockwise.ui.result

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.rememberCoroutineScope
import com.wardy.knockwise.report.ShareReport
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.audio.AudioPlayer
import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.data.db.FixStatus
import com.wardy.knockwise.fault.FaultCatalog
import com.wardy.knockwise.fault.resolvedType
import com.wardy.knockwise.model.Where
import com.wardy.knockwise.ui.fault.FaultDetailDialog
import com.wardy.knockwise.ui.fault.FaultThumb
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.ui.common.label
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.ui.common.appContainer
import com.wardy.knockwise.ui.common.formatDate
import com.wardy.knockwise.ui.theme.color

const val DISCLAIMER = "A guide, not a mechanic's diagnosis."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(id: Long, onBack: () -> Unit, onSettings: () -> Unit, onRecordAgain: () -> Unit) {
    val c = appContainer()
    val vm: ResultViewModel = viewModel(key = "result-$id", factory = viewModelFactory { initializer { ResultViewModel(id, c.recordings, c.draft) } })
    val item by vm.item.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val retryError by vm.retryError.collectAsStateWithLifecycle()
    val showFollowUp by vm.showFollowUp.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var shareMenu by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val sharer = remember { ShareReport(context) }
    DisposableEffect(Unit) { onDispose { c.player.stop() } }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Result") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                item?.let { current ->
                    if (sharing) CircularProgressIndicator(Modifier.size(24.dp))
                    else IconButton(onClick = { shareMenu = true }) { Icon(Icons.Filled.Share, "Share") }
                    DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                        DropdownMenuItem(text = { Text("Share") }, onClick = {
                            shareMenu = false
                            scope.launch { sharing = true; runCatching { sharer.shareFull(current) }; sharing = false }
                        })
                        DropdownMenuItem(text = { Text("Share as text") }, onClick = { shareMenu = false; sharer.shareText(current) })
                    }
                }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
            },
        )
    }) { pad ->
        val it = item ?: return@Scaffold
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val d = it.diagnosis
            if (showFollowUp) FollowUpBanner(onGone = { vm.resolve(true) }, onStill = { vm.resolve(false) })
            if (it.status == Status.DONE && d != null) {
                DiagnosisView(d, it.checked, vm::toggleCheck, it.ctx.where)
                FixStatusView(it.fixStatus, onFixed = vm::markFixed, onUndo = vm::undoFixed,
                    onRecordAgain = { vm.recordAgain(onRecordAgain) })
            } else NotAnalysed(it, busy, retryError, vm::onRetry, onSettings)
            if (it.fixStatus != FixStatus.FIXED) OutlinedButton(onClick = { vm.recordAgain(onRecordAgain) },
                modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Record again") }
            PlayRow(it, c.player)
            ContextView(it)
            Text(DISCLAIMER, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this recording?") },
        text = { Text("The sound and its result will be removed.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; c.player.stop(); vm.delete(onBack) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
fun SeverityBanner(d: Diagnosis) {
    Card(colors = CardDefaults.cardColors(containerColor = d.severity.color()), modifier = Modifier.fillMaxWidth()) {
        Text(d.severity.label, style = MaterialTheme.typography.headlineMedium, color = Color.Black,
            modifier = Modifier.padding(20.dp))
    }
}

@Composable
private fun DiagnosisView(d: Diagnosis, checked: Set<Int>, onToggle: (Int) -> Unit, where: Where?) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
    SeverityBanner(d)
    d.provider?.let {
        Text(if (it.startsWith("Asked")) it else "Analysed by $it", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    d.notes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (d.summary.isNotBlank()) Text(d.summary, style = MaterialTheme.typography.bodyLarge)
    Text("Likely causes", style = MaterialTheme.typography.titleMedium)
    d.causes.forEachIndexed { i, cause ->
        val type = cause.resolvedType()
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FaultThumb(type, onClick = { open = i })
                    Column(Modifier.weight(1f)) {
                        Text("${i + 1}. ${cause.name}", style = MaterialTheme.typography.titleMedium)
                        Text("${(cause.confidence * 100).toInt()}% · tap the picture to see it", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (cause.agreedBy.isNotEmpty()) Text(
                            cause.agreedBy.joinToString("  ") { "$it ✓" } + "  (${cause.agreedBy.size} of ${d.opinions.size.coerceAtLeast(cause.agreedBy.size)})",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                LinearProgressIndicator(progress = { cause.confidence }, modifier = Modifier.fillMaxWidth().height(10.dp))
                if (cause.reason.isNotBlank()) Text(cause.reason, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    open?.let { i ->
        d.causes.getOrNull(i)?.let { cause ->
            val type = cause.resolvedType()
            FaultDetailDialog(cause.name, type, FaultCatalog.areaFor(type, where), onDismiss = { open = null })
        }
    }
    if (d.opinions.isNotEmpty()) {
        Text("What each AI said", style = MaterialTheme.typography.titleMedium)
        d.opinions.forEach { o ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(o.provider, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(o.severity.label, color = o.severity.color(), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (o.summary.isNotBlank()) Text(o.summary, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    o.topCauses.forEachIndexed { k, name -> Text("${k + 1}. $name", style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
    if (d.nextChecks.isNotEmpty()) {
        Text("What to check next", style = MaterialTheme.typography.titleMedium)
        d.nextChecks.forEachIndexed { i, check ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onToggle(i) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = i in checked, onCheckedChange = { onToggle(i) })
                Text(check, style = MaterialTheme.typography.bodyLarge,
                    color = if (i in checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun FollowUpBanner(onGone: () -> Unit, onStill: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Did the noise go away?", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onGone, modifier = Modifier.weight(1f).height(56.dp)) { Text("Yes, it's gone") }
                OutlinedButton(onClick = onStill, modifier = Modifier.weight(1f).height(56.dp)) { Text("Still there") }
            }
        }
    }
}

@Composable
private fun FixStatusView(status: FixStatus, onFixed: () -> Unit, onUndo: () -> Unit, onRecordAgain: () -> Unit) {
    Text("Status: " + status.label(), style = MaterialTheme.typography.titleMedium)
    when (status) {
        FixStatus.OPEN -> Button(onClick = onFixed, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Mark as fixed") }
        FixStatus.FIXED -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRecordAgain, modifier = Modifier.weight(1f).height(56.dp)) { Text("Record again to confirm") }
            OutlinedButton(onClick = onUndo, modifier = Modifier.height(56.dp)) { Text("Undo") }
        }
        FixStatus.CONFIRMED -> Unit
    }
}

@Composable
private fun NotAnalysed(item: RecordingItem, busy: Boolean, retryError: DiagnosisError?, onRetry: () -> Unit, onSettings: () -> Unit) {
    val error = retryError ?: item.error
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(error?.let { ErrorText.of(it, item.errorProvider) } ?: "This recording hasn't been analysed yet.", style = MaterialTheme.typography.titleMedium,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (error != null) item.errorNotes.forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(32.dp)); Text("Listening…")
            } else Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(if (item.status == Status.PENDING) "Analyse" else "Try again")
            }
            if (error is DiagnosisError.NoApiKey || error is DiagnosisError.BadApiKey || error is DiagnosisError.ModelNotFound || error is DiagnosisError.ClipUnreadable) {
                OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Open Settings") }
            }
        }
    }
}

@Composable
fun PlayRow(item: RecordingItem, player: AudioPlayer) {
    val playing by player.nowPlaying.collectAsStateWithLifecycle()
    val isThis = playing == item.audioFile
    OutlinedButton(
        onClick = { if (isThis) player.stop() else runCatching { player.play(item.audioFile) } },
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Icon(if (isThis) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
        Text(if (isThis) "  Stop" else "  Play recording (${item.durationMs / 1000}s)")
    }
}

@Composable
private fun ContextView(item: RecordingItem) {
    val lines = listOf("Recorded: " + formatDate(item.createdAt)) + item.ctx.describe()
    lines.forEach { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
}
