package de.wochenplan.app

import android.view.View
import android.view.inspector.WindowInspector
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.data.model.ChipPalette
import de.wochenplan.app.data.model.ChipStatus
import de.wochenplan.app.util.dayLong
import de.wochenplan.app.util.weekStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xxhdpi")
class UiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val repo get() = (rule.activity.application as WochenplanApp).container.repository
    private val today = LocalDate.now()

    @Before fun reset() = runBlocking { repo.updateSettings { AppSettings() } }

    private fun waitFor(text: String) = rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.runOnUiThread {
            val views: List<View> = WindowInspector.getGlobalWindowViews()
            val base = views.first()
            val bitmap = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            views.forEach { it.draw(canvas) }
            savePng(name, bitmap)
        }
    }

    @Test fun emptyStatesOfAllTabs() {
        waitFor("0 / 0 erledigt")
        shot("empty_week")
        rule.onNodeWithText("Stundenplan").performClick()
        waitFor("Noch kein Stundenplan")
        shot("empty_timetable")
        rule.onNodeWithText("Vorlagen").performClick()
        waitFor("Noch keine Vorlagen")
        shot("empty_templates")
        rule.onNodeWithText("Einstellungen").performClick()
        waitFor("Kompakt-Modus")
        shot("settings")
    }

    @Test fun createChipCycleAndNote() {
        waitFor("0 / 0 erledigt")
        rule.onNodeWithContentDescription("Baustein für ${today.dayLong} hinzufügen").performScrollTo().performClick()
        waitFor("+ Neuer Baustein")
        rule.onNodeWithText("+ Neuer Baustein").performClick()
        rule.onNode(hasSetTextAction() and hasText("Name oder Kürzel")).performTextInput("Push")
        shot("sheet_new_chip")
        rule.onNodeWithText("Hinzufügen").performScrollTo().performClick()
        waitFor("Fertig")
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Push").fetchSemanticsNodes().size == 2 }
        shot("sheet_picker")
        rule.onNodeWithText("Fertig").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Push").fetchSemanticsNodes().size == 1 }
        rule.onNodeWithText("Push").performScrollTo().performClick()
        waitFor("1 / 1 erledigt")
        assertEquals(ChipStatus.DONE, runBlocking { repo.getDayChips(today, today).single().status })

        rule.onNodeWithText("Push").performTouchInput { longClick() }
        waitFor("Von diesem Tag entfernen")
        shot("sheet_chip_options")
        rule.onNodeWithText("Von diesem Tag entfernen").performClick()
        waitFor("0 / 0 erledigt")

        rule.onNodeWithText("${today.dayOfMonth}").performScrollTo().performTouchInput { longClick() }
        waitFor("Kurze Notiz")
        rule.onNode(hasSetTextAction() and hasText("Kurze Notiz")).performTextInput("Schicht 14–18")
        rule.onNodeWithText("Speichern").performClick()
        rule.waitUntil(5_000) { runBlocking { repo.observeWeekNotes(today.weekStart).first().size == 1 } }
        rule.onNodeWithContentDescription("Notiz vorhanden").assertIsDisplayed()

        rule.onNodeWithText("Diese Woche").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Neuer Termin").performScrollTo().performTextInput("Abgabe")
        rule.onNodeWithContentDescription("Neuer Termin").performImeAction()
        waitFor("Abgabe")
        rule.onNodeWithText("Abgabe").performClick()
        waitFor("1 / 1")
    }

    @Test fun addExactMinuteBlock() {
        rule.onNodeWithText("Stundenplan").performClick()
        waitFor("Noch kein Stundenplan")
        rule.onNodeWithContentDescription("Block hinzufügen").performClick()
        waitFor("Neuer Block")
        rule.onNode(hasSetTextAction() and hasText("Titel / Fach")).performTextInput("Analysis")
        rule.onNode(hasSetTextAction() and hasText("Beginn")).performTextReplacement("855")
        rule.onNode(hasSetTextAction() and hasText("Ende")).performTextReplacement("0850")
        waitFor("Das Ende muss nach dem Beginn liegen.")
        rule.onNode(hasSetTextAction() and hasText("Ende")).performTextReplacement("0940")
        shot("sheet_block")
        rule.onNodeWithText("Speichern").performScrollTo().performClick()
        rule.waitUntil(5_000) { runBlocking { repo.blocks.first().isNotEmpty() } }
        val block = runBlocking { repo.blocks.first().single() }
        assertEquals(535 to 580, block.startMinute to block.endMinute)
        waitFor("Analysis")
    }

    @Test fun filledScreens() {
        val start = today.weekStart
        runBlocking {
            val ids = listOf("Mathe III", "TM 2", "Push", "Pull", "Beine", "Werkstoffkunde", "Frei").mapIndexed { i, n ->
                repo.saveChip(null, n, ChipPalette.colors[i], n != "Frei")
            }
            listOf(listOf(0, 2), listOf(1, 3, 5, 0), listOf(0, 4), listOf(1, 2, 5), listOf(5, 3), listOf(4), listOf(6))
                .forEachIndexed { d, day -> day.forEach { repo.toggleChip(start.plusDays(d.toLong()), ids[it]) } }
            repo.getDayChips(start, start.plusDays(1)).take(5).forEachIndexed { i, c -> repeat((i + 1) % 3) { repo.cycleStatus(c.id) } }
            repo.saveNote(start.plusDays(3), "Notiz")
            repo.addTask(start, "Abgabe Fr 12:00")
            repo.saveWeekAsTemplate("Semester", start)
            listOf(
                listOf(1, 535, 580, "Mathe III"), listOf(1, 700, 800, "Technische Mechanik"), listOf(2, 480, 580, "Werkstoffkunde"),
                listOf(2, 920, 1020, "Mathe III"), listOf(3, 590, 690, "TM 2"), listOf(3, 640, 740, "BWL"), listOf(4, 700, 800, "Mathe III"),
                listOf(5, 535, 580, "TM 2"), listOf(5, 580, 600, "Kurz"), listOf(6, 600, 700, "Block"),
            ).forEachIndexed { i, b ->
                repo.saveBlock(TimetableBlockEntity(0, b[0] as Int, b[1] as Int, b[2] as Int, b[3] as String, "S1|0$i", if (i % 2 == 0) "VL" else "Übung", ChipPalette.colors[i]))
            }
        }
        waitFor("Pull")
        shot("week")
        rule.onNodeWithContentDescription("Vorlage laden").performClick()
        waitFor("Semester")
        shot("sheet_apply")
        rule.onNodeWithText("Vorhandene Bausteine ersetzen").assertIsDisplayed()
        rule.onAllNodesWithText("Vorlage laden").onLast().performScrollTo().performClick()
        waitFor("0 / 14 erledigt")
        runBlocking { repo.updateSettings { it.copy(compactMode = true) } }
        shot("week_compact")
        rule.onNodeWithText("Stundenplan").performClick()
        waitFor("Kurz")
        shot("timetable")
        rule.onNodeWithText("19:15").performScrollTo()
        shot("timetable_end")
        runBlocking { repo.updateSettings { it.copy(showWeekend = true, vacationMode = true) } }
        waitFor("Ferien-Modus aktiv – im Widget ausgeblendet")
        shot("timetable_weekend_vacation")
        rule.onNodeWithText("Vorlagen").performClick()
        waitFor("Semester")
        shot("templates")
        rule.onNodeWithText("+ Neue Vorlage").performScrollTo().performClick()
        waitFor("Neue Vorlage")
        rule.onAllNodesWithText("MO").onFirst().assertIsDisplayed()
        shot("template_editor")
    }
}
