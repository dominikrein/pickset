package app.twinpic

import android.app.Application
import android.content.IntentSender
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.twinpic.analysis.Analyzer
import app.twinpic.analysis.FaceBox
import app.twinpic.analysis.PhotoAnalysis
import app.twinpic.analysis.groupIntoSets
import app.twinpic.analysis.hit
import app.twinpic.analysis.pickBest
import app.twinpic.data.Album
import app.twinpic.data.Day
import app.twinpic.data.Decision
import app.twinpic.data.DecisionStore
import app.twinpic.data.Photo
import app.twinpic.data.PhotoRepository
import app.twinpic.ui.ZoomMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface Screen {
    data object Days : Screen
    data class Review(val day: Day) : Screen
    data class Summary(val day: Day) : Screen
    data object Albums : Screen
    data object Settings : Screen
}

/** Progress of a day: sets in total and sets with undecided photos. */
data class DayStats(val totalSets: Int, val openSets: Int)

/** What tapping a photo means: mark it as bad (default) or as a keeper. */
enum class PickMode { REJECT, KEEP }

data class DaySummary(val picks: List<Photo>, val rejects: List<Photo>)

private data class UndoEntry(
    val date: LocalDate,
    val setIndex: Int,
    val previous: Map<Long, Decision?>,
    val selection: Set<Long>,
    /** The set had undecided photos, so saving it counted as a reviewed collection. */
    val counted: Boolean,
)

data class Celebration(val photos: Int, val freedBytes: Long)

/** Lifetime numbers shown in the settings. */
data class Stats(val freedBytes: Long, val trashedPhotos: Int, val reviewedCollections: Int)

