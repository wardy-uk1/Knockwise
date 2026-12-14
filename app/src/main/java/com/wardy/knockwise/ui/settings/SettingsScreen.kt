package com.wardy.knockwise.ui.settings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wardy.knockwise.ui.common.appContainer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, notice: String? = null) {
    val c = appContainer()
    val vm: SettingsViewModel = viewModel(factory = viewModelFactory { initializer { SettingsViewModel(c.apiKeyStore, c.settings) } })
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var keyText by remember { mutableStateOf("") }
    var modelText by remember { mutableStateOf("") }
    var seconds by remember { mutableFloatStateOf(20f) }
    LaunchedEffect(state.modelName) { if (modelText.isEmpty()) modelText = state.modelName }
    LaunchedEffect(state.maxSeconds) { seconds = state.maxSeconds.toFloat() }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Settings") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            notice?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium) }
            Text("Gemini API key", style = MaterialTheme.typography.titleMedium)
            Text(if (state.hasKey) "Key saved ✓" else "No key yet",
                color = if (state.hasKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            OutlinedTextField(
                value = keyText, onValueChange = { keyText = it }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (state.hasKey) "Paste a new key to replace" else "Paste your key") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { scope.launch { vm.saveKey(keyText); keyText = "" } }, enabled = keyText.isNotBlank(),
                    modifier = Modifier.height(56.dp)) { Text("Save key") }
                OutlinedButton(onClick = { scope.launch { vm.saveKey("") } }, enabled = state.hasKey,
                    modifier = Modifier.height(56.dp)) { Text("Clear") }
            }
            TextButton(onClick = { uri.openUri("https://aistudio.google.com/apikey") }) {
                Text("Get a free key at aistudio.google.com")
            }
            HorizontalDivider()
            Text("Gemini model", style = MaterialTheme.typography.titleMedium)
            Text("Leave as gemini-flash-latest to always use Google's newest Flash model.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = modelText, onValueChange = { modelText = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { scope.launch { vm.saveModel(modelText) } }, modifier = Modifier.height(56.dp)) { Text("Save model") }
            HorizontalDivider()
            Text("Recording length: ${seconds.roundToInt()} seconds", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = seconds, onValueChange = { seconds = it }, valueRange = 5f..30f, steps = 24,
                onValueChangeFinished = { scope.launch { vm.setMaxSeconds(seconds.roundToInt()) } },
            )
        }
    }
}
