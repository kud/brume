package app.beansontoast.brume.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.beansontoast.brume.data.BrumeDatabase
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncedTablesTest {
    /** A table added to the database and forgotten here would wait for the app to close before it syncs. */
    @Test fun `a change to any table asks for a sync`() {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), BrumeDatabase::class.java)
            .allowMainThreadQueries().build()
        val system = setOf("android_metadata", "room_master_table", "sqlite_sequence")
        val tables = mutableSetOf<String>()
        db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { c ->
            while (c.moveToNext()) tables += c.getString(0)
        }
        assertEquals(tables - system, Sync.SYNCED_TABLES.toSet())
        db.close()
    }
}
