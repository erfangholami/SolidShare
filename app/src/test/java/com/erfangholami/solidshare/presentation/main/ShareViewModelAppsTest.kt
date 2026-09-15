package com.erfangholami.solidshare.presentation.main

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant
import com.erfangholami.androidsolidservices.shared.model.grant.GrantEntry
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.solidshare.data.repo.apps.AppGrantRepository
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.data.repo.notifications.NotificationsBadgeStore
import com.erfangholami.solidshare.data.repo.notifications.NotificationsRepository
import com.erfangholami.solidshare.data.repo.outbox.OutboxRepository
import com.erfangholami.solidshare.data.repo.sharing.ReceivedSharesSignal
import com.erfangholami.solidshare.data.repo.sharing.SharingRepository
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.presentation.sharing.SharedEntityRegistry
import com.erfangholami.solidshare.util.StringProvider
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Apps tab reads the grant store rather than the pod, so it has to follow the active account
 * and survive a store that cannot be read.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareViewModelAppsTest {

    private val dispatcher = StandardTestDispatcher()

    private val alice = "https://alice.pod.example/profile/card#me"
    private val ben = "https://ben.pod.example/profile/card#me"

    private val activeWebId = MutableStateFlow<String?>(null)

    private val aliceGrants = MutableStateFlow(
        listOf(grant("com.example.notes", alice, "Notes")),
    )
    private val benGrants = MutableStateFlow(
        listOf(
            grant("com.example.backup", ben, "Backup"),
            grant("com.example.notes", ben, "Notes"),
        ),
    )

    private val authRepository = mockk<AuthRepository>(relaxed = true) {
        every { activeWebIdFlow } returns activeWebId
        every { activeProfileFlow } returns emptyFlow()
        coEvery { getActiveWebId() } answers { activeWebId.value }
    }

    private val appGrantRepository = mockk<AppGrantRepository>(relaxed = true) {
        every { observeGrants(alice) } returns aliceGrants
        every { observeGrants(ben) } returns benGrants
    }

    private val sharingRepository = mockk<SharingRepository>(relaxed = true)

    private fun viewModel() = ShareViewModel(
        application = ApplicationProvider.getApplicationContext<Application>(),
        stringProvider = mockk(relaxed = true),
        authRepository = authRepository,
        sharingRepository = sharingRepository,
        notificationsRepository = mockk<NotificationsRepository>(relaxed = true),
        fileRepository = mockk<FileRepository>(relaxed = true),
        badgeStore = mockk<NotificationsBadgeStore>(relaxed = true),
        receivedSharesSignal = mockk<ReceivedSharesSignal>(relaxed = true) {
            every { changed } returns MutableSharedFlow()
        },
        workManager = mockk<WorkManager>(relaxed = true),
        outboxRepository = mockk<OutboxRepository>(relaxed = true),
        appGrantRepository = appGrantRepository,
        entityRegistry = SharedEntityRegistry(emptySet()),
        errors = mockk<ErrorPresenter>(relaxed = true),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the apps list is empty until an account is active`() = runTest(dispatcher) {
        val viewModel = viewModel()
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.apps.isEmpty())
    }

    @Test
    fun `the apps list follows the active account`() = runTest(dispatcher) {
        val viewModel = viewModel()

        activeWebId.value = alice
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("com.example.notes"), viewModel.uiState.value.apps.map { it.packageName })

        activeWebId.value = ben
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            listOf("com.example.backup", "com.example.notes"),
            viewModel.uiState.value.apps.map { it.packageName },
        )
    }

    @Test
    fun `a new grant for the active account reaches the list without a reload`() = runTest(dispatcher) {
        val viewModel = viewModel()
        activeWebId.value = alice
        dispatcher.scheduler.advanceUntilIdle()

        aliceGrants.value = aliceGrants.value + grant("com.example.reader", alice, "Reader")
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.apps.size)
    }

    @Test
    fun `an unreadable grant store leaves the tab empty rather than failing the screen`() = runTest(dispatcher) {
        every { appGrantRepository.observeGrants(alice) } returns flow { throw IllegalStateException("unreadable") }
        val viewModel = viewModel()

        activeWebId.value = alice
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.apps.isEmpty())
    }

    @Test
    fun `a row carries the level and the label the grant was made under`() = runTest(dispatcher) {
        val viewModel = viewModel()

        activeWebId.value = alice
        dispatcher.scheduler.advanceUntilIdle()

        val row = viewModel.uiState.value.apps.single()
        assertEquals(AccessLevel.EDIT, row.level)
        assertEquals("Notes", row.label)
    }

    private fun grant(packageName: String, webId: String, label: String) = AppGrant(
        packageName = packageName,
        webId = webId,
        appLabel = label,
        entries = listOf(GrantEntry(GrantTarget.Pod, AccessLevel.EDIT)),
        grantedAt = "2026-09-14T10:00:00Z",
    )
}
