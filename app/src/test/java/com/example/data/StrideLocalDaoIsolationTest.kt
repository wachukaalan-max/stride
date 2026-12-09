package com.example.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StrideLocalDaoIsolationTest {
    private lateinit var database: StrideLocalDatabase
    private lateinit var dao: StrideLocalDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            StrideLocalDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.strideLocalDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun accountLookupAndDeletionAreScopedToOwner() = runBlocking {
        dao.upsertAccount(LocalAccountEntity("shared-id", "user-a", "A", "Cash", 100))
        dao.upsertAccount(LocalAccountEntity("other-id", "user-b", "B", "Cash", 200))

        assertNull(dao.getAccountById("other-id", "user-a"))
        assertNotNull(dao.getAccountById("shared-id", "user-a"))

        dao.deleteAccount("other-id", "user-a")

        assertEquals(1, dao.observeAccounts("user-b").first().size)
        assertEquals(0, dao.observeAccounts("user-a").first().size)
    }

    @Test
    fun assetAndAiHistoryDeletionAreScopedToOwner() = runBlocking {
        dao.upsertAsset(LocalAssetEntity("asset-a", "user-a", "A", "Cash", 100))
        dao.upsertAsset(LocalAssetEntity("asset-b", "user-b", "B", "Cash", 200))
        dao.insertAiMessage(LocalAiMessageEntity("msg-a", "user-a", "user", "A", false, false))
        dao.insertAiMessage(LocalAiMessageEntity("msg-b", "user-b", "user", "B", false, false))

        dao.deleteAsset("asset-b", "user-a")
        dao.deleteAiMessagesByIds(listOf("msg-b"), "user-a")

        assertEquals(1, dao.observeAssets("user-b").first().size)
        assertEquals(1, dao.observeAiMessages("user-b").first().size)
    }
}
