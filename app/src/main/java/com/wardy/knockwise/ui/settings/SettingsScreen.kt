package com.wardy.knockwise.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wardy.knockwise.ai.AiProvider
import com.wardy.knockwise.ui.common.appContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, notice: String? = null) {
    val c = appContainer()
    val vm: SettingsViewModel = viewModel(factory = viewModelFactory { initializer { SettingsViewModel(c.apiKeyStore, c.settings) { p -> c.router.check(p) } } })
    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    var seconds by remember { mutableFloatStateOf(20f) }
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
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            Text("AI service", style = MaterialTheme.typography.titleLarge)
            Text("Pick the AI that listens to your recordings. Tap one to add its key.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            AiProvider.entries.forEach { p ->
                // Open the default AI's card on first visit if it has no key yet (once keys have loaded).
                val isOpen = expanded == p.name || (expanded == null && loaded && state.defaultProvider == p && p !in state.keyed)
                ProviderCard(
                    provider = p,
                    selected = state.defaultProvider == p,
                    hasKey = p in state.keyed,
                    model = state.models[p] ?: p.defaultModel,
                    expanded = isOpen,
                    onSelect = { vm.onSelectProvider(p) },
                    onToggle = { expanded = if (isOpen) "" else p.name },
                    onSaveKey = { vm.onSaveKey(p, it) },
                    onSaveModel = { vm.onSaveModel(p, it) },
                    testing = testing == p,
                    onTest = { vm.onTest(p) },
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Ask all AIs", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Send each recording to every AI you've added a key for (${state.keyed.size} now) and show where they agree. Uses each service's credits.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(checked = state.askAll, onCheckedChange = vm::onSetAskAll)
            }

            HorizontalDivider()
            Text("Recording length: ${seconds.roundToInt()} seconds", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = seconds, onValueChange = { seconds = it }, valueRange = 5f..30f, steps = 24,
                onValueChangeFinished = { vm.onSetMaxSeconds(seconds.roundToInt()) },
            )
        }
    }
}

@Composable
private fun ProviderCard(
    provider: AiProvider, selected: Boolean, hasKey: Boolean, model: String, expanded: Boolean,
    onSelect: () -> Unit, onToggle: () -> Unit, onSaveKey: (String) -> Unit, onSaveModel: (String) -> Unit,
    testing: Boolean, onTest: () -> Unit,
) {
    val uri = LocalUriHandler.current
    var keyText by remember(provider) { mutableStateOf("") }
    var modelText by remember(provider, model) { mutableStateOf(model) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
            ) {
                RadioButton(selected = selected, onClick = null)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(provider.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        (if (provider.hears) "Listens to the recording" else "Looks at a picture of the sound") +
                            " · " + (if (hasKey) "Key saved ✓" else "No key"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onToggle) { Text(if (expanded) "Hide" else "Set up") }
            }
            if (expanded) {
                OutlinedTextField(
                    value = keyText, onValueChange = { keyText = it }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                    label = { Text("${provider.displayName} API key") },
                    placeholder = { Text(if (hasKey) "Paste a new key to replace" else "Paste your key") },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onSaveKey(keyText); keyText = "" }, enabled = keyText.isNotBlank(),
                        modifier = Modifier.height(56.dp)) { Text("Save key") }
                    OutlinedButton(onClick = { onSaveKey("") }, enabled = hasKey, modifier = Modifier.height(56.dp)) { Text("Clear") }
                }
                Text("Get a ${provider.displayName} key", color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { uri.openUri(provider.keyUrl) }.padding(vertical = 8.dp))
                OutlinedTextField(value = modelText, onValueChange = { modelText = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), label = { Text("Model (default ${provider.defaultModel})") })
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { onSaveModel(modelText) }, modifier = Modifier.height(48.dp)) { Text("Save model") }
                    Button(onClick = onTest, enabled = hasKey && !testing, modifier = Modifier.height(48.dp)) {
                        Text(if (testing) "Testing…" else "Test connection")
                    }
                }
            }
        }
    }
}
