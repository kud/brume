package app.beansontoast.brume.playback

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.core.export.ExportFormat
import app.beansontoast.brume.core.journal.EndedBy
import app.beansontoast.brume.core.journal.ListeningSession
import app.beansontoast.brume.data.BrumeDatabase
import app.beansontoast.brume.data.Journal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** Brume closed by the system while a sound played: the night is logged once, on the next start. Invented data. */
@RunWith(RobolectricTestRunner::class)
class OpenSessionPlayerTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = app.getSharedPreferences("player", Context.MODE_PRIVATE)
    private val db = Room.inMemoryDatabaseBuilder(app, BrumeDatabase::class.java).allowMainThreadQueries().build()

    @Test fun `a session cut short is logged on the next start, once`() = runBlocking {
        val night = ListeningSession(1_767_398_400_000, 14_400, "BROWN", 0.3f, null, null, EndedBy.INTERRUPTED)
        prefs.edit().putString("open_session", ExportFormat.encodeSession(night)).commit()
        repeat(2) {
            val job = Job()
            Player(app, Journal(db.journal()), CoroutineScope(Dispatchers.Default + job))
            job.children.forEach { it.join() }
        }
        val row = db.journal().allSessions().single()
        assertEquals(14_400L, row.seconds)
        assertEquals("INTERRUPTED", row.endedBy)
        assertFalse(prefs.contains("open_session"))
        db.close()
    }

    @Test fun `playing keeps the note`() {
        val job = Job()
        val player = Player(app, Journal(db.journal()), CoroutineScope(Dispatchers.Main + job))
        player.play()
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        val note = ExportFormat.decodeSession(prefs.getString("open_session", "")!!)
        assertTrue("$note", note != null && note.endedBy == EndedBy.INTERRUPTED && note.noise == "PINK")
        job.cancel()
        db.close()
    }
}
