package de.wochenplan.app

import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.data.model.ChipPalette
import de.wochenplan.app.data.model.ChipStatus
import de.wochenplan.app.util.weekStart
import de.wochenplan.app.widget.ChipViews
import de.wochenplan.app.widget.TodayWidgetProvider
import de.wochenplan.app.widget.TodayWidgetRenderer
import de.wochenplan.app.widget.WeekWidgetProvider
import de.wochenplan.app.widget.WeekWidgetRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35], qualifiers = "w411dp-h891dp-420dpi")
class WidgetTest {
    private val app = ApplicationProvider.getApplicationContext<WochenplanApp>()
    private val repo = app.container.repository
    private val today = LocalDate.now()
    private val widgets = shadowOf(AppWidgetManager.getInstance(app))

    @Before fun reset() = runBlocking { repo.updateSettings { AppSettings() } }

    private fun View.all(id: Int): List<View> = buildList {
        if (this@all.id == id) add(this@all)
        (this@all as? ViewGroup)?.let { group -> repeat(group.childCount) { addAll(group.getChildAt(it).all(id)) } }
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.currentTimeMillis() < end) { "Timeout: $what" }
            Thread.sleep(10)
        }
    }

    private fun statuses() = runBlocking { repo.getDayChips(today, today).map { it.status } }

    @Test fun tappingAChipCyclesExactlyThatChipAndRedraws() {
        runBlocking { listOf("A", "B", "C").forEach { repo.toggleChip(today, repo.saveChip(null, it, "#38BDF8", true)) } }
        for (provider in listOf(WeekWidgetProvider::class.java, TodayWidgetProvider::class.java)) {
            val id = widgets.createWidget(provider, R.layout.widget_loading)
            fun chips() = widgets.getViewFor(id).all(R.id.widget_chip)
            waitUntil("drawn") { chips().size == 3 }
            for (expected in listOf(ChipStatus.DONE, ChipStatus.SKIPPED, ChipStatus.OPEN)) {
                chips()[1].performClick()
                waitUntil("$expected") { statuses()[1] == expected }
                assertEquals(listOf(ChipStatus.OPEN, expected, ChipStatus.OPEN), statuses())
                val word = mapOf(ChipStatus.DONE to "erledigt", ChipStatus.SKIPPED to "ausgelassen", ChipStatus.OPEN to "offen")
                waitUntil("redraw") { chips().getOrNull(1)?.contentDescription == "B, ${word[expected]}" }
            }
            assertNotEquals(ChipViews.cycleIntent(app, 1, "week"), ChipViews.cycleIntent(app, 2, "week"))
        }
    }

    @Test fun vacationModeHidesTimetable() {
        runBlocking { repo.saveBlock(TimetableBlockEntity(0, today.dayOfWeek.value, 0, 1439, "X", colorHex = "#38BDF8")) }
        val id = widgets.createWidget(TodayWidgetProvider::class.java, R.layout.widget_loading)
        fun section() = widgets.getViewFor(id).all(R.id.widget_blocks).firstOrNull()
        waitUntil("block") { section()?.all(R.id.widget_block)?.size == 1 }
        runBlocking { repo.updateSettings { it.copy(vacationMode = true) } }
        waitUntil("hidden") { section()?.visibility == View.GONE }
    }

    /** Renders typical launcher sizes and checks that nothing is cut off. */
    @Test fun rendersAtTypicalSizes() {
        val start = today.weekStart
        runBlocking {
            val ids = listOf("Mathe III", "TM 2", "Push", "Pull", "Beine", "Werkstoffkunde", "Frei").mapIndexed { i, name ->
                repo.saveChip(null, name, ChipPalette.colors[i], name != "Frei")
            }
            listOf(listOf(0, 2), listOf(1, 3, 5, 0), listOf(0, 4), listOf(1, 2, 5), listOf(5, 3), listOf(4), listOf(6))
                .forEachIndexed { d, day -> day.forEach { repo.toggleChip(start.plusDays(d.toLong()), ids[it]) } }
            repo.getDayChips(start, start.plusDays(1)).take(4).forEachIndexed { i, chip -> repeat(i % 3) { repo.cycleStatus(chip.id) } }
        }
        val chips = runBlocking { repo.getDayChips(start, start.plusDays(6)) }
        val now = start.plusDays(1).atTime(9, 10)
        val blocks = listOf(Triple(535, 580, "Mathe III"), Triple(700, 800, "Technische Mechanik II"), Triple(920, 1020, "Werkstoffkunde"))
            .mapIndexed { i, (s, e, t) -> TimetableBlockEntity(i + 1L, 2, s, e, t, "S1|0$i", "VL", ChipPalette.colors[i]) }
        val dayChips = chips.filter { it.date == now.toLocalDate() }
        for ((w, h) in listOf(320 to 125, 340 to 180, 340 to 270, 190 to 230)) {
            val size = SizeF(w.toFloat(), h.toFloat())
            val week = snapshot("week_${w}x$h", w, h, WeekWidgetRenderer.render(app, size, now.toLocalDate(), chips))
            assertEquals(7, week.all(R.id.widget_day_row).size)
            assertFits(week)
            assertFits(snapshot("today_${w}x$h", w, h, TodayWidgetRenderer.render(app, size, now, dayChips, blocks)))
            assertFits(snapshot("ferien_${w}x$h", w, h, TodayWidgetRenderer.render(app, size, now, dayChips, null)))
        }
    }

    private fun assertFits(root: View) {
        val pos = IntArray(2)
        for (chip in root.all(R.id.widget_chip) + root.all(R.id.widget_more)) {
            var view = chip
            var bottom = chip.height
            var right = chip.width
            while (view !== root) {
                bottom += view.top; right += view.left
                view = view.parent as View
                assertTrue("cut off in ${view.id}: $right/${view.width} $bottom/${view.height}", right <= view.width + 1 && bottom <= view.height + 1)
            }
            val label = chip.all(R.id.widget_chip_label).firstOrNull() as TextView? ?: continue
            assertEquals("label must not wrap or clip", 0, label.layout.getEllipsisCount(0))
            assertTrue(chip.width > 0 && pos.size == 2)
        }
    }

    private fun snapshot(name: String, w: Int, h: Int, views: RemoteViews): View {
        val d = app.resources.displayMetrics.density
        val root = views.apply(app, FrameLayout(app))
        val wPx = (w * d).toInt()
        val hPx = (h * d).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, wPx, hPx)
        val bitmap = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        if (android.os.Build.VERSION.SDK_INT == 35) savePng(name, bitmap)
        return root
    }
}

fun savePng(name: String, bitmap: Bitmap) {
    val dir = File(System.getProperty("screenshotDir")!!).apply { mkdirs() }
    File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
