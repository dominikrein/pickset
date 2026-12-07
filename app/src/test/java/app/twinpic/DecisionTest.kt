package app.twinpic

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.twinpic.data.Day
import app.twinpic.data.Decision
import app.twinpic.data.Photo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

/** What saving a collection stores, in both tap modes. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DecisionTest {

    private lateinit var vm: AppViewModel
    private val date = LocalDate.of(2026, 6, 1)
    private val photos = (1L..3L).map {
        val takenAt = date.atTime(10, it.toInt()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        Photo(it, Uri.parse("demo://photo/$it"), takenAt, "image/jpeg", "$it.jpg")
    }
    private val single = Photo(9, Uri.parse("demo://photo/9"), 0L, "image/jpeg", "9.jpg")
    private val day = Day(date, photos)

    @Before
    fun setUp() {
        vm = AppViewModel(ApplicationProvider.getApplicationContext())
        vm.showDemo(listOf(day), mapOf(date to listOf(photos)), emptyMap(), emptyMap())
    }

    private fun decisions() = vm.summary(day).let { s ->
        photos.associate { p -> p.id to if (p in s.picks) Decision.PICK else if (p in s.rejects) Decision.REJECT else null }
    }

    @Test
    fun rejectModeKeepsEverythingNotMarked() {
        vm.showDemoSet(day, 0, emptySet(), null, PickMode.REJECT)
        vm.toggle(2)
        assertFalse(vm.rejectsWholeSet)
        vm.nextSet()
        assertEquals(mapOf(1L to Decision.PICK, 2L to Decision.REJECT, 3L to Decision.PICK), decisions())
    }

    @Test
    fun rejectModeAsksWhenEverythingIsMarked() {
        vm.showDemoSet(day, 0, emptySet(), null, PickMode.REJECT)
        photos.forEach { vm.toggle(it.id) }
        assertTrue(vm.rejectsWholeSet)
    }

    @Test
    fun keepModeKeepsOnlyMarked() {
        vm.showDemoSet(day, 0, emptySet(), null, PickMode.KEEP)
        assertTrue(vm.rejectsWholeSet)
        vm.toggle(1)
        assertFalse(vm.rejectsWholeSet)
        vm.nextSet()
        assertEquals(mapOf(1L to Decision.PICK, 2L to Decision.REJECT, 3L to Decision.REJECT), decisions())
    }

    @Test
    fun undoRestoresTheCollection() {
        vm.showDemoSet(day, 0, emptySet(), null, PickMode.REJECT)
        vm.toggle(3)
        vm.nextSet()
        assertTrue(vm.canUndo)
        vm.undo()
        assertEquals(mapOf(1L to null, 2L to null, 3L to null), decisions())
        assertEquals(setOf(3L), vm.selection)
        assertFalse(vm.canUndo)
    }

    @Test
    fun reviewedCollectionsAreCountedOnceAndUndone() {
        vm.showDemoSet(day, 0, emptySet(), null, PickMode.REJECT)
        val before = vm.stats.reviewedCollections
        vm.nextSet()
        assertEquals(before + 1, vm.stats.reviewedCollections)
        vm.undo()
        assertEquals(before, vm.stats.reviewedCollections)
    }

    @Test
    fun periodAndOrderFilterTheDayList() {
        val other = Day(date.minusDays(10), photos.map { it.copy(id = it.id + 100) })
        vm.showDemo(listOf(day, other), mapOf(date to listOf(photos), other.date to listOf(other.photos)), emptyMap(), emptyMap())
        assertEquals(listOf(date, other.date), vm.visibleDays().map { it.date })
        vm.chooseOldestFirst(true)
        assertEquals(listOf(other.date, date), vm.visibleDays().map { it.date })
        vm.dateRange = date.minusDays(1)..date
        assertEquals(listOf(date), vm.visibleDays().map { it.date })
    }

    @Test
    fun zoomStepFromWholePhotoSwitchesToArea() {
        vm.zoomMode = app.twinpic.ui.ZoomMode.FULL
        vm.chooseZoom(3f)
        assertEquals(app.twinpic.ui.ZoomMode.AREA, vm.zoomMode)
        assertEquals(3f, vm.zoom)
    }

    @Test
    fun daysWithoutDuplicatesAreHidden() {
        assertTrue(vm.hasNoDuplicates(Day(date.minusDays(1), listOf(single))))
        assertFalse(vm.hasNoDuplicates(day))
    }
}
