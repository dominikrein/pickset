package app.twinpic.ui

import java.time.ZoneOffset
import java.time.Instant
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import app.twinpic.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
import app.twinpic.AppViewModel
import app.twinpic.DayStats
import app.twinpic.data.Day
import java.time.LocalDate

@Composable
fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    val short = localizedFormat("dMMM").format(date)
    return when (date) {
        today -> stringResource(R.string.today_label, short)
        today.minusDays(1) -> stringResource(R.string.yesterday_label, short)
        else -> if (date.year == today.year) short else localizedFormat("dMMMyyyy").format(date)
    }
}

@Composable
private fun statusText(stats: DayStats?): String = when {
    stats == null -> stringResource(R.string.status_sorting)
    stats.totalSets == 0 -> stringResource(R.string.status_no_duplicates)
    stats.openSets == 0 -> stringResource(R.string.status_done)
    else -> pluralStringResource(R.plurals.collections_left, stats.openSets, stats.openSets)
}

@Composable
fun albumsLabel(count: Int?) =
    if (count == null) stringResource(R.string.all_albums) else pluralStringResource(R.plurals.albums_count, count, count)

@Composable
fun DaysScreen(vm: AppViewModel, onMorePhotos: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Twinpic", fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(Panel)
                    .clickable { vm.openAlbums() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TwinpicIcons.Album, contentDescription = null, tint = Coral, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(albumsLabel(vm.albumFilter?.size), fontSize = 14.sp)
            }
            IconButton(onClick = vm::openSettings) {
                Icon(TwinpicIcons.Settings, contentDescription = stringResource(R.string.settings))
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
                Text(stringResource(R.string.partial_access), modifier = Modifier.weight(1f), fontSize = 14.sp)
                Text(stringResource(R.string.share_more), color = Coral, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        when {
            vm.loadingDays && vm.days.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Coral)
            }
            vm.days.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(stringResource(R.string.no_photos_in_albums), color = Muted)
            }
            vm.dateRange == null && vm.days.all { vm.hasNoDuplicates(it) } -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(stringResource(R.string.no_duplicates_found), color = Muted)
            }
            else -> {
                FilterRow(vm)
                val today = LocalDate.now()
                val visible = vm.visibleDays()
                val (recent, earlier) = visible.partition { it.date == today }
                if (visible.isEmpty()) {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text(stringResource(R.string.no_days_in_range), color = Muted)
                    }
                    return@Column
                }
                // One column on phones, more on tablets and in landscape.
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 340.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val sections = listOf(
                        Triple("h-today", R.string.section_today, recent),
                        Triple("h-earlier", R.string.section_earlier, earlier),
                    ).let { if (vm.oldestFirst) it.reversed() else it }
                    for ((key, title, list) in sections) {
                        if (list.isEmpty()) continue
                        item(key = key, span = { GridItemSpan(maxLineSpan) }) { SectionHeader(stringResource(title)) }
                        items(list, key = { it.date.toEpochDay() }) { DayCard(vm, it) }
                    }
                }
            }
        }
    }
}

/** Order and period of the day list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterRow(vm: AppViewModel) {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip(stringResource(if (vm.oldestFirst) R.string.sort_oldest else R.string.sort_newest), active = false) {
            vm.chooseOldestFirst(!vm.oldestFirst)
        }
        val range = vm.dateRange
        if (range == null) {
            Chip(stringResource(R.string.date_range), active = false) { picking = true }
        } else {
            val format = localizedFormat("dMMMyyyy")
            Chip("${format.format(range.start)} – ${format.format(range.endInclusive)}", active = true) { picking = true }
            Chip(stringResource(R.string.date_range_clear), active = false) { vm.dateRange = null }
        }
    }
    if (picking) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = vm.dateRange?.start?.toUtcMillis(),
            initialSelectedEndDateMillis = vm.dateRange?.endInclusive?.toUtcMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = state.selectedStartDateMillis?.toLocalDate()
                        val end = state.selectedEndDateMillis?.toLocalDate() ?: start
                        if (start != null && end != null) vm.dateRange = start..end
                        picking = false
                    },
                    enabled = state.selectedStartDateMillis != null,
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DateRangePicker(
                state = state,
                title = { Text(stringResource(R.string.choose_period), modifier = Modifier.padding(start = 24.dp, top = 16.dp)) },
                showModeToggle = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDate() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun Chip(text: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 14.sp,
        color = if (active) Coral else TextPrimary,
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(if (active) Coral.copy(alpha = 0.16f) else Panel)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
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
                        Text(stringResource(if (done) R.string.view else R.string.continue_action), color = Coral, fontSize = 13.sp)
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
