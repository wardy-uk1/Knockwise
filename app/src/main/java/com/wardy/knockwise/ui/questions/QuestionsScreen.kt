package com.wardy.knockwise.ui.questions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wardy.knockwise.model.ChangesWith
import com.wardy.knockwise.model.When
import com.wardy.knockwise.model.Where
import com.wardy.knockwise.ui.common.appContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuestionsScreen(onStart: () -> Unit, onBack: () -> Unit) {
    val draft = appContainer().draft
    val vm: QuestionsViewModel = viewModel(factory = viewModelFactory { initializer { QuestionsViewModel(draft) } })
    val ctx by vm.state.collectAsStateWithLifecycle()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("About the noise") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("All optional — answers help the AI narrow it down.", color = MaterialTheme.colorScheme.onSurfaceVariant)

            Section("Where is it coming from?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Where.entries.forEach { w -> BigChip(w.label, ctx.where == w) { vm.selectWhere(w) } }
            }
            Section("When do you hear it?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                When.entries.forEach { w -> BigChip(w.label, w in ctx.whenHeard) { vm.toggleWhen(w) } }
            }
            Section("Does it change with…")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChangesWith.entries.forEach { c -> BigChip(c.label, ctx.changesWith == c) { vm.selectChangesWith(c) } }
            }
            Section("Anything else?")
            OutlinedTextField(
                value = ctx.note, onValueChange = vm::setNote, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("e.g. only when warm, 2014 Ford S-Max diesel") }, minLines = 2,
            )
            Button(onClick = { vm.confirm(); onStart() }, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Start recording")
            }
            TextButton(onClick = { vm.skip(); onStart() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Skip questions")
            }
        }
    }
}

@Composable
private fun Section(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun BigChip(label: String, selected: Boolean, onClick: () -> Unit) =
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        modifier = Modifier.height(48.dp))
