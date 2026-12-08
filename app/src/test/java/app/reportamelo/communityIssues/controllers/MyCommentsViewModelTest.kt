package app.reportamelo.communityIssues.controllers

import app.reportamelo.commons.SuccessfulResult
import app.reportamelo.models.Comment
import app.reportamelo.models.PaginatedResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
class MyCommentsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun comment(id: String) = Comment(id = id, message = "Comment $id")

    private fun pageOf(comments: List<Comment>) = PaginatedResponse(
        documents = comments,
        total = comments.size,
        page = 1,
        documentsPerPage = 20,
        totalPages = 1,
        hasNext = false,
        hasPrev = false
    )

    private fun viewModel(provider: suspend (Int) -> PaginatedResponse<Comment>) =
        MyCommentsViewModel(
            listByUserProvider = provider,
            deleteCommentProvider = { SuccessfulResult.DELETED }
        )

    @Test
    fun `refresh reloads the first page without the full-screen loader`() =
        runTest(testDispatcher) {
            var serverComments = listOf(comment("c-1"))
            val requestedPages = mutableListOf<Int>()
            val viewModel = viewModel { page ->
                requestedPages += page
                pageOf(serverComments)
            }
            viewModel.fetchComments(page = 1)
            advanceUntilIdle()

            serverComments = listOf(comment("c-2"), comment("c-1"))
            viewModel.refresh()

            // PullToRefreshBox necesita el flag en cuanto se invoca onRefresh.
            assertTrue(viewModel.isRefreshing.value)
            assertFalse(viewModel.isLoading.value)

            advanceUntilIdle()

            assertFalse(viewModel.isRefreshing.value)
            assertEquals(listOf(1, 1), requestedPages)
            assertEquals(listOf("c-2", "c-1"), viewModel.comments.value.map { it.id })
        }

    @Test
    fun `a failed refresh keeps the current comments`() = runTest(testDispatcher) {
        var failing = false
        val viewModel = viewModel {
            if (failing) throw IllegalStateException("network down")
            pageOf(listOf(comment("c-1")))
        }
        viewModel.fetchComments(page = 1)
        advanceUntilIdle()

        failing = true
        viewModel.refresh()
        advanceUntilIdle()

        assertFalse(viewModel.isRefreshing.value)
        assertEquals(listOf("c-1"), viewModel.comments.value.map { it.id })
    }

    @Test
    fun `a second pull while refreshing does not start another request`() =
        runTest(testDispatcher) {
            var requests = 0
            val viewModel = viewModel {
                requests += 1
                pageOf(listOf(comment("c-1")))
            }

            viewModel.refresh()
            viewModel.refresh()
            advanceUntilIdle()

            assertEquals(1, requests)
            assertFalse(viewModel.isRefreshing.value)
        }
}
