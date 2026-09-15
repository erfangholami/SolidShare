package com.erfangholami.solidshare.data.repo.apps

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.erfangholami.androidsolidservices.host.grant.DataStoreAppGrantStore
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppGrantRepositoryTest {

    private lateinit var file: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: AppGrantRepositoryImplementation

    private val alice = "https://alice.pod.example/profile/card#me"
    private val ben = "https://ben.pod.example/profile/card#me"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        file = File(context.cacheDir, "app-grants-${System.nanoTime()}.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create { file }
        repository = AppGrantRepositoryImplementation(DataStoreAppGrantStore(dataStore))
    }

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun `a grant is observed for its own account only`() = runTest {
        repository.grant("com.example.notes", alice, "Notes", AccessLevel.EDIT, listOf(GrantTarget.Pod))

        val forAlice = repository.observeGrants(alice).first()
        val forBen = repository.observeGrants(ben).first()

        assertEquals(1, forAlice.size)
        assertEquals("com.example.notes", forAlice.single().packageName)
        assertEquals(AccessLevel.EDIT, forAlice.single().entries.single().level)
        assertTrue(forBen.isEmpty())
    }

    @Test
    fun `granting again replaces what the app held`() = runTest {
        repository.grant("com.example.notes", alice, "Notes", AccessLevel.VIEW, listOf(GrantTarget.Pod))
        repository.grant(
            packageName = "com.example.notes",
            webId = alice,
            appLabel = "Notes",
            level = AccessLevel.FULL,
            targets = listOf(GrantTarget.Resource("https://alice.pod.example/notes/")),
        )

        val grant = repository.getGrant("com.example.notes", alice)

        assertEquals(1, grant?.entries?.size)
        assertEquals(AccessLevel.FULL, grant?.entries?.single()?.level)
        assertEquals(
            GrantTarget.Resource("https://alice.pod.example/notes/"),
            grant?.entries?.single()?.target,
        )
    }

    @Test
    fun `duplicate targets collapse into one entry`() = runTest {
        repository.grant(
            packageName = "com.example.notes",
            webId = alice,
            appLabel = "Notes",
            level = AccessLevel.EDIT,
            targets = listOf(GrantTarget.Pod, GrantTarget.Pod),
        )

        assertEquals(1, repository.getGrant("com.example.notes", alice)?.entries?.size)
    }

    @Test
    fun `revoke removes one app and leaves the others`() = runTest {
        repository.grant("com.example.notes", alice, "Notes", AccessLevel.EDIT, listOf(GrantTarget.Pod))
        repository.grant("com.example.backup", alice, "Backup", AccessLevel.FULL, listOf(GrantTarget.Pod))

        repository.revoke("com.example.notes", alice)

        assertNull(repository.getGrant("com.example.notes", alice))
        assertEquals(1, repository.observeGrants(alice).first().size)
    }

    @Test
    fun `signing an account out clears its grants through the lifecycle hook`() = runTest {
        repository.grant("com.example.notes", alice, "Notes", AccessLevel.EDIT, listOf(GrantTarget.Pod))
        repository.grant("com.example.notes", ben, "Notes", AccessLevel.EDIT, listOf(GrantTarget.Pod))

        repository.clearCache(alice)

        assertTrue(repository.observeGrants(alice).first().isEmpty())
        assertEquals(1, repository.observeGrants(ben).first().size)
    }

    @Test
    fun `the lifecycle hook drains nothing, because a grant is never queued`() = runTest {
        assertTrue(repository.drain(alice))
        assertEquals("apps", repository.moduleId)
    }
}
