package app.beansontoast.brume.core

import app.beansontoast.brume.core.export.ExportFormat
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.journal.ListeningSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenSessionTest {
    private val night = ListeningSession(1_767_398_400_000, 14_400, "BROWN", 0.3f, "RAIN", 0.25f, EndedBy.INTERRUPTED)

    @Test fun `the note kept while playing reads back as the session it described`() =
        assertEquals(night, ExportFormat.decodeSession(ExportFormat.encodeSession(night)))

    @Test fun `a damaged note is dropped`() {
        assertNull(ExportFormat.decodeSession(""))
        assertNull(ExportFormat.decodeSession(ExportFormat.encodeSession(night).dropLast(5)))
        assertNull(ExportFormat.decodeSession(ExportFormat.encodeSession(night).replace("14400", "-1")))
    }

    @Test fun `an interrupted session exports and imports like any other`() {
        val file = ExportFormat.read(ExportFormat.encode(ExportFormat.build("t", "0.1.0", emptyList(), listOf(night))))
        assertEquals("interrupted", file.sessions.single().endedBy)
        assertEquals(listOf(night), ExportFormat.toSessions(file))
    }
}
