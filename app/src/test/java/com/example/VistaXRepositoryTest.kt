package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KeystoreTokenStore
import com.example.data.local.PreferencesStore
import com.example.data.local.VistaXDatabase
import com.example.data.repository.VistaXRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VistaXRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: VistaXDatabase
    private lateinit var repository: VistaXRepository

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
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `profile isolation separates watchlist history and kids catalogue`() = runBlocking {
        val profiles = repository.getProfiles()
        val nadia = profiles.first { it.id == "p1" }
        val callum = profiles.first { it.id == "p2" }
        val kids = profiles.first { it.id == "p3" }

        // Nadia has initial progress and watchlist; Callum has different watchlist & empty history; Kids is filtered
        val nadiaWatchlist = repository.getWatchlistIds(nadia.id)
        val callumWatchlist = repository.getWatchlistIds(callum.id)
        val kidsWatchlist = repository.getWatchlistIds(kids.id)

        assertTrue(nadiaWatchlist.contains("after_the_rain"))
        assertFalse(callumWatchlist.contains("after_the_rain"))
        assertTrue(callumWatchlist.contains("flatmates"))
        assertTrue(kidsWatchlist.isEmpty())

        assertTrue(repository.getProgressList(nadia.id).isNotEmpty())
        assertTrue(repository.getProgressList(callum.id).isEmpty())
        assertTrue(repository.getProgressList(kids.id).isEmpty())

        val nadiaCatalog = repository.getProgrammes(nadia)
        val kidsCatalog = repository.getProgrammes(kids)
        assertTrue(nadiaCatalog.any { it.id == "after_the_rain" })
        assertFalse(kidsCatalog.any { it.id == "after_the_rain" })
        assertFalse(kidsCatalog.any { it.id == "the_harbour" })
        assertTrue(kidsCatalog.all { it.isKidsEligible })
    }

    @Test
    fun `progress conflict policy rejects stale sequence and honours intentional restart`() = runBlocking {
        val profileId = "p2"
        val epId = "after_the_rain_s1e1"

        // Save seq 1 at 5s
        val p1 = repository.saveProgress(
            profileId = profileId,
            episodeId = epId,
            sessionId = "sess_a",
            positionSeconds = 5.0,
            durationSeconds = 24.0,
            watchDeltaSeconds = 5.0,
            updateSequence = 1
        )
        assertEquals(5.0, p1.positionSeconds, 0.01)

        // Save seq 2 at 14s
        val p2 = repository.saveProgress(
            profileId = profileId,
            episodeId = epId,
            sessionId = "sess_a",
            positionSeconds = 14.0,
            durationSeconds = 24.0,
            watchDeltaSeconds = 9.0,
            updateSequence = 2
        )
        assertEquals(14.0, p2.positionSeconds, 0.01)
        assertEquals(14.0, p2.accumulatedWatchSeconds, 0.01)

        // Stale seq 1 arrives late for same session -> must NOT regress 14s back to 3s
        val staleResult = repository.saveProgress(
            profileId = profileId,
            episodeId = epId,
            sessionId = "sess_a",
            positionSeconds = 3.0,
            durationSeconds = 24.0,
            watchDeltaSeconds = 0.0,
            updateSequence = 1
        )
        assertEquals(14.0, staleResult.positionSeconds, 0.01)
        assertEquals(2, staleResult.updateSequence)

        // Intentional restart resets position to 0.0 while keeping accumulatedWatchSeconds
        val restarted = repository.saveProgress(
            profileId = profileId,
            episodeId = epId,
            sessionId = "sess_b",
            positionSeconds = 0.0,
            durationSeconds = 24.0,
            watchDeltaSeconds = 0.0,
            updateSequence = 1,
            isIntentionalRestart = true
        )
        assertEquals(0.0, restarted.positionSeconds, 0.01)
        assertEquals(14.0, restarted.accumulatedWatchSeconds, 0.01)

        // Offline queue captured all 4 progress dispatches
        assertEquals(4, repository.getPendingProgressCount())
    }

    @Test
    fun `playback authorization enforces availability kids gate and premium sandbox`() = runBlocking {
        val profiles = repository.getProfiles()
        val nadia = profiles.first { it.id == "p1" }
        val kids = profiles.first { it.id == "p3" }

        // Available episode succeeds on Free tier (with ad cue)
        val okRes = repository.authorizePlayback(nadia, "episode", "after_the_rain_s1e1")
        assertTrue(okRes.isSuccess)
        assertEquals("Test Advert · Manchester Arts Showcase (Demo)", okRes.getOrNull()?.adCueLabel)

        // Unavailable expired episode fails
        val expiredEp = repository.authorizePlayback(nadia, "episode", "after_the_rain_s1e4")
        assertTrue(expiredEp.isFailure)

        // Kids profile blocked from After the Rain
        val kidsBlocked = repository.authorizePlayback(kids, "episode", "after_the_rain_s1e1")
        assertTrue(kidsBlocked.isFailure)

        // Premium episode blocked on Free tier, unlocked after Premium Sandbox simulation (ad-free)
        val lockedPremium = repository.authorizePlayback(nadia, "episode", "after_the_rain_s1e5")
        assertTrue(lockedPremium.isFailure)

        val sub = repository.simulateSubscriptionTier("plan_premium")
        assertEquals("premium", sub.tier)
        assertTrue(sub.adFree)

        val unlockedPremium = repository.authorizePlayback(nadia, "episode", "after_the_rain_s1e5")
        assertTrue(unlockedPremium.isSuccess)
        assertNull(unlockedPremium.getOrNull()?.adCueLabel)
    }

    @Test
    fun `token store saves reads and clears bearer token`() = runBlocking {
        val store = KeystoreTokenStore(context)
        store.saveToken("jwt_test_token_123")
        assertEquals("jwt_test_token_123", store.readToken())
        store.clearToken()
        assertNull(store.readToken())
    }
}
