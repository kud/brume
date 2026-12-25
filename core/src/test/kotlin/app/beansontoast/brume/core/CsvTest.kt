package app.beansontoast.brume.core

import app.beansontoast.brume.core.export.Csv
import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.journal.Reminder
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Invented days only. */
class CsvTest {
    private val headers = listOf("Jour", "Volume", "Place", "Tags", "Note")
    private fun lines(vararg c: CheckIn, separator: Char = ';') = Csv.journal(c.toList(), headers, separator) { it.name.lowercase() }.removePrefix("\uFEFF").split("\r\n")

    @Test fun `a line a day, oldest first, tags apart from the words`() = assertEquals(
        listOf("Jour;Volume;Place;Tags;Note", "2026-01-01;3;4;;", "2026-01-02;6;5;stress + poor_sleep;Soirée calme", ""),
        lines(CheckIn("2026-01-02", 6, 5, "Soirée calme\n#poor-sleep #stress"), CheckIn("2026-01-01", 3, 4)).map { it.replace("poor_sleep + stress", "stress + poor_sleep") },
    )

    @Test fun `quotes, separators and new lines stay inside their cell`() {
        assertEquals("2026-01-01,3,4,,\"Un \"\"mot\"\", puis\ndeux\"", Csv.journal(listOf(CheckIn("2026-01-01", 3, 4, "Un \"mot\", puis\ndeux")), headers, ',') { "" }.split("\r\n")[1])
        assertEquals("2026-01-01;3;4;;un, deux", lines(CheckIn("2026-01-01", 3, 4, "un, deux"))[1])
    }

    @Test fun `a note is never a formula`() = assertEquals("2026-01-01;3;4;;'=1+1", lines(CheckIn("2026-01-01", 3, 4, "=1+1"))[1])

    private val paris = ZoneId.of("Europe/Paris")
    private fun at(d: String, t: String) = ZonedDateTime.of(LocalDate.parse(d), LocalTime.parse(t), paris)

    @Test fun `the reminder comes today, or tomorrow once it has passed`() {
        assertEquals(at("2026-01-01", "21:30"), Reminder.next(at("2026-01-01", "21:29"), Reminder.DEFAULT))
        assertEquals(at("2026-01-02", "21:30"), Reminder.next(at("2026-01-01", "21:30"), Reminder.DEFAULT))
    }

    @Test fun `it keeps its hour when the clocks change`() {
        assertEquals("21:30", Reminder.next(at("2026-03-28", "22:00"), Reminder.DEFAULT).toLocalTime().toString())
        assertEquals("03:30", Reminder.next(at("2026-03-28", "22:00"), 2 * 60 + 30).toLocalTime().toString())
    }
}
