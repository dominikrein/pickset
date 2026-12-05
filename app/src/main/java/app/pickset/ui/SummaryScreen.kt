package app.pickset.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pickset.AppViewModel
import app.pickset.data.Day
import app.pickset.data.Photo

@Composable
fun SummaryScreen(vm: AppViewModel, day: Day) {
    BackHandler { vm.backToDays() }
    val summary = remember(day, vm.storeVersion) { vm.summary(day) }
    val trashLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK) vm.onTrashed() else vm.onTrashCancelled()
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(DAY_FORMAT.format(day.date), null, null, vm::backToDays, onUndo = if (vm.canUndo) vm::undo else null)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (vm.sets.isEmpty()) {
                Text("An diesem Tag gibt es keine ähnlichen Fotos.", color = Muted)
            } else {
                StatRow("Kollektionen", vm.sets.size)
            }
            StatRow("Behalten", summary.picks.size)
            StatRow("Aussortiert", summary.rejects.size)
            PhotoRow("Aussortiert", summary.rejects, dimmed = true)
            PhotoRow("Behalten", summary.picks, dimmed = false)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (summary.rejects.isNotEmpty()) {
                Text(
                    "Behaltene Fotos bleiben, wo sie sind. Aussortierte lassen sich 30 Tage lang " +
                        "aus dem Papierkorb wiederherstellen.",
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Button(
                onClick = {
                    vm.trashRequest(day)?.let {
                        try {
                            trashLauncher.launch(IntentSenderRequest.Builder(it).build())
                        } catch (e: Exception) {
                            vm.onTrashCancelled()
                        }
                    }
                },
                enabled = summary.rejects.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(PicksetIcons.Trash, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    when (summary.rejects.size) {
                        0 -> "Nichts aussortiert"
                        1 -> "1 Foto in den Papierkorb"
                        else -> "${summary.rejects.size} Fotos in den Papierkorb"
                    },
                )
            }
            if (vm.sets.isNotEmpty()) {
                TextButton(onClick = { vm.openDay(day, fromStart = true) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Kollektionen erneut durchgehen")
                }
            }
        }
    }
}

@Composable
private fun PhotoRow(title: String, photos: List<Photo>, dimmed: Boolean) {
    if (photos.isEmpty()) return
    Text(title, fontWeight = FontWeight.SemiBold)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(photos, key = { it.id }) {
            Thumbnail(
                it,
                Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).then(if (dimmed) Modifier.alpha(0.55f) else Modifier),
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: Int) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Muted)
        Spacer(Modifier.weight(1f))
        Text(value.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
