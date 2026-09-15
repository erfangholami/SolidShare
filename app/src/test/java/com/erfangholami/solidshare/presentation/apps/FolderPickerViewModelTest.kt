package com.erfangholami.solidshare.presentation.apps

import com.erfangholami.solidshare.data.repo.auth.AuthRepository
import com.erfangholami.solidshare.data.repo.file.FileRepository
import com.erfangholami.solidshare.domain.error.ErrorPresenter
import com.erfangholami.solidshare.domain.model.ContainerItem
import com.erfangholami.solidshare.domain.model.ResourceType
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/**
 * The picker turns a pod into a walkable tree, so the breadcrumb and the up control are the parts
 * that can be wrong without anyone noticing until a grant lands on the wrong folder.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FolderPickerViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val alice = "https://alice.pod.example/profile/card#me"
    private val root = "https://alice.pod.example/"

    private val authRepository = mockk<AuthRepository>(relaxed = true) {
        every { getStorages(alice) } returns listOf(root)
    }

    private val fileRepository = mockk<FileRepository>(relaxed = true)
    private val errors = mockk<ErrorPresenter>(relaxed = true)

    private fun viewModel() = FolderPickerViewModel(authRepository, fileRepository, errors)

    private fun container(uri: String) = ContainerItem(
        identifier = uri,
        isContainer = true,
        name = uri.trimEnd('/').substringAfterLast('/'),
        extension = null,
        mimeType = null,
        resourceType = ResourceType.FOLDER,
        resourceTypes = emptyList(),
        sizeBytes = null,
        lastModified = null,
        etag = null,
    )

    private fun file(uri: String) = container(uri).copy(isContainer = false, resourceType = ResourceType.DOCUMENT)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `it opens the storage root and lists only containers`() = runTest(dispatcher) {
        coEvery { fileRepository.getContainerContents(alice, root, any()) } returns listOf(
            container("${root}notes/"),
            file("${root}README.md"),
        )
        val viewModel = viewModel()

        viewModel.start(alice)
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(root, state.current)
        assertEquals(listOf("${root}notes/"), state.folders)
        assertFalse(state.canGoUp)
    }

    @Test
    fun `the breadcrumb runs from the storage root to where you are`() = runTest(dispatcher) {
        coEvery { fileRepository.getContainerContents(alice, any(), any()) } returns emptyList()
        val viewModel = viewModel()

        viewModel.start(alice)
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.open("${root}notes/2026/")
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            listOf(root, "${root}notes/", "${root}notes/2026/"),
            viewModel.uiState.value.trail,
        )
        assertTrue(viewModel.uiState.value.canGoUp)
    }

    @Test
    fun `going up lands on the parent, and stops at the storage root`() = runTest(dispatcher) {
        coEvery { fileRepository.getContainerContents(alice, any(), any()) } returns emptyList()
        val viewModel = viewModel()

        viewModel.start(alice)
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.open("${root}notes/2026/")
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.goUp()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("${root}notes/", viewModel.uiState.value.current)

        viewModel.goUp()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(root, viewModel.uiState.value.current)

        viewModel.goUp()
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(root, viewModel.uiState.value.current)
    }

    @Test
    fun `a folder that cannot be listed reports instead of showing the previous one's contents`() =
        runTest(dispatcher) {
            coEvery { fileRepository.getContainerContents(alice, root, any()) } returns listOf(
                container("${root}notes/"),
            )
            coEvery { fileRepository.getContainerContents(alice, "${root}notes/", any()) } throws
                IllegalStateException("403")
            val viewModel = viewModel()

            viewModel.start(alice)
            dispatcher.scheduler.advanceUntilIdle()
            viewModel.open("${root}notes/")
            dispatcher.scheduler.advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.folders.isEmpty())
            assertFalse(state.isLoading)
        }

    @Test
    fun `an account with no storage has nothing to browse`() = runTest(dispatcher) {
        every { authRepository.getStorages(alice) } returns emptyList()
        val viewModel = viewModel()

        viewModel.start(alice)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.current)
        assertTrue(viewModel.uiState.value.trail.isEmpty())
    }
}
