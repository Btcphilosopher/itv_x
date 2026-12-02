package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KeystoreTokenStore
import com.example.data.local.PreferencesStore
import com.example.data.local.VistaXDatabase
import com.example.data.repository.VistaXRepository
import com.example.player.PlaybackController
import com.example.player.QualityCap
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.theme.VistaXTheme
import com.example.ui.viewmodel.VistaXViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class VistaXComposeCujTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VistaXDatabase
    private lateinit var repository: VistaXRepository
    private lateinit var viewModel: VistaXViewModel
    private lateinit var playbackController: PlaybackController

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VistaXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = PreferencesStore(context)
        runBlocking { prefs.setSimulateOffline(true) }
        repository = VistaXRepository(
            context = context,
            preferencesStore = prefs,
            tokenStore = KeystoreTokenStore(context),
            db = db
        )
        viewModel = VistaXViewModel(repository)
        playbackController = PlaybackController(context)
    }

    @After
    fun tearDown() {
        playbackController.release()
        db.close()
    }

    @Test
    fun `home screen displays featured drama live channels and conditional continue watching`() {
        composeRule.setContent {
            VistaXTheme {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateDetail = {},
                    onWatchNow = {},
                    onNavigateSearch = {},
                    onNavigateLiveChannel = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("AFTER THE RAIN").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("AFTER THE RAIN").assertIsDisplayed()
        composeRule.onNodeWithText("One city. A thousand untold stories.").assertIsDisplayed()
        composeRule.onNodeWithText("Live now").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_vx1").assertIsDisplayed()
        composeRule.onNodeWithTag("watch_now_button").assertIsDisplayed()

        // Scroll to Continue watching (present when Nadia p1 has history)
        composeRule.onNodeWithTag("home_feed_list").performScrollToNode(hasText("Continue watching"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Continue watching").assertIsDisplayed()

        // Switching to Callum (p2, no history) removes Continue watching
        val callum = viewModel.uiState.value.profiles.first { it.id == "p2" }
        viewModel.selectProfile(callum)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Picked for Callum").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Continue watching").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `detail screen displays episodes season selector and details tab`() {
        composeRule.setContent {
            VistaXTheme {
                DetailScreen(
                    programmeId = "after_the_rain",
                    viewModel = viewModel,
                    onBack = {},
                    onPlayEpisode = { _, _ -> }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("After the Rain").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("After the Rain").assertIsDisplayed()
        composeRule.onNodeWithText("Drama · 6 episodes").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_list").performScrollToNode(hasText("1. The Arrival"))
        composeRule.onNodeWithText("1. The Arrival").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_list").performScrollToNode(hasText("2. Crossed Paths"))
        composeRule.onNodeWithText("2. Crossed Paths").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_list").performScrollToNode(hasText("3. What Remains"))
        composeRule.onNodeWithText("3. What Remains").assertIsDisplayed()

        // Switch to Details tab and verify notice & provenance
        composeRule.onNodeWithTag("detail_list").performScrollToNode(hasText("Details"))
        composeRule.onNodeWithTag("tab_details").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("About After the Rain").assertIsDisplayed()
    }

    @Test
    fun `player controls toggle captions quality cap and expired session renewal`() {
        composeRule.setContent {
            VistaXTheme {
                PlayerScreen(
                    targetType = "episode",
                    targetId = "after_the_rain_s1e1",
                    restartFromZero = false,
                    viewModel = viewModel,
                    playbackController = playbackController,
                    onSelectNextEpisode = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("The Arrival").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Captions toggle flips controller state
        assertFalse(playbackController.state.value.captionsEnabled)
        composeRule.onNodeWithTag("captions_button").performClick()
        composeRule.waitForIdle()
        assertTrue(playbackController.state.value.captionsEnabled)

        // Quality cap selection updates controller
        playbackController.setQualityCap(QualityCap.SD_480)
        assertEquals(QualityCap.SD_480, playbackController.state.value.qualityCap)

        // Up next displays Crossed Paths (scroll LazyColumn if needed)
        composeRule.onNodeWithTag("player_info_list").performScrollToNode(hasText("2. Crossed Paths"))
        composeRule.onNodeWithText("Up next").assertIsDisplayed()
        composeRule.onNodeWithText("2. Crossed Paths").assertIsDisplayed()

        // Simulate expired session -> Renew & Resume button appears and clears error on renewal
        composeRule.waitUntil(timeoutMillis = 5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            viewModel.uiState.value.activeSession != null
        }
        playbackController.simulateExpiredSessionFailure()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("renew_session_button").assertIsDisplayed()
        composeRule.onNodeWithTag("renew_session_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            !playbackController.state.value.sessionExpired
        }
    }
}
