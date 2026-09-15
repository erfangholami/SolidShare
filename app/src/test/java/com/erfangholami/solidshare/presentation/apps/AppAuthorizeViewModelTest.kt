package com.erfangholami.solidshare.presentation.apps

import com.erfangholami.androidsolidservices.shared.model.grant.AccessLevel
import com.erfangholami.androidsolidservices.shared.model.grant.AccessRequest
import com.erfangholami.androidsolidservices.shared.model.grant.AppGrant
import com.erfangholami.androidsolidservices.shared.model.grant.GrantTarget
import com.erfangholami.androidsolidservices.shared.model.grant.RequestedTarget
import com.erfangholami.solidshare.data.repo.apps.AppGrantRepository
import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.model.PublicProfile
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppAuthorizeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val alice = "https://alice.pod.example/profile/card#me"
    private val ben = "https://ben.pod.example/profile/card#me"

    private val profiles = MutableStateFlow(
        listOf(profile(alice, "Alice"), profile(ben, "Ben")),
    )

    private val authRepository = mockk<AuthRepository>(relaxed = true) {
        every { loggedInProfilesFlow } returns profiles
        coEvery { getActiveWebId() } returns alice
        every { getStorages(alice) } returns listOf("https://alice.pod.example/")
        every { getStorages(ben) } returns listOf(
            "https://ben.pod.example/",
            "https://ben.other.example/",
        )
    }

    private val appGrantRepository = mockk<AppGrantRepository>(relaxed = true)
    private val errors = mockk<ErrorPresenter>(relaxed = true)

    private fun viewModel() = AppAuthorizeViewModel(authRepository, appGrantRepository, errors)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a request with no targets asks for the whole pod at Edit`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.start(AccessRequest.DEFAULT)
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AccessLevel.EDIT, state.level)
        assertEquals(listOf(GrantTarget.Pod), state.targets)
        assertEquals(alice, state.selectedWebId)
        assertTrue(state.canGrant)
    }

    @Test
    fun `a path resolves against every storage root of the chosen account`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.start(
            AccessRequest(level = AccessLevel.EDIT, targets = listOf(RequestedTarget.Path("notes/"))),
        )
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.selectAccount(ben)

        assertEquals(
            listOf(
                GrantTarget.Resource("https://ben.pod.example/notes/"),
                GrantTarget.Resource("https://ben.other.example/notes/"),
            ),
            viewModel.uiState.value.targets,
        )
    }

    @Test
    fun `the user can narrow the level and drop a target`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.start(
            AccessRequest(
                level = AccessLevel.FULL,
                targets = listOf(RequestedTarget.Pod, RequestedTarget.Module("contacts")),
            ),
        )
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.selectLevel(AccessLevel.VIEW)
        viewModel.removeTarget(GrantTarget.Pod)

        val state = viewModel.uiState.value
        assertEquals(AccessLevel.VIEW, state.level)
        assertEquals(listOf(GrantTarget.Module("contacts")), state.targets)
    }

    @Test
    fun `allowing writes what the user chose, not what the app asked for`() = runTest(dispatcher) {
        val viewModel = viewModel()
        var granted: AppGrant? = null
        coEvery {
            appGrantRepository.grant(any(), any(), any(), any(), any())
        } answers {
            AppGrant(
                packageName = firstArg(),
                webId = secondArg(),
                appLabel = thirdArg(),
                entries = emptyList(),
                grantedAt = "2026-09-14T00:00:00Z",
            )
        }

        viewModel.start(AccessRequest(level = AccessLevel.FULL, targets = listOf(RequestedTarget.Pod)))
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.selectLevel(AccessLevel.VIEW)
        viewModel.grant("com.example.notes", "Notes") { _, grant -> granted = grant }
        dispatcher.scheduler.advanceUntilIdle()

        io.mockk.coVerify {
            appGrantRepository.grant(
                "com.example.notes",
                alice,
                "Notes",
                AccessLevel.VIEW,
                listOf(GrantTarget.Pod),
            )
        }
        assertEquals("com.example.notes", granted?.packageName)
    }

    @Test
    fun `an account with no storage cannot be granted anything`() = runTest(dispatcher) {
        every { authRepository.getStorages(alice) } returns emptyList()
        val viewModel = viewModel()

        viewModel.start(
            AccessRequest(level = AccessLevel.EDIT, targets = listOf(RequestedTarget.Path("notes/"))),
        )
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.targets.isEmpty())
        assertFalse(viewModel.uiState.value.canGrant)
    }

    @Test
    fun `starting twice does not restart the account collector`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.start(AccessRequest.DEFAULT)
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.selectAccount(ben)
        viewModel.start(AccessRequest(level = AccessLevel.VIEW, targets = listOf(RequestedTarget.Pod)))
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ben, state.selectedWebId)
        assertEquals(AccessLevel.EDIT, state.level)
    }

    private fun profile(webId: String, name: String) = PublicProfile(
        webId = webId,
        profileDocumentUrl = webId.substringBefore("#"),
        name = name,
        givenName = null,
        familyName = null,
        photoUri = null,
        emails = emptyList(),
        phones = emptyList(),
        organization = null,
        role = null,
        oidcIssuer = null,
    )
}
