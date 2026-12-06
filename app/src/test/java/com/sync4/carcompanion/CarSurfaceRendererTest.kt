package com.sync4.carcompanion

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.os.Looper
import android.view.Surface
import android.webkit.WebView
import androidx.car.app.SurfaceContainer
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import com.sync4.carcompanion.mirror.CarSurfaceRenderer
import com.sync4.carcompanion.state.CompanionStateRepository
import com.sync4.carcompanion.state.MirrorProfile
import com.sync4.carcompanion.state.MirrorStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** CarSurfaceRenderer yüzey yaşam döngüsü, kare çizimi ve dokunma yönlendirme testleri. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarSurfaceRendererTest {

    private lateinit var surfaceTexture: SurfaceTexture
    private lateinit var surface: Surface
    private lateinit var container: SurfaceContainer

    @Before
    fun setUp() {
        CompanionStateRepository.setMirrorStatus(MirrorStatus.Idle)
        surfaceTexture = SurfaceTexture(1)
        surface = Surface(surfaceTexture)
        container = SurfaceContainer(surface, 800, 480, 160)
    }

    @After
    fun tearDown() {
        CarSurfaceRenderer.onSurfaceDestroyed(container)
        surface.release()
        surfaceTexture.release()
        CompanionStateRepository.setMirrorStatus(MirrorStatus.Idle)
    }

    @Test
    fun surfaceLifecycle_availableVisibleAreaAndDestroyed_executesSafely() {
        CarSurfaceRenderer.onSurfaceAvailable(container)
        CarSurfaceRenderer.onVisibleAreaChanged(Rect(0, 0, 800, 480))
        CarSurfaceRenderer.onSurfaceDestroyed(container)
    }

    @Test
    fun submitBitmapFrame_doesNotOverwriteScreenMirrorServiceFrameCounter() {
        val expectedFrames = 120L
        CompanionStateRepository.setMirrorStatus(
            MirrorStatus.Active(
                profile = MirrorProfile.EGEA_UCONNECT_800,
                startedAtMillis = 1000L,
                capturedFrames = expectedFrames
            )
        )

        CarSurfaceRenderer.onSurfaceAvailable(container)
        val bitmap: Bitmap = createBitmap(320, 180)
        try {
            repeat(20) {
                CarSurfaceRenderer.submitBitmapFrame(bitmap)
            }
        } finally {
            bitmap.recycle()
        }

        val status = CompanionStateRepository.mirrorStatus.value as MirrorStatus.Active
        assertEquals(
            "CarSurfaceRenderer, ScreenMirrorService kare sayacını ezmemeli",
            expectedFrames,
            status.capturedFrames
        )
    }

    @Test
    fun attachWebView_clickScrollAndPlayPause_executeWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val webView = WebView(context).apply {
            layout(0, 0, 1080, 1920)
        }
        try {
            CarSurfaceRenderer.attachPhoneViews(webView)
            CarSurfaceRenderer.onSurfaceAvailable(container)

            CarSurfaceRenderer.onClick(400f, 240f)
            CarSurfaceRenderer.onScroll(0f, 120f)
            CarSurfaceRenderer.togglePlayPauseOnPhone()
            shadowOf(Looper.getMainLooper()).idle()

            assertNotNull(webView)
        } finally {
            CarSurfaceRenderer.detachPhoneViews(webView)
            webView.destroy()
        }
    }

    @Test
    fun fullscreenVideoMode_rendersPortraitAndLandscapeFramesSafely() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val customView = android.widget.FrameLayout(context)
        CarSurfaceRenderer.onSurfaceAvailable(container)
        CarSurfaceRenderer.setFullscreenVideoView(customView)

        val portrait = createBitmap(480, 960)
        val landscape = createBitmap(1280, 720)
        try {
            CarSurfaceRenderer.submitBitmapFrame(portrait)
            CarSurfaceRenderer.submitBitmapFrame(landscape)
        } finally {
            CarSurfaceRenderer.setFullscreenVideoView(null)
            portrait.recycle()
            landscape.recycle()
        }
    }

    @Test
    fun computeSourceAndDestRects_fordFocusSync4_fitsWithoutCroppingInPortraitAndLandscape() {
        // Yatay 20:9 (2400x1080) tam ekran -> 16:9 Ford Focus SYNC 4 (1280x720) tam sığmalı
        val (_, landscapeDst) = CarSurfaceRenderer.computeSourceAndDestRects(
            bitmapWidth = 2400,
            bitmapHeight = 1080,
            surfaceWidth = 1280,
            surfaceHeight = 720,
            isFullscreenVideo = true,
            isYoutubeWatch = true
        )
        assertEquals(0f, landscapeDst.left, 2f)
        assertEquals(0f, landscapeDst.top, 2f)
        assertEquals(1280f, landscapeDst.right, 2f)
        assertEquals(720f, landscapeDst.bottom, 2f)

        // Dikey tam ekran (1080x2400) -> 16:9 Ford Focus SYNC 4 (1280x720) merkez 16:9 kırpma ile tam sığmalı
        val (_, portraitFullscreenDst) = CarSurfaceRenderer.computeSourceAndDestRects(
            bitmapWidth = 1080,
            bitmapHeight = 2400,
            surfaceWidth = 1280,
            surfaceHeight = 720,
            isFullscreenVideo = true,
            isYoutubeWatch = true
        )
        assertEquals(0f, portraitFullscreenDst.left, 2f)
        assertEquals(0f, portraitFullscreenDst.top, 2f)
        assertEquals(1280f, portraitFullscreenDst.right, 2f)
        assertEquals(720f, portraitFullscreenDst.bottom, 2f)

        // Dikey normal YouTube sayfası (!isFullscreenVideo) -> SYNC 4 sınırları içinde kalmalı
        val (_, portraitWatchDst) = CarSurfaceRenderer.computeSourceAndDestRects(
            bitmapWidth = 1080,
            bitmapHeight = 2400,
            surfaceWidth = 1280,
            surfaceHeight = 720,
            isFullscreenVideo = false,
            isYoutubeWatch = true
        )
        assertTrue(portraitWatchDst.left >= 0f && portraitWatchDst.top >= 0f)
        assertTrue(portraitWatchDst.right <= 1280f && portraitWatchDst.bottom <= 720f)
    }

    @Test
    fun computeSourceAndDestRects_dhu800x400_neverExceedsBounds() {
        for (dims in listOf(2400 to 1080, 1080 to 2400)) {
            val (_, dst) = CarSurfaceRenderer.computeSourceAndDestRects(
                bitmapWidth = dims.first,
                bitmapHeight = dims.second,
                surfaceWidth = 800,
                surfaceHeight = 400,
                isFullscreenVideo = true,
                isYoutubeWatch = true
            )
            assertTrue("Sol sınır dışına taşmamalı: $dst", dst.left >= -0.5f)
            assertTrue("Üst sınır dışına taşmamalı: $dst", dst.top >= -0.5f)
            assertTrue("Sağ sınır dışına taşmamalı: $dst", dst.right <= 800.5f)
            assertTrue("Alt sınır dışına taşmamalı: $dst", dst.bottom <= 400.5f)
        }
    }

    @Test
    fun surfaceReplacementAndDestroy_releasesPreviousSurfaceCleanly() {
        val secondTexture = SurfaceTexture(2)
        val secondSurface = Surface(secondTexture)
        val secondContainer = SurfaceContainer(secondSurface, 800, 480, 160)
        try {
            CarSurfaceRenderer.onSurfaceAvailable(container)
            // Yeni yüzey geldiğinde önceki yüzey serbest bırakılmalı (BufferQueue already connected önlenir)
            CarSurfaceRenderer.onSurfaceAvailable(secondContainer)
            assertTrue("Yeni yüzey aktif kalmalı", secondSurface.isValid)

            CarSurfaceRenderer.onSurfaceDestroyed(secondContainer)
        } finally {
            secondSurface.release()
            secondTexture.release()
        }
    }

    @Test
    fun computeSourceAndDestRects_mediaProjectionNonYoutubeMode_preservesFullFrame() {
        val (src, dst) = CarSurfaceRenderer.computeSourceAndDestRects(
            bitmapWidth = 800,
            bitmapHeight = 480,
            surfaceWidth = 800,
            surfaceHeight = 400,
            isFullscreenVideo = false,
            isYoutubeWatch = false
        )
        assertEquals(Rect(0, 0, 800, 480), src)
        assertTrue(dst.left >= 0f && dst.top >= 0f)
        assertTrue(dst.right <= 800.5f && dst.bottom <= 400.5f)
    }

    @Test
    fun shouldBackoffSurfaceRetry_triggersAfterConsecutiveLockFailures() {
        assertTrue(!CarSurfaceRenderer.shouldBackoffSurfaceRetry(0))
        assertTrue(!CarSurfaceRenderer.shouldBackoffSurfaceRetry(4))
        assertTrue(CarSurfaceRenderer.shouldBackoffSurfaceRetry(5))
        assertTrue(CarSurfaceRenderer.shouldBackoffSurfaceRetry(10))
    }
}
