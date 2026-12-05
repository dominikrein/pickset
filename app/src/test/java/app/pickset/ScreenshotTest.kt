package app.pickset

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.pickset.analysis.FaceBox
import app.pickset.analysis.PhotoAnalysis
import app.pickset.data.Album
import app.pickset.data.Day
import app.pickset.data.Decision
import app.pickset.data.Photo
import app.pickset.image.BitmapLoader
import app.pickset.ui.AlbumsScreen
import app.pickset.ui.Background
import app.pickset.analysis.Warning
import app.pickset.ui.Coral
import app.pickset.ui.DaysScreen
import app.pickset.ui.FullscreenViewer
import app.pickset.ui.Muted
import app.pickset.ui.Panel
import app.pickset.ui.PicksetIcons
import app.pickset.ui.Segment
import app.pickset.ui.Segmented
import app.pickset.ui.WarningBadge
import app.pickset.ui.Onboarding
import app.pickset.ui.PicksetTheme
import app.pickset.ui.SetScreen
import app.pickset.ui.SettingsScreen
import app.pickset.ui.SummaryScreen
import app.pickset.ui.ZoomMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/**
 * Renders the README screenshots with synthetic demo photos (tools/make_demo_images.py).
 * Run with: ./gradlew recordRoborazziDebug
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
open class ScreenshotTest {

    /** Output folder, relative to the app module. */
    protected open val outDir = "../docs/screenshots"

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var vm: AppViewModel
    private var nextId = 1L
    private val faces = JSONObject(resource("faces.json").bufferedReader().readText())
    private val today = LocalDate.now()

    private lateinit var tripDay: Day
    private lateinit var yesterday: Day
    private lateinit var trip: List<Photo>
    private lateinit var demoAlbums: List<Album>

    @Before
    fun setUp() {
        vm = AppViewModel(ApplicationProvider.getApplicationContext())
        val analyses = mutableMapOf<Long, PhotoAnalysis>()

        trip = (1..5).map { photo("trip_$it.jpg", today, it, analyses) }
        // Show the warning badges: closed eyes on the first shot, camera shake on the fourth.
        analyses[trip[0].id] = analyses.getValue(trip[0].id).copy(eyesOpen = 0.1f)
        analyses[trip[3].id] = analyses.getValue(trip[3].id).copy(sharpness = 20f, shakeRatio = 2.2f)
        val lake = listOf(photo("lake_1.jpg", today, 10, analyses), photo("lake_2.jpg", today, 11, analyses))
        val forestToday = photo("forest.jpg", today, 20, analyses)
        tripDay = Day(today, trip + lake + forestToday)

        val y = today.minusDays(1)
        val beach = (0..5).map { photo(if (it % 2 == 0) "beach.jpg" else "lake_1.jpg", y, it, analyses) }
        yesterday = Day(y, beach)

        val c = today.minusDays(3)
        val city = (0..3).map { photo("city.jpg", c, it, analyses) }
        val cityDay = Day(c, city)

        val f = today.minusDays(6)
        val forestDay = Day(f, listOf(photo("forest.jpg", f, 0, analyses)))

        demoAlbums = listOf(
            Album(1, "Kamera", "DCIM/Camera/", 1284, trip[1]),
            Album(2, "Urlaub", "Pictures/Urlaub/", 312, beach[0]),
            Album(3, "Screenshots", "Pictures/Screenshots/", 96, city[0]),
            Album(4, "WhatsApp Images", "Pictures/WhatsApp Images/", 845, lake[0]),
            Album(5, "Wald", "Pictures/Wald/", 23, forestToday),
        )

        vm.showDemo(
            demoDays = listOf(tripDay, yesterday, cityDay, forestDay),
            demoSets = mapOf(
                tripDay.date to listOf(trip, lake),
                yesterday.date to beach.chunked(2),
                cityDay.date to city.chunked(2),
                forestDay.date to emptyList(),
            ),
            demoAnalyses = analyses,
            decisions = buildMap {
                put(beach[0].id, Decision.PICK)
                put(beach[1].id, Decision.REJECT)
                put(beach[2].id, Decision.PICK)
                put(beach[3].id, Decision.REJECT)
                city.forEachIndexed { i, p -> put(p.id, if (i % 2 == 0) Decision.PICK else Decision.REJECT) }
            },
        )
    }

    @Test
    fun icons() = capture("icons") { IconSheet() }

    @Test
    fun onboarding() = capture("onboarding") { Onboarding(vm, onFinish = {}) }

    @Test
    fun albums() {
        vm.showDemoAlbums(demoAlbums, selected = demoAlbums.take(2).map { it.id }.toSet())
        capture("albums") { AlbumsScreen(vm) }
    }

    @Test
    fun days() = capture("days") { DaysScreen(vm) }

    @Test
    fun daysLight() = capture("days_light", dark = false) { DaysScreen(vm) }

    @Test
    fun setLight() {
        vm.showDemoSet(tripDay, 0, setOf(trip[0].id), best = trip[1].id)
        vm.zoomMode = ZoomMode.FACE
        vm.zoom = 2f
        capture("set_light", dark = false) { SetScreen(vm) }
    }

    @Test
    fun setFaceZoom() {
        vm.showDemoSet(tripDay, 0, setOf(trip[0].id, trip[3].id), best = trip[1].id)
        vm.zoomMode = ZoomMode.FACE
        vm.zoom = 3f
        capture("set_face") { SetScreen(vm) }
    }

    @Test
    fun setAreaZoom() {
        vm.showDemoSet(tripDay, 0, setOf(trip[1].id, trip[4].id), best = trip[1].id, mode = PickMode.KEEP)
        vm.zoomMode = ZoomMode.AREA
        vm.zoom = 5f
        vm.center = Offset(0.63f, 0.47f)
        capture("set_area") { SetScreen(vm) }
    }

    @Test
    fun setFull() {
        vm.showDemoSet(tripDay, 0, emptySet(), best = trip[1].id)
        vm.zoomMode = ZoomMode.FULL
        capture("set_full") { SetScreen(vm) }
    }

    @Test
    fun fullscreen() {
        vm.showDemoSet(tripDay, 0, setOf(trip[3].id), best = trip[1].id)
        capture("fullscreen") {
            FullscreenViewer(vm, trip, startIndex = 3, warnings = { listOf(Warning.SHAKY).takeIf { _ -> it == trip[3] }.orEmpty() }, onClose = {})
        }
    }

    @Test
    fun settings() = capture("settings") { SettingsScreen(vm) }

    @Test
    fun summary() {
        vm.showDemoSummary(yesterday)
        capture("summary") { SummaryScreen(vm, yesterday) }
    }

    /** All app icons on one page: plain, as warning badges and inside the mode switch. */
    @Composable
    private fun IconSheet() {
        val items = listOf(
            PicksetIcons.Face to "Gesicht", PicksetIcons.Full to "Ganzes Bild", PicksetIcons.Area to "Bereich",
            PicksetIcons.Blurry to "Unscharf", PicksetIcons.Shaky to "Verwackelt", PicksetIcons.EyesClosed to "Augen zu",
            PicksetIcons.Tip to "Tipp", PicksetIcons.Check to "Auswahl", PicksetIcons.Back to "Zurück",
            PicksetIcons.Collection to "Kollektion", PicksetIcons.Photos to "Fotos", PicksetIcons.Lock to "Offline",
            PicksetIcons.Album to "Album", PicksetIcons.Trash to "Papierkorb", PicksetIcons.Undo to "Rückgängig", PicksetIcons.Cross to "Aussortiert", PicksetIcons.Settings to "Einstellungen",
        )
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Icons", fontSize = 26.sp)
            items.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (icon, label) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Panel),
                                contentAlignment = Alignment.Center,
                            ) { Icon(icon, contentDescription = null, tint = Coral, modifier = Modifier.size(28.dp)) }
                            Text(label, fontSize = 13.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Text("Am Vorschaubild", fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Warning.entries.forEach { WarningBadge(it) } }
            Text("Zoom-Panel", fontSize = 16.sp)
            Segmented(ZoomMode.entries.map { Segment(it.label, it.icon) }, selected = 0) {}
        }
    }

    private fun capture(name: String, dark: Boolean = true, content: @Composable () -> Unit) {
        compose.setContent {
            PicksetTheme(dark = dark) {
                Box(Modifier.fillMaxSize().background(Background)) { content() }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$outDir/$name.png")
    }

    private fun photo(file: String, date: LocalDate, minute: Int, analyses: MutableMap<Long, PhotoAnalysis>): Photo {
        val id = nextId++
        val uri = Uri.parse("demo://photo/$id")
        // Downscaled so all demo photos fit into the bitmap cache at once.
        val original = BitmapFactory.decodeStream(resource(file))
        val full = Bitmap.createScaledBitmap(original, 800, 600, true)
        BitmapLoader.preload(uri, full, Bitmap.createScaledBitmap(full, 256, 192, true))
        val boxes = faces.optJSONArray(file)?.let { arr ->
            (0 until arr.length()).map { i ->
                val b = arr.getJSONArray(i)
                FaceBox(b.getDouble(0).toFloat(), b.getDouble(1).toFloat(), b.getDouble(2).toFloat(), b.getDouble(3).toFloat())
            }
        }.orEmpty()
        analyses[id] = PhotoAnalysis(boxes, sharpness = 200f, eyesOpen = 0.95f.takeIf { boxes.isNotEmpty() }, smile = null)
        val takenAt = date.atTime(10, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return Photo(id, uri, takenAt, "image/jpeg", file)
    }

    private fun resource(name: String) =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("demo/$name")) { "missing demo/$name" }
}
