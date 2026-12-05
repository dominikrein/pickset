package app.pickset.ui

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
import app.pickset.AppViewModel
import app.pickset.PickMode

@Composable
fun SettingsScreen(vm: AppViewModel) {
    BackHandler { vm.backToDays() }
    Column(Modifier.fillMaxSize()) {
        TopBar("Einstellungen", null, null, vm::backToDays)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionLabel("Antippen eines Fotos")
            ModeOption(
                icon = PicksetIcons.Cross,
                color = Reject,
                title = "Aussortieren (Standard)",
                text = "Schlechte Fotos antippen, sie bekommen ein rotes X. Alle anderen bleiben.",
                selected = vm.pickMode == PickMode.REJECT,
            ) { vm.choosePickMode(PickMode.REJECT) }
            ModeOption(
                icon = PicksetIcons.Check,
                color = Coral,
                title = "Behalten",
                text = "Die besten Fotos antippen, sie bekommen einen Haken. Alle anderen werden aussortiert.",
                selected = vm.pickMode == PickMode.KEEP,
            ) { vm.choosePickMode(PickMode.KEEP) }
            Spacer(Modifier.size(6.dp))
            SectionLabel("Fotos")
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Panel)
                    .clickable { vm.openAlbums() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PicksetIcons.Album, contentDescription = null, tint = Coral, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text("Alben", fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(
                    when (val n = vm.albumFilter?.size) {
                        null -> "Alle"
                        1 -> "1 Album"
                        else -> "$n Alben"
                    },
                    color = Muted,
                    fontSize = 14.sp,
                )
            }
        }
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
