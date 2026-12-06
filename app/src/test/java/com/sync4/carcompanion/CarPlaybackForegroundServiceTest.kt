package com.sync4.carcompanion

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.sync4.carcompanion.media.CarPlaybackForegroundService
import com.sync4.carcompanion.state.CompanionStateRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Uzun yol arka plan medya servisi ve karartma modu durum testleri. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarPlaybackForegroundServiceTest {

    private lateinit var app: Application
    private val repo = CompanionStateRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        repo.setBackgroundPlaybackActive(false)
        repo.setPocketDimMode(false)
    }

    @After
    fun tearDown() {
        repo.setBackgroundPlaybackActive(false)
        repo.setPocketDimMode(false)
    }

    @Test
    fun repository_updatesBackgroundPlaybackAndPocketDimStates() {
        assertFalse(repo.isBackgroundPlaybackActive.value)
        assertFalse(repo.isPocketDimMode.value)

        repo.setBackgroundPlaybackActive(true)
        repo.setPocketDimMode(true)
        assertTrue(repo.isBackgroundPlaybackActive.value)
        assertTrue(repo.isPocketDimMode.value)

        repo.setBackgroundPlaybackActive(false)
        repo.setPocketDimMode(false)
        assertFalse(repo.isBackgroundPlaybackActive.value)
        assertFalse(repo.isPocketDimMode.value)
    }

    @Test
    fun startHelper_dispatchesForegroundMediaPlaybackIntent() {
        CarPlaybackForegroundService.start(app)

        val startedIntent = shadowOf(app).nextStartedService
        assertNotNull(startedIntent)
        assertEquals(CarPlaybackForegroundService::class.java.name, startedIntent.component?.className)
        assertEquals("com.sync4.carcompanion.media.ACTION_START", startedIntent.action)
    }

    @Test
    fun serviceLifecycle_startActivatesAndCreatesChannel_stopDeactivates() {
        val startIntent = Intent(app, CarPlaybackForegroundService::class.java).apply {
            action = "com.sync4.carcompanion.media.ACTION_START"
        }
        val controller = Robolectric.buildService(CarPlaybackForegroundService::class.java, startIntent)
            .create()
            .startCommand(0, 0)

        assertTrue(repo.isBackgroundPlaybackActive.value)
        assertNull(controller.get().onBind(Intent()))

        val notifManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(notifManager.getNotificationChannel("car_media_playback_channel"))

        val stopIntent = Intent(app, CarPlaybackForegroundService::class.java).apply {
            action = "com.sync4.carcompanion.media.ACTION_STOP"
        }
        controller.withIntent(stopIntent).startCommand(0, 0)
        assertFalse(repo.isBackgroundPlaybackActive.value)

        controller.destroy()
    }

    @Test
    fun stopHelper_whenNotRunning_resetsBackgroundPlaybackFlag() {
        repo.setBackgroundPlaybackActive(true)
        CarPlaybackForegroundService.stop(app)
        assertFalse(repo.isBackgroundPlaybackActive.value)
    }
}
