package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.ShortcutEntity
import com.example.data.local.SitePermissionEntity
import com.example.data.local.YakuzaDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `room database persists bookmarks history shortcuts downloads and permissions`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, YakuzaDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      db.bookmarkDao().upsert(BookmarkEntity("bm1", "GitHub", "https://github.com", "Dev", 10L, 10L))
      db.historyDao().upsert(HistoryEntity("h1", "MDN", "https://developer.mozilla.org", 20L))
      db.shortcutDao().upsertAll(listOf(ShortcutEntity("s1", "Wiki", "https://wikipedia.org", 0)))
      db.downloadDao().upsert(
        DownloadEntity("d1", "doc.pdf", "https://example.org/doc.pdf", "application/pdf", "/tmp/doc.pdf", 100L, 100L, "COMPLETED", null, 30L)
      )
      db.sitePermissionDao().upsert(SitePermissionEntity("https://example.org", "Camera", true, 40L))

      assertEquals(1, db.bookmarkDao().observeAll().first().size)
      assertEquals("GitHub", db.bookmarkDao().observeAll().first().first().title)
      assertEquals(1, db.historyDao().observeRecent().first().size)
      assertEquals(1, db.shortcutDao().count())
      assertEquals(1, db.downloadDao().observeAll().first().size)
      assertEquals(true, db.sitePermissionDao().get("https://example.org", "Camera")?.granted)

      db.historyDao().clearAll()
      assertEquals(0, db.historyDao().observeRecent().first().size)
    } finally {
      db.close()
    }
  }
}
