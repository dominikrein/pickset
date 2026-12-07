package app.twinpic.ui

import android.text.format.Formatter
import app.twinpic.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.twinpic.AppViewModel
import app.twinpic.CrashReporter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.twinpic.PickMode

@Composable
fun SettingsScreen(vm: AppViewModel) {
    BackHandler { vm.backToDays() }
    val context = LocalContext.current
    var crashReport by remember { mutableStateOf(CrashReporter.pending(context)) }
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings), null, null, vm::backToDays)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionLabel(stringResource(R.string.settings_tap))
            ModeOption(
                icon = TwinpicIcons.Cross,
                color = Reject,
                title = stringResource(R.string.mode_reject_title),
                text = stringResource(R.string.mode_reject_text),
                selected = vm.pickMode == PickMode.REJECT,
            ) { vm.choosePickMode(PickMode.REJECT) }
            ModeOption(
                icon = TwinpicIcons.Check,
                color = Coral,
                title = stringResource(R.string.keep),
                text = stringResource(R.string.mode_keep_text),
                selected = vm.pickMode == PickMode.KEEP,
            ) { vm.choosePickMode(PickMode.KEEP) }
            Spacer(Modifier.size(6.dp))
            SectionLabel(stringResource(R.string.settings_minimap))
            Segmented(
                items = listOf(Segment(stringResource(R.string.left)), Segment(stringResource(R.string.right))),
                selected = if (vm.minimapRight) 1 else 0,
            ) { vm.chooseMinimapRight(it == 1) }
            Spacer(Modifier.size(6.dp))
            SectionLabel(stringResource(R.string.photos))
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Panel)
                    .clickable { vm.openAlbums() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TwinpicIcons.Album, contentDescription = null, tint = Coral, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text(stringResource(R.string.albums), fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(
                    vm.albumFilter?.size?.let { pluralStringResource(R.plurals.albums_count, it, it) }
                        ?: stringResource(R.string.all),
                    color = Muted,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.size(6.dp))
            SectionLabel(stringResource(R.string.stats_title))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(vertical = 4.dp),
            ) {
                StatLine(stringResource(R.string.stats_freed), Formatter.formatShortFileSize(context, vm.stats.freedBytes))
                StatLine(stringResource(R.string.stats_trashed), vm.stats.trashedPhotos.toString())
                StatLine(stringResource(R.string.stats_collections), vm.stats.reviewedCollections.toString())
            }
            crashReport?.let { report ->
                Spacer(Modifier.size(6.dp))
                SectionLabel(stringResource(R.string.help))
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Panel)
                        .clickable {
                            context.startActivity(CrashReporter.shareIntent(context, report))
                            CrashReporter.discard(context)
                            crashReport = null
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.send_last_crash), fontSize = 16.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
}

@Composable
private fun ModeOption(
    icon: ImageVector,
    color: Color,
    title: String,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(Panel)
            .border(if (selected) 2.dp else 0.dp, if (selected) color else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(text, color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}
