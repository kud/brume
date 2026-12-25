package app.beansontoast.brume.core.export

import app.beansontoast.brume.core.journal.CheckIn
import app.beansontoast.brume.core.journal.NoteTags
import app.beansontoast.brume.core.learn.Tag

/** The journal as a table, to read in a spreadsheet: one line per day noted, oldest first. It can't be read back; the JSON can. */
object Csv {
    /**
     * [headers] name the five columns (day, loudness, room, tags, note), [tag] a tag in the person's
     * language. [separator] is what their spreadsheet expects: a semicolon where the comma marks decimals.
     */
    fun journal(checkIns: List<CheckIn>, headers: List<String>, separator: Char, tag: (Tag) -> String): String {
        require(headers.size == 5) { "one header per column" }
        val rows = checkIns.sortedBy { it.day }.map { c ->
            val parts = NoteTags.parse(c.note)
            listOf(c.day, "${c.loudness}", "${c.bother}", Tag.entries.filter { it in parts.tags }.joinToString(" + ", transform = tag), parts.text)
        }
        // The mark tells spreadsheets the accents are UTF-8.
        return "\uFEFF" + (listOf(headers) + rows).joinToString("") { row -> row.joinToString("$separator") { cell(it, separator) } + "\r\n" }
    }

    /** Quoted when it must be; and a note that starts like a formula is kept as words. */
    private fun cell(text: String, separator: Char): String {
        val safe = if (text.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$text" else text
        return if (safe.any { it == separator || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}
