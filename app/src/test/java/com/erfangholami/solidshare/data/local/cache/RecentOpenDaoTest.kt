package com.erfangholami.solidshare.data.local.cache

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecentOpenDaoTest {

    private lateinit var db: SolidCacheDatabase
    private lateinit var dao: RecentOpenDao

    @Before
    fun setUp() {
        db = inMemoryCacheDb()
        dao = db.recentOpenDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun observeRecentlyOpened_returnsCachedFilesNewestFirst() = runTest {
        db.resourceDao().upsertAll(
            listOf(resourceEntity("a.txt"), resourceEntity("b.txt"), resourceEntity("c.txt")),
        )
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "b.txt", openedAt = 10))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "c.txt", openedAt = 30))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "a.txt", openedAt = 20))

        assertEquals(
            listOf("c.txt", "a.txt", "b.txt"),
            dao.observeRecentlyOpened(TEST_WEB_ID, 5).first().map { it.name },
        )
        assertEquals(
            listOf("c.txt", "a.txt"),
            dao.observeRecentlyOpened(TEST_WEB_ID, 2).first().map { it.name },
        )
    }

    @Test
    fun observeRecentlyOpened_skipsFoldersDeletedAndUncachedRows() = runTest {
        db.resourceDao().upsertAll(
            listOf(
                resourceEntity("gone.txt", syncState = SyncState.PENDING_DELETE),
                resourceEntity("folder", isContainer = true),
            ),
        )
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "gone.txt", openedAt = 1))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "folder/", openedAt = 2))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "never-cached.txt", openedAt = 3))

        assertTrue(dao.observeRecentlyOpened(TEST_WEB_ID, 5).first().isEmpty())
    }

    @Test
    fun reopening_movesAFileToTheFront() = runTest {
        db.resourceDao().upsertAll(listOf(resourceEntity("a.txt"), resourceEntity("b.txt")))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "a.txt", openedAt = 1))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "b.txt", openedAt = 2))
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "a.txt", openedAt = 3))

        assertEquals(
            listOf("a.txt", "b.txt"),
            dao.observeRecentlyOpened(TEST_WEB_ID, 5).first().map { it.name },
        )
    }

    @Test
    fun trim_keepsOnlyTheNewestRows() = runTest {
        db.resourceDao().upsertAll((1..5).map { resourceEntity("$it.txt") })
        (1..5).forEach { n ->
            dao.upsert(RecentOpenEntity(TEST_WEB_ID, "$TEST_CONTAINER$n.txt", openedAt = n.toLong()))
        }

        dao.trim(TEST_WEB_ID, keep = 2)

        assertEquals(
            listOf("5.txt", "4.txt"),
            dao.observeRecentlyOpened(TEST_WEB_ID, 10).first().map { it.name },
        )
    }

    @Test
    fun purgeForWebId_leavesOtherAccountsAlone() = runTest {
        val bob = "https://bob.example/profile/card#me"
        db.resourceDao().upsertAll(
            listOf(resourceEntity("a.txt"), resourceEntity("a.txt", webId = bob)),
        )
        dao.upsert(RecentOpenEntity(TEST_WEB_ID, TEST_CONTAINER + "a.txt", openedAt = 1))
        dao.upsert(RecentOpenEntity(bob, TEST_CONTAINER + "a.txt", openedAt = 1))

        dao.purgeForWebId(TEST_WEB_ID)

        assertTrue(dao.observeRecentlyOpened(TEST_WEB_ID, 5).first().isEmpty())
        assertEquals(1, dao.observeRecentlyOpened(bob, 5).first().size)
    }
}
