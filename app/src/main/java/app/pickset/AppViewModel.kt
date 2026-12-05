package app.pickset

import android.app.Application
import android.content.IntentSender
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
import app.pickset.analysis.Analyzer
import app.pickset.analysis.FaceBox
import app.pickset.analysis.hit
import app.pickset.analysis.PhotoAnalysis
import app.pickset.analysis.groupIntoSets
import app.pickset.analysis.pickBest
import app.pickset.data.Day
import app.pickset.data.Decision
import app.pickset.data.DecisionStore
import app.pickset.data.Photo
import app.pickset.data.PhotoRepository
import app.pickset.ui.ZoomMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface Screen {
    data object Days : Screen
    data class Review(val day: Day) : Screen
    data class Summary(val day: Day) : Screen
}

/** Progress of a day: sets in total, sets with undecided photos, and whether the only open set is a single photo. */
data class DayStats(val totalSets: Int, val openSets: Int, val singleOpen: Boolean)

data class DaySummary(val picks: List<Photo>, val rejects: List<Photo>)

private data class UndoEntry(
    val setIndex: Int,
    val previous: Map<Long, Decision?>,
    val selection: Set<Long>,
)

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
    var selection by mutableStateOf<Set<Long>>(emptySet()); private set
    var bestId by mutableStateOf<Long?>(null); private set
    val analyses = mutableStateMapOf<Long, PhotoAnalysis>()

    /** Sets per day, built in the background for visible days. */
    private val daySets = mutableStateMapOf<LocalDate, List<List<Photo>>>()
    private val daySetIds = HashMap<LocalDate, List<Long>>()
    private val building = HashMap<LocalDate, Deferred<List<List<Photo>>>>()
    private val buildProgress = mutableStateMapOf<LocalDate, Float>()

    // Shared zoom state: every tile of a set shows the same crop.
    var zoomMode by mutableStateOf(ZoomMode.FACE)
    var zoom by mutableFloatStateOf(2f)
    var center by mutableStateOf(Offset(0.5f, 0.5f))

    /** Face picked on the minimap in face mode; tiles follow the face nearest to it. */
    var faceTarget by mutableStateOf<Offset?>(null); private set

    /** Increments on every saved set, the UI offers undo for it. */
    var undoToken by mutableIntStateOf(0); private set
    var storeVersion by mutableIntStateOf(0); private set
    var message by mutableStateOf<String?>(null)

    private var currentDay: Day? = null

    /** Progress 0..1 while the sets of the opened day are being built, null when ready. */
    val preparing: Float?
        get() = if (loadingSets) buildProgress[currentDay?.date] ?: 0f else null
    private var undoEntry: UndoEntry? = null
    private var openJob: Job? = null
    private var analysisJob: Job? = null
    private var pendingDelete: List<Photo> = emptyList()

    fun refresh() {
        viewModelScope.launch {
            loadingDays = true
            val loaded = withContext(Dispatchers.IO) { repo.loadDays() }
            invalidateChangedDays(loaded)
            days = loaded
            loadingDays = false
        }
    }

    /** Drops cached sets of days whose photos changed (new or deleted photos). */
    private fun invalidateChangedDays(loaded: List<Day>) {
        val current = loaded.associate { day -> day.date to day.photos.map { it.id } }
        daySetIds.keys.toList().forEach { date ->
            if (current[date] != daySetIds[date]) {
                daySetIds.remove(date)
                daySets.remove(date)
                building.remove(date)
            }
        }
    }

    /** Starts building the sets of a day in the background, once. */
    fun ensureSets(day: Day) {
        if (!daySets.containsKey(day.date)) setsAsync(day)
    }

    /**
     * Groups a day into sets. Shared between the background build for the day list and
     * opening the day, so a day is never hashed twice in parallel.
     */
    private fun setsAsync(day: Day): Deferred<List<List<Photo>>> {
        building[day.date]?.let { return it }
        val deferred = viewModelScope.async {
            try {
                val hashes = HashMap<Long, Long?>()
                day.photos.forEachIndexed { i, photo ->
                    hashes[photo.id] = analyzer.dHash(photo)
                    buildProgress[day.date] = (i + 1f) / day.photos.size
                }
                val grouped = withContext(Dispatchers.Default) { groupIntoSets(day.photos, hashes) }
                daySets[day.date] = grouped
                daySetIds[day.date] = day.photos.map { it.id }
                grouped
            } catch (e: Throwable) {
                building.remove(day.date)
                throw e
            } finally {
                buildProgress.remove(day.date)
            }
        }
        building[day.date] = deferred
        return deferred
    }

    /** Null while the sets of the day are still being built. */
    fun stats(day: Day): DayStats? {
        val all = daySets[day.date] ?: return null
        @Suppress("UNUSED_VARIABLE") val version = storeVersion // recompose when decisions change
        val open = all.filter { set -> set.any { store.get(it.id) == null } }
        return DayStats(all.size, open.size, open.size == 1 && open[0].size == 1)
    }

    fun openDay(day: Day, fromStart: Boolean = false) {
        currentDay = day
        screen = Screen.Review(day)
        sets = emptyList()
        loadingSets = true
        analysisJob?.cancel()
        openJob?.cancel()
        openJob = viewModelScope.launch {
            val grouped = setsAsync(day).await()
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
        selection = set.filter { store.get(it.id) == Decision.PICK }.map { it.id }.toSet()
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

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun nextSet() {
        val set = sets.getOrNull(setIndex) ?: return
        undoEntry = UndoEntry(setIndex, set.associate { it.id to store.get(it.id) }, selection)
        store.set(set.associate { it.id to if (it.id in selection) Decision.PICK else Decision.REJECT })
        storeVersion++
        undoToken++
        advance()
    }

    fun skipSet() = advance()

    fun undo() {
        val entry = undoEntry ?: return
        val day = currentDay ?: return
        undoEntry = null
        store.set(entry.previous)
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
        screen = Screen.Days
    }

    /** Pinch/pan on a tile: switches to area mode, starting from that tile's current crop. */
    fun transform(windowCenter: Offset, delta: Offset, zoomChange: Float) {
        if (zoomMode != ZoomMode.AREA) {
            center = windowCenter
            zoomMode = ZoomMode.AREA
        }
        center = Offset(
            (center.x + delta.x).coerceIn(0f, 1f),
            (center.y + delta.y).coerceIn(0f, 1f),
        )
        zoom = (zoom * zoomChange).coerceIn(1f, 8f)
    }

    /** Double tap on a tile or touch on the minimap: focus all tiles on that point. */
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

    /** Drag on the minimap moves the area (only once in area mode). */
    fun minimapDrag(point: Offset) {
        if (zoomMode == ZoomMode.AREA) center = point
    }

    fun summary(day: Day) = DaySummary(
        picks = day.photos.filter { store.get(it.id) == Decision.PICK },
        rejects = day.photos.filter { store.get(it.id) == Decision.REJECT },
    )

    fun exportPicked(day: Day) {
        viewModelScope.launch {
            val picks = day.photos.filter { store.get(it.id) == Decision.PICK && !store.isExported(it.id) }
            if (picks.isEmpty()) {
                message = "Alle behaltenen Fotos sind schon im Album"
                return@launch
            }
            val copied = repo.copyToAlbum(picks)
            store.markExported(copied)
            message = "${copied.size} Fotos ins Album „Pickset“ kopiert"
        }
    }

    fun deleteRequest(day: Day): IntentSender? {
        pendingDelete = day.photos.filter { store.get(it.id) == Decision.REJECT }
        if (pendingDelete.isEmpty()) return null
        return repo.deleteRequest(pendingDelete)
    }

    fun onDeleted() {
        val deleted = pendingDelete
        pendingDelete = emptyList()
        store.clear(deleted.map { it.id })
        storeVersion++
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { repo.loadDays() }
            invalidateChangedDays(loaded)
            days = loaded
            val day = loaded.find { it.date == currentDay?.date }
            if (day == null) {
                screen = Screen.Days
            } else {
                currentDay = day
                sets = setsAsync(day).await()
                screen = Screen.Summary(day)
            }
            message = "${deleted.size} Fotos gelöscht"
        }
    }

    fun onDeleteCancelled() {
        pendingDelete = emptyList()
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
    internal fun showDemoSet(day: Day, index: Int, selected: Set<Long>, best: Long?) {
        currentDay = day
        sets = daySets[day.date].orEmpty()
        setIndex = index
        selection = selected
        bestId = best
        loadingSets = false
        screen = Screen.Review(day)
    }

    @VisibleForTesting
    internal fun showDemoSummary(day: Day) {
        currentDay = day
        sets = daySets[day.date].orEmpty()
        screen = Screen.Summary(day)
    }
}