/** A running grouping of one day into sets. */
private class SetBuild(
    val ids: List<Long>,
    val priority: Boolean,
) {
    lateinit var deferred: Deferred<List<List<Photo>>>
    var started = false
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = PhotoRepository(app)
    private val store = DecisionStore(app)
    private val analyzer = Analyzer(app)

    var days by mutableStateOf<List<Day>>(emptyList()); private set
    var loadingDays by mutableStateOf(false); private set
    var screen by mutableStateOf<Screen>(Screen.Days); private set

    private var loadingSets by mutableStateOf(false)
    var sets by mutableStateOf<List<List<Photo>>>(emptyList()); private set
    var setIndex by mutableIntStateOf(0); private set
    /** Marked photos of the current set: rejects in [PickMode.REJECT], keepers in [PickMode.KEEP]. */
    var selection by mutableStateOf<Set<Long>>(emptySet()); private set
    var bestId by mutableStateOf<Long?>(null); private set
    val analyses = mutableStateMapOf<Long, PhotoAnalysis>()

    /** Sets per day, built in the background for visible days. */
    private val daySets = mutableStateMapOf<LocalDate, List<List<Photo>>>()
    private val daySetIds = HashMap<LocalDate, List<Long>>()
    private val builds = HashMap<LocalDate, SetBuild>()
    private val buildProgress = mutableStateMapOf<LocalDate, Float>()

    /** Background builds run one at a time; the day the user opens skips the queue. */
    private val backgroundBuilds = Semaphore(1)

    // Shared zoom state: every tile of a set shows the same crop.
    var zoomMode by mutableStateOf(ZoomMode.FACE)
    var zoom by mutableFloatStateOf(2f)
    var center by mutableStateOf(Offset(0.5f, 0.5f))

    /** Face picked on the minimap in face mode; tiles follow the face nearest to it. */
    var faceTarget by mutableStateOf<Offset?>(null); private set

    var storeVersion by mutableIntStateOf(0); private set
    var message by mutableStateOf<String?>(null)

    private val prefs = app.getSharedPreferences("app", android.content.Context.MODE_PRIVATE)

    /** Albums the user reviews; null means all (installs from before the album choice). */
    var albumFilter by mutableStateOf(
        prefs.getStringSet(KEY_ALBUMS, null)?.mapNotNull { it.toLongOrNull() }?.toSet(),
    ); private set
    var albums by mutableStateOf<List<Album>>(emptyList()); private set

    var pickMode by mutableStateOf(
        if (prefs.getString(KEY_PICK_MODE, null) == PickMode.KEEP.name) PickMode.KEEP else PickMode.REJECT,
    ); private set
    var loadingAlbums by mutableStateOf(false); private set

    private var currentDay: Day? = null

    /** Date of the opened day, for the title of the collection screen. */
    val currentDate: LocalDate? get() = (screen as? Screen.Review)?.day?.date

    /** Progress 0..1 while the sets of the opened day are being built, null when ready. */
    val preparing: Float?
        get() = if (loadingSets) buildProgress[currentDay?.date] ?: 0f else null

    private var undoEntry by mutableStateOf<UndoEntry?>(null)

    /** The last saved set can be restored (shown as an undo button in the top bar). */
    val canUndo: Boolean get() = undoEntry != null
    private var openJob: Job? = null
    private var analysisJob: Job? = null
    private var pendingTrash: List<Photo> = emptyList()

    fun refresh() {
        viewModelScope.launch {
            loadingDays = true
            val loaded = withContext(Dispatchers.IO) { repo.loadDays(albumFilter) }
            invalidateChangedDays(loaded)
            days = loaded
            loadingDays = false
            pruneStale()
        }
    }

    /** Forgets decisions and hashes of photos deleted outside the app (once per app start). */
    private var pruned = false

    private suspend fun pruneStale() {
        if (pruned) return
        pruned = true
        try {
            val existing = withContext(Dispatchers.IO) { repo.allIds() }
            withContext(Dispatchers.IO) { store.retainOnly(existing) }
            analyzer.pruneHashes(existing)
        } catch (e: Exception) {
            Log.w(TAG, "Pruning stale data failed", e)
        }
    }

    private val statsPrefs = app.getSharedPreferences("stats", android.content.Context.MODE_PRIVATE)

    var stats by mutableStateOf(readStats()); private set

    private fun readStats() = Stats(
        statsPrefs.getLong("freed", 0L),
        statsPrefs.getInt("trashed", 0),
        statsPrefs.getInt("reviewed", 0),
    )

    private fun updateStats(freed: Long = 0L, trashed: Int = 0, reviewed: Int = 0) {
        val s = readStats()
        statsPrefs.edit()
            .putLong("freed", s.freedBytes + freed)
            .putInt("trashed", s.trashedPhotos + trashed)
            .putInt("reviewed", (s.reviewedCollections + reviewed).coerceAtLeast(0))
            .apply()
        stats = readStats()
    }

    /** The last move to the trash, shown as a celebration and then cleared. */
    var celebration by mutableStateOf<Celebration?>(null)

    /** Day list order and an optional period. */
    var oldestFirst by mutableStateOf(prefs.getBoolean(KEY_OLDEST_FIRST, false)); private set
    var dateRange by mutableStateOf<ClosedRange<LocalDate>?>(null)

    fun chooseOldestFirst(value: Boolean) {
        prefs.edit().putBoolean(KEY_OLDEST_FIRST, value).apply()
        oldestFirst = value
    }

    /** Days shown in the list: with duplicates, in the chosen period and order. */
    fun visibleDays(): List<Day> {
        val range = dateRange
        val list = days.filter { !hasNoDuplicates(it) && (range == null || it.date in range) }
        return if (oldestFirst) list.sortedBy { it.date } else list
    }

    /** Drops cached or running groupings of days whose photos changed (new or deleted photos). */
    private fun invalidateChangedDays(loaded: List<Day>) {
        val current = loaded.associate { day -> day.date to day.photos.map { it.id } }
        (daySetIds.keys + builds.keys).toSet().forEach { date ->
            if (daySetIds[date]?.let { it != current[date] } == true) {
                daySetIds.remove(date)
                daySets.remove(date)
            }
            if (builds[date]?.let { it.ids != current[date] } == true) {
                builds.remove(date)?.deferred?.cancel()
            }
        }
    }

    /** Starts building the sets of a visible day in the background, once. */
    fun ensureSets(day: Day) {
        if (!daySets.containsKey(day.date)) setsAsync(day, priority = false)
    }

    /** A day card left the screen: drop its build if it has not started yet. */
    fun releaseSets(day: Day) {
        val build = builds[day.date] ?: return
        if (!build.priority && !build.started) {
            builds.remove(day.date)
            build.deferred.cancel()
        }
    }

    /**
     * Groups a day into sets. Shared between the day list and opening the day, so a day is
     * never hashed twice in parallel. Results are only stored while the build is still current.
     */
    private fun setsAsync(day: Day, priority: Boolean): Deferred<List<List<Photo>>> {
        val ids = day.photos.map { it.id }
        if (daySetIds[day.date] == ids) daySets[day.date]?.let { return CompletableDeferred(it) }
        builds[day.date]?.let { existing ->
            val usable = existing.ids == ids && (existing.started || existing.priority || !priority)
            if (usable) return existing.deferred
            existing.deferred.cancel()
        }
        val build = SetBuild(ids, priority)
        build.deferred = viewModelScope.async(start = CoroutineStart.LAZY) {
            try {
                if (priority) group(day, build) else backgroundBuilds.withPermit { group(day, build) }
            } finally {
                if (builds[day.date] === build) {
                    buildProgress.remove(day.date)
                    builds.remove(day.date)
                }
            }
        }
        builds[day.date] = build
        build.deferred.start()
        return build.deferred
    }

    private suspend fun group(day: Day, build: SetBuild): List<List<Photo>> {
        build.started = true
        val hashes = HashMap<Long, Long?>()
        day.photos.forEachIndexed { i, photo ->
            hashes[photo.id] = analyzer.dHash(photo)
            if (builds[day.date] === build) buildProgress[day.date] = (i + 1f) / day.photos.size
        }
        val grouped = withContext(Dispatchers.Default) { groupIntoSets(day.photos, hashes) }
        analyzer.saveHashes()
        if (builds[day.date] === build) {
            daySets[day.date] = grouped
            daySetIds[day.date] = build.ids
        }
        return grouped
    }

    /** Null while the sets of the day are still being built. */
    fun stats(day: Day): DayStats? {
        val all = daySets[day.date] ?: return null
        @Suppress("UNUSED_VARIABLE") val version = storeVersion // recompose when decisions change
        val open = all.filter { set -> set.any { store.get(it.id) == null } }
        return DayStats(all.size, open.size)
    }

    /** True once a day is known to hold no similar photos; such days are hidden from the list. */
    fun hasNoDuplicates(day: Day): Boolean = day.photos.size < 2 || daySets[day.date]?.isEmpty() == true

    fun openDay(day: Day, fromStart: Boolean = false) {
        currentDay = day
        undoEntry = null
        screen = Screen.Review(day)
        sets = emptyList()
        loadingSets = true
        analysisJob?.cancel()
        openJob?.cancel()
        openJob = viewModelScope.launch {
            val grouped = try {
                setsAsync(day, priority = true).await()
            } catch (e: CancellationException) {
                if (!isActive) throw e
                // The build was replaced (photos changed); start over with the current state.
                if (screen == Screen.Review(day)) {
                    days.find { it.date == day.date }?.let { openDay(it, fromStart) } ?: backToDays()
                }
                return@launch
            }
            sets = grouped
            loadingSets = false
            if (grouped.isEmpty()) {
                screen = Screen.Summary(day)
                return@launch
            }
            val firstOpen = grouped.indexOfFirst { set -> set.any { store.get(it.id) == null } }
            setIndex = if (fromStart || firstOpen < 0) 0 else firstOpen
            startSet()
        }
    }

    private fun startSet() {
        val set = sets.getOrNull(setIndex) ?: return
        selection = set.filter { store.get(it.id) == markedDecision }.map { it.id }.toSet()
        bestId = null
        center = Offset(0.5f, 0.5f)
        faceTarget = null
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            for (photo in set) {
                analyzer.analyze(photo)?.let { analyses[photo.id] = it }
            }
            // Only a hint: nothing is preselected, the user decides.
            bestId = pickBest(set.mapNotNull { p -> analyses[p.id]?.let { p.id to it } })
        }
    }

    private val markedDecision get() = if (pickMode == PickMode.REJECT) Decision.REJECT else Decision.PICK
    private val unmarkedDecision get() = if (pickMode == PickMode.REJECT) Decision.PICK else Decision.REJECT

    /** Saving the current set would keep none of its photos (asks for confirmation first). */
    val rejectsWholeSet: Boolean
        get() {
            val set = sets.getOrNull(setIndex) ?: return false
            return if (pickMode == PickMode.REJECT) set.all { it.id in selection } else selection.isEmpty()
        }

    /** Minimap on the right side of the zoom panel (left by default). */
    var minimapRight by mutableStateOf(prefs.getBoolean(KEY_MINIMAP_RIGHT, false)); private set

    fun chooseMinimapRight(right: Boolean) {
        prefs.edit().putBoolean(KEY_MINIMAP_RIGHT, right).apply()
        minimapRight = right
    }

    fun choosePickMode(mode: PickMode) {
        prefs.edit().putString(KEY_PICK_MODE, mode.name).apply()
        pickMode = mode
    }

    fun openSettings() {
        screen = Screen.Settings
    }

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun nextSet() {
        val set = sets.getOrNull(setIndex) ?: return
        val day = currentDay ?: return
        val counted = set.any { store.get(it.id) == null }
        undoEntry = UndoEntry(day.date, setIndex, set.associate { it.id to store.get(it.id) }, selection, counted)
        store.set(set.associate { it.id to if (it.id in selection) markedDecision else unmarkedDecision })
        if (counted) updateStats(reviewed = 1)
        storeVersion++
        advance()
    }

    fun skipSet() = advance()

    fun undo() {
        val entry = undoEntry ?: return
        undoEntry = null
        val day = currentDay ?: return
        // Only undo within the day it belongs to and while its set still exists.
        if (day.date != entry.date || screen == Screen.Days || entry.setIndex !in sets.indices) return
        store.set(entry.previous)
        if (entry.counted) updateStats(reviewed = -1)
        storeVersion++
        setIndex = entry.setIndex
        screen = Screen.Review(day)
        startSet()
        selection = entry.selection
    }

    private fun advance() {
        val day = currentDay ?: return
        if (setIndex < sets.lastIndex) {
            setIndex++
            startSet()
        } else {
            analysisJob?.cancel()
            screen = Screen.Summary(day)
        }
    }

    fun backToDays() {
        openJob?.cancel()
        analysisJob?.cancel()
        loadingSets = false
        undoEntry = null
        screen = Screen.Days
    }

    /**
     * Pinch/pan on a tile. Continues from the crop the tile actually shows, so panning never
     * runs into a dead zone, and leaves full mode at 1x so a pinch starts without a jump.
     */
    fun transform(windowCenter: Offset, delta: Offset, zoomChange: Float) {
        if (zoomMode == ZoomMode.FULL) zoom = 1f
        zoomMode = ZoomMode.AREA
        center = Offset(
            (windowCenter.x + delta.x).coerceIn(0f, 1f),
            (windowCenter.y + delta.y).coerceIn(0f, 1f),
        )
        zoom = (zoom * zoomChange).coerceIn(1f, 8f)
    }

    /** A fixed zoom step; from the whole photo it switches to area mode around the current center. */
    fun chooseZoom(level: Float) {
        if (zoomMode == ZoomMode.FULL) zoomMode = ZoomMode.AREA
        zoom = level
    }

    /** Double tap on a tile: focus all tiles on that point. */
    fun focusAt(point: Offset) {
        zoomMode = ZoomMode.AREA
        center = point
        if (zoom < 2f) zoom = 2f
    }

    /** Touch on the minimap: picks a face in face mode, otherwise sets the area. */
    fun minimapTouch(point: Offset, faces: List<FaceBox>?) {
        if (zoomMode == ZoomMode.FACE) {
            val face = faces?.hit(point)
            if (face != null) {
                faceTarget = Offset(face.centerX, face.centerY)
                return
            }
        }
        focusAt(point)
    }

    /**
     * Pinch on the minimap resizes the frame directly: spreading the fingers makes the frame larger
     * (less zoom), pinching makes it smaller (more zoom). Any zoom between 1x and 8x.
     */
    fun minimapPinch(centroid: Offset, zoomChange: Float) {
        if (zoomMode == ZoomMode.FULL) {
            zoomMode = ZoomMode.AREA
            zoom = 1f
        }
        zoom = (zoom / zoomChange).coerceIn(1f, 8f)
        if (zoomMode == ZoomMode.AREA) center = centroid
    }

    /** Drag on the minimap moves the area (only once in area mode). */
    fun minimapDrag(point: Offset) {
        if (zoomMode == ZoomMode.AREA) center = point
    }

    fun summary(day: Day) = DaySummary(
        picks = day.photos.filter { store.get(it.id) == Decision.PICK },
        rejects = day.photos.filter { store.get(it.id) == Decision.REJECT },
    )

    fun loadAlbums() {
        viewModelScope.launch {
            loadingAlbums = true
            albums = try {
                withContext(Dispatchers.IO) { repo.loadAlbums() }
            } catch (e: Exception) {
                Log.w(TAG, "Loading albums failed", e)
                emptyList()
            }
            loadingAlbums = false
        }
    }

    /** Only the camera folder (DCIM/Camera) is preselected; without one nothing is. */
    fun defaultAlbums(list: List<Album>): Set<Long> =
        list.filter { it.path.trimEnd('/').equals("DCIM/Camera", ignoreCase = true) }.map { it.id }.toSet()

    fun setAlbums(ids: Set<Long>) {
        prefs.edit().putStringSet(KEY_ALBUMS, ids.map { it.toString() }.toSet()).apply()
        albumFilter = ids
        refresh()
    }

    fun openAlbums() {
        loadAlbums()
        screen = Screen.Albums
    }

    fun trashRequest(day: Day): IntentSender? {
        pendingTrash = day.photos.filter { store.get(it.id) == Decision.REJECT }
        if (pendingTrash.isEmpty()) return null
        return try {
            repo.trashRequest(pendingTrash)
        } catch (e: Exception) {
            Log.w(TAG, "Trash request failed", e)
            pendingTrash = emptyList()
            message = getApplication<Application>().getString(R.string.trash_failed)
            refresh()
            null
        }
    }

    fun onTrashed() {
        val trashed = pendingTrash
        pendingTrash = emptyList()
        undoEntry = null
        store.clear(trashed.map { it.id })
        storeVersion++
        val freed = trashed.sumOf { it.size }
        updateStats(freed = freed, trashed = trashed.size)
        celebration = Celebration(trashed.size, freed)
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repo.loadDays(albumFilter) }
            invalidateChangedDays(loaded)
            days = loaded
            val day = loaded.find { it.date == currentDay?.date }
            if (day == null) {
                screen = Screen.Days
            } else {
                currentDay = day
                sets = try {
                    setsAsync(day, priority = true).await()
                } catch (e: CancellationException) {
                    emptyList()
                }
                screen = Screen.Summary(day)
            }
        }
    }

    fun onTrashCancelled() {
        pendingTrash = emptyList()
    }

    /** Fills the state with demo data, used by the screenshot tests. */
    @VisibleForTesting
    internal fun showDemo(
        demoDays: List<Day>,
        demoSets: Map<LocalDate, List<List<Photo>>>,
        demoAnalyses: Map<Long, PhotoAnalysis>,
        decisions: Map<Long, Decision>,
    ) {
        days = demoDays
        demoDays.forEach { daySetIds[it.date] = it.photos.map { p -> p.id } }
        daySets.putAll(demoSets)
        analyses.putAll(demoAnalyses)
        store.set(decisions)
        storeVersion++
    }

    /** Opens a set of a demo day without running the analysis, used by the screenshot tests. */
    @VisibleForTesting
    internal fun showDemoSet(day: Day, index: Int, selected: Set<Long>, best: Long?, mode: PickMode = PickMode.REJECT) {
        pickMode = mode
        currentDay = day
        sets = daySets[day.date].orEmpty()
        setIndex = index
        selection = selected
        bestId = best
        loadingSets = false
        screen = Screen.Review(day)
    }

    @VisibleForTesting
    internal fun showDemoAlbums(demo: List<Album>, selected: Set<Long>) {
        albums = demo
        albumFilter = selected
        screen = Screen.Albums
    }

    @VisibleForTesting
    internal fun showDemoSummary(day: Day) {
        currentDay = day
        sets = daySets[day.date].orEmpty()
        screen = Screen.Summary(day)
    }

    companion object {
        private const val TAG = "AppViewModel"
        private const val KEY_ALBUMS = "albums"
        private const val KEY_PICK_MODE = "pick_mode"
        private const val KEY_MINIMAP_RIGHT = "minimap_right"
        private const val KEY_OLDEST_FIRST = "oldest_first"
    }
}
