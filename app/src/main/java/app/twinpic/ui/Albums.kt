package app.twinpic.ui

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.twinpic.AppViewModel
import app.twinpic.data.Album

/**
 * Album choice with local state: starts from the saved choice (or camera folders) once albums are loaded.
 * Returns the current selection, null while loading.
 */
@Composable
fun rememberAlbumSelection(vm: AppViewModel): Pair<Set<Long>?, (Set<Long>) -> Unit> {
    var selection by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    LaunchedEffect(vm.albums) {
        if (selection == null && vm.albums.isNotEmpty()) {
            val saved = vm.albumFilter
            selection = (saved?.takeIf { s -> vm.albums.any { it.id in s } } ?: vm.defaultAlbums(vm.albums)).toList()
        }
    }
    return selection?.toSet() to { selection = it.toList() }
}

/** Selectable list of albums with cover, name and photo count. */
@Composable
fun AlbumList(albums: List<Album>, selected: Set<Long>, onChange: (Set<Long>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        albums.forEach { album ->
            val isSelected = album.id in selected
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Panel)
                    .clickable { onChange(if (isSelected) selected - album.id else selected + album.id) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Thumbnail(album.cover, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(album.name, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        pluralStringResource(R.plurals.photos_count, album.count, album.count),
                        color = Muted,
                        fontSize = 14.sp,
                    )
                }
                CheckCircle(isSelected)
            }
        }
    }
}

@Composable
private fun CheckCircle(selected: Boolean) {
    Box(
        Modifier.size(26.dp)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(Coral) else Modifier.border(2.dp, Outline, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(TwinpicIcons.Check, contentDescription = stringResource(R.string.selected), tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** Changes the album choice later, reached from the day list. */
@Composable
fun AlbumsScreen(vm: AppViewModel) {
    BackHandler { vm.backToDays() }
    val (selection, setSelection) = rememberAlbumSelection(vm)
    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.albums), null, null, vm::backToDays)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.albums_hint),
                color = Muted,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
            )
            when {
                vm.loadingAlbums && vm.albums.isEmpty() -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                    CircularProgressIndicator(color = Coral)
                }
                vm.albums.isEmpty() -> Text(stringResource(R.string.no_albums), color = Muted)
                selection != null -> AlbumList(vm.albums, selection, setSelection)
            }
        }
        Button(
            onClick = {
                selection?.let { vm.setAlbums(it) }
                vm.backToDays()
            },
            enabled = !selection.isNullOrEmpty(),
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) { FitText(albumButtonLabel(selection), 14.sp) }
    }
}

@Composable
fun albumButtonLabel(selection: Set<Long>?): String {
    val n = selection?.size ?: 0
    return if (n == 0) stringResource(R.string.choose_one_album) else pluralStringResource(R.plurals.use_albums, n, n)
}

