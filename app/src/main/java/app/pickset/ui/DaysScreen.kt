package app.pickset.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pickset.AppViewModel
import app.pickset.DayStats
import app.pickset.data.Day
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SHORT_DATE = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
private val SHORT_DATE_YEAR = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN)

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Heute · ${SHORT_DATE.format(date)}"
        today.minusDays(1) -> "Gestern · ${SHORT_DATE.format(date)}"
        else -> if (date.year == today.year) SHORT_DATE.format(date) else SHORT_DATE_YEAR.format(date)
    }
}

private fun statusText(stats: DayStats?): String = when {
    stats == null -> "Wird sortiert …"
    stats.totalSets == 0 -> "Keine Dubletten"
    stats.openSets == 0 -> "Fertig"
    stats.openSets == 1 -> "Noch 1 Kollektion"
    else -> "Noch ${stats.openSets} Kollektionen"
}

private fun albumsLabel(count: Int?) = when (count) {
    null -> "Alle Alben"
    1 -> "1 Album"
    else -> "$count Alben"
}

@Composable
fun DaysScreen(vm: AppViewModel, onMorePhotos: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pickset", fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(Panel)
                    .clickable { vm.openAlbums() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PicksetIcons.Album, contentDescription = null, tint = Coral, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(albumsLabel(vm.albumFilter?.size), fontSize = 14.sp)
            }
            IconButton(onClick = vm::openSettings) {
                Icon(PicksetIcons.Settings, contentDescription = "Einstellungen")
            }
        }
        if (onMorePhotos != null) {
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Coral.copy(alpha = 0.16f))
                    .clickable(onClick = onMorePhotos)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Nur ausgewählte Fotos freigegeben", modifier = Modifier.weight(1f), fontSize = 14.sp)
                Text("Mehr freigeben", color = Coral, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        when {
            vm.loadingDays && vm.days.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Coral)
            }
            vm.days.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("Keine Fotos in den gewählten Alben", color = Muted)
            }
            vm.days.all { vm.hasNoDuplicates(it) } -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("Keine Dubletten gefunden", color = Muted)
            }
            else -> {
                val today = LocalDate.now()
                val (recent, earlier) = vm.days.filterNot { vm.hasNoDuplicates(it) }.partition { it.date == today }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (recent.isNotEmpty()) {
                        item(key = "h-today") { SectionHeader("HEUTE") }
                        items(recent, key = { it.date.toEpochDay() }) { DayCard(vm, it) }
                    }
                    if (earlier.isNotEmpty()) {
                        item(key = "h-earlier") { SectionHeader("FRÜHERE TAGE") }
                        items(earlier, key = { it.date.toEpochDay() }) { DayCard(vm, it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        color = Muted,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun DayCard(vm: AppViewModel, day: Day) {
    val idsKey = remember(day) { day.photos.map { it.id }.hashCode() }
    DisposableEffect(day.date, idsKey) {
        vm.ensureSets(day)
        onDispose { vm.releaseSets(day) }
    }
    val stats = vm.stats(day)
    val done = stats != null && stats.openSets == 0
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(Panel)
            .border(1.5.dp, Outline, shape)
            .clickable { vm.openDay(day) }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumbnail(day.photos.last(), Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            // Date and action share the first row so the status below gets the full width.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dayLabel(day.date),
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (stats != null && stats.totalSets > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(Coral.copy(alpha = 0.16f))
                            .clickable { vm.openDay(day, fromStart = done) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(if (done) "Ansehen" else "Weiterpicken", color = Coral, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = {
                    when {
                        stats == null -> 0f
                        stats.totalSets == 0 -> 1f
                        else -> (stats.totalSets - stats.openSets).toFloat() / stats.totalSets
                    }
                },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                color = Coral,
                trackColor = Track,
                strokeCap = StrokeCap.Round,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                statusText(stats),
                color = if (done) Muted else Coral,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
