package com.wardy.knockwise.ui.common

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wardy.knockwise.AppContainer
import com.wardy.knockwise.KnockwiseApp
import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.data.db.FixStatus
import com.wardy.knockwise.ui.theme.color
import java.text.DateFormat
import java.util.Date

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as KnockwiseApp).container

fun formatDate(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

fun FixStatus.label(): String = when (this) {
    FixStatus.OPEN -> "Open"
    FixStatus.FIXED -> "Fixed"
    FixStatus.CONFIRMED -> "Confirmed ✓"
}

@Composable
fun SeverityDot(item: RecordingItem, modifier: Modifier = Modifier) {
    val c = item.diagnosis?.severity?.color() ?: MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.size(16.dp).background(c, CircleShape))
}

@Composable
fun RecordingRow(item: RecordingItem, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SeverityDot(item)
            Spacer(Modifier.width(16.dp))
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    formatDate(item.createdAt) + " · " + (item.durationMs / 1000) + "s" +
                        (if (item.diagnosis != null) " · " + item.fixStatus.label() else ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trailing()
        }
    }
}
