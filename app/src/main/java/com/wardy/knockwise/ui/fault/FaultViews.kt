package com.wardy.knockwise.ui.fault

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wardy.knockwise.fault.CarArea
import com.wardy.knockwise.fault.FaultAnimations
import com.wardy.knockwise.fault.FaultCatalog
import com.wardy.knockwise.fault.FaultType
import com.wardy.knockwise.fault.LocationMap

@Composable
private fun loopProgress(millis: Int, label: String): State<Float> =
    rememberInfiniteTransition(label = label)
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart), label = label)

/** Looping fault animation at any size. */
@Composable
fun FaultAnimation(type: FaultType, modifier: Modifier = Modifier) {
    val t = loopProgress(FaultAnimations.loopMillis(type), "fault-${type.name}")
    Canvas(modifier.semantics { contentDescription = FaultCatalog.info(type).title + " animation" }) {
        // Read the animated value only here, in the draw phase, so frames redraw without recomposing.
        ComposeSketch.draw(this) { FaultAnimations.draw(type, it, t.value) }
    }
}

/** Small looping thumbnail for a cause card; tap to open the detail view. */
@Composable
fun FaultThumb(type: FaultType, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FaultAnimation(type, modifier.size(72.dp).clip(RoundedCornerShape(12.dp))
        .clickable(onClickLabel = "Show how this fault works", role = Role.Button, onClick = onClick))
}

@Composable
private fun LocationOutline(area: CarArea, modifier: Modifier = Modifier) {
    val t = loopProgress(1600, "map")
    Canvas(modifier.semantics { contentDescription = "Location on the car" }) {
        ComposeSketch.draw(this) { LocationMap.draw(it, area, t.value) }
    }
}

/** Full-screen explanation of one cause: animation, location, why, how to check. */
@Composable
fun FaultDetailDialog(causeName: String, type: FaultType, area: CarArea, onDismiss: () -> Unit) {
    val info = FaultCatalog.info(type)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(causeName, style = MaterialTheme.typography.titleLarge)
                if (!info.title.equals(causeName, ignoreCase = true) && type != FaultType.OTHER) {
                    Text(info.title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }
                FaultAnimation(type, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)))
                Text("Where it is", style = MaterialTheme.typography.titleMedium)
                LocationOutline(area, Modifier.fillMaxWidth(0.6f).aspectRatio(1f).align(Alignment.CenterHorizontally))
                Text("Location is approximate — layouts vary between cars.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Text("Why it sounds like this", style = MaterialTheme.typography.titleMedium)
                Text(info.why, style = MaterialTheme.typography.bodyLarge)
                Text("How to check it", style = MaterialTheme.typography.titleMedium)
                Text(info.check, style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Close") }
            }
        }
    }
}
