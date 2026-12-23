package com.flowfolio.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.flowfolio.core.database.DefinitionDao
import com.flowfolio.core.database.DefinitionEntity
import com.flowfolio.core.database.TranslationDao
import com.flowfolio.core.database.TranslationEntity
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Without a connection the app opens, and Define answers from the dictionaries on the phone. */
@RunWith(AndroidJUnit4::class)
class OfflineTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val io = Dispatchers.Unconfined
    private val noNetwork = HttpGet { throw IOException("no network") }

    @Test
    fun `the notes for What's new are left out, not thrown, when there is no connection`() = runTest {
        val updates = Updates(context, io) { throw UpdateUnavailable(UpdateFailure.OFFLINE) }
        assertNull(updates.latestRelease())
    }

    @Test
    fun `an answer that is not a releases list is no notes either`() = runTest {
        assertNull(Updates(context, io) { "<html>Sign in to this Wi-Fi</html>" }.latestRelease())
    }

    @Test
    fun `Define keeps the phone's own answer when Wikipedia cannot be reached`() = runTest {
        val saved = SavedDefinitions()
        val entries = dictionary(saved).define("ephemeral")
        assertEquals(listOf("Wiktionary"), entries.map { it.source })
        assertEquals(listOf("ephemeral"), saved.words)
    }

    @Test
    fun `a word no dictionary on the phone has is simply not found`() = runTest {
        assertEquals(emptyList<Any>(), dictionary(SavedDefinitions()).define("zzyzxqv"))
    }

    private fun dictionary(saved: DefinitionDao) = DefaultDictionaryRepository(
        definitions = saved,
        translations = NoTranslations,
        wiktionary = WiktionaryStore(context, noNetwork, io),
        wordNet = WordNetStore(context, io),
        wikipedia = WikipediaStore(noNetwork, io),
        clock = { 0L },
        io = io
    )

    private class SavedDefinitions : DefinitionDao {
        val words = mutableListOf<String>()

        override suspend fun insert(definition: DefinitionEntity): Long {
            words += definition.word
            return words.size.toLong()
        }

        override fun observeAll(): Flow<List<DefinitionEntity>> = flowOf(emptyList())
        override fun observeForBook(bookId: String): Flow<List<DefinitionEntity>> = flowOf(emptyList())
        override fun observeWordCount(): Flow<Int> = flowOf(0)
        override fun observeCount(bookId: String): Flow<Int> = flowOf(0)
        override suspend fun delete(id: Long) = Unit
        override suspend fun deleteForBook(bookId: String) = Unit
        override suspend fun clear() = Unit
    }

    private object NoTranslations : TranslationDao {
        override suspend fun insert(translation: TranslationEntity): Long = 0
        override fun observeRecent(limit: Int): Flow<List<TranslationEntity>> = flowOf(emptyList())
        override fun observeWordCount(): Flow<Int> = flowOf(0)
        override fun observeCount(bookId: String): Flow<Int> = flowOf(0)
        override suspend fun delete(id: Long) = Unit
        override suspend fun clear() = Unit
    }
}
