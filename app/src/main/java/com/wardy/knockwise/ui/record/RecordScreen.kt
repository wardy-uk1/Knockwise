package com.wardy.knockwise.ui.record

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wardy.knockwise.ui.common.appContainer
import com.wardy.knockwise.ui.theme.DangerRed

/** Where to go once the recording attempt has an outcome. */
sealed interface RecordOutcome {
    data class Open(val id: Long) : RecordOutcome
    data class OpenThenSettings(val id: Long, val notice: String) : RecordOutcome
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(onOutcome: (RecordOutcome) -> Unit, onBack: () -> Unit) {
    val c = appContainer()
    val vm: RecordViewModel = viewModel(factory = viewModelFactory {
        initializer { RecordViewModel(c.recorder, c.recordings, c.settings, { c.router.missingKey() }, c.draft, c.cacheDir) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    fun hasMic() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var micGranted by remember { mutableStateOf(hasMic()) }
    var permanentlyDenied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        permanentlyDenied = !granted && (context as? Activity)?.let {
            !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
        } == true
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            // Rotation also stops the screen briefly; only a real trip to the background ends the recording.
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && (context as? Activity)?.isChangingConfigurations != true) {
                vm.onBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val busy = state is RecordUiState.Saving || state is RecordUiState.Analysing
    val leave = {
        if (busy) android.widget.Toast.makeText(context, "Recording saved — find it in History", android.widget.Toast.LENGTH_LONG).show()
        onBack()
    }
    androidx.activity.compose.BackHandler(enabled = busy) { leave() }

    LaunchedEffect(state) {
        when (val s = state) {
            is RecordUiState.Done -> onOutcome(RecordOutcome.Open(s.id))
            is RecordUiState.Error -> onOutcome(RecordOutcome.Open(s.id))
            is RecordUiState.NeedsKey -> onOutcome(RecordOutcome.OpenThenSettings(s.id, com.wardy.knockwise.ui.result.ErrorText.of(com.wardy.knockwise.ai.DiagnosisError.NoApiKey, s.provider)))
            else -> Unit
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Record") },
            navigationIcon = { IconButton(onClick = leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            if (!micGranted) {
                Text("Knockwise needs the microphone to hear the noise.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                if (permanentlyDenied) {
                    Text("Microphone access is turned off. Turn it on in the app's settings.", textAlign = TextAlign.Center)
                    Button(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                    }, modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("Open settings") }
                    OutlinedButton(onClick = { micGranted = hasMic() }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("I've turned it on") }
                } else {
                    Button(onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("Allow microphone") }
                }
                return@Column
            }

            when (val s = state) {
                is RecordUiState.Recording -> {
                    Text(fmt(s.elapsedMs) + " / " + fmt(s.maxSeconds * 1000L), style = MaterialTheme.typography.headlineMedium)
                    LinearProgressIndicator(progress = { s.level }, modifier = Modifier.fillMaxWidth().height(24.dp))
                    LinearProgressIndicator(
                        progress = { (s.elapsedMs / (s.maxSeconds * 1000f)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    BigRoundButton("Stop", Icons.Filled.Stop, DangerRed) { vm.stop() }
                }
                RecordUiState.Saving, is RecordUiState.Analysing, is RecordUiState.Done, is RecordUiState.Error, is RecordUiState.NeedsKey -> {
                    CircularProgressIndicator(Modifier.size(72.dp))
                    Text(if (s is RecordUiState.Saving) "Saving…" else "Listening to your recording…", style = MaterialTheme.typography.titleMedium)
                }
                RecordUiState.TooShort -> {
                    Text("Record at least 3 seconds", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    BigRoundButton("Try again", Icons.Filled.Mic) { vm.start() }
                }
                RecordUiState.Interrupted -> {
                    Text("Recording stopped because you left the app. Tap to try again.",
                        style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    BigRoundButton("Start", Icons.Filled.Mic) { vm.start() }
                }
                is RecordUiState.Failed -> {
                    Text(s.message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    BigRoundButton("Try again", Icons.Filled.Mic) { vm.start() }
                }
                RecordUiState.Idle -> {
                    Text("Hold the phone near the noise, about a hand's width away, and keep it still.",
                        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    Text("Keep fingers and loose clothing clear of belts, fans and moving parts.",
                        color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                    BigRoundButton("Start", Icons.Filled.Mic) { vm.start() }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun BigRoundButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
                           color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Button(onClick = onClick, shape = CircleShape, modifier = Modifier.size(160.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(56.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun fmt(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }
