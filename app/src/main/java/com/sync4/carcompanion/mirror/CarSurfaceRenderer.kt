package com.sync4.carcompanion.mirror

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.Image
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.PixelCopy
import android.view.Surface
import android.view.View
import android.webkit.WebView
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.core.graphics.createBitmap
import com.sync4.carcompanion.state.CompanionStateRepository
import com.sync4.carcompanion.state.MirrorStatus
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Telefon ekranındaki aktif YouTube / WebView görüntüsünü (donanım hızlandırmalı HTML5 video
 * yüzeyi dahil) veya MediaProjection sanal ekran karelerini doğrudan Android Auto
 * (Fiat Egea Uconnect 7" / Ford SYNC 4 / DHU) [Surface] yüzeyine gerçek zamanlı çizen
 * video-yansıtma motoru.
 *
 * Önemli Mimari Detay:
 * Standart `webView.draw(canvas)` yalnızca yazılımsal DOM katmanını çizer ve donanım
 * hızlandırmalı HTML5 `<video>` katmanını siyah bırakır. Bu yüzden [CarSurfaceRenderer]:
 * 1. [PixelCopy.request] ile `Activity.window` GPU kompozitör tamponunu doğrudan yakalar
 *    (böylece YouTube videosunun oynayan kareleri birebir yakalanır).
 * 2. Eğer [ScreenMirrorService] (`MediaProjection`) aktifse, sistem sanal ekranından gelen
 *    `RGBA_8888` kareleri doğrudan çizer.
 * 3. Yedek (fallback) olarak `webView.draw(canvas)` kullanır.
 */
object CarSurfaceRenderer : SurfaceCallback {

    private const val TAG = "CarSurfaceRenderer"
    private const val CAPTURE_INTERVAL_MS = 45L // ~22 FPS akıcı video yakalama
    private const val SURFACE_RECOVERY_RETRY_MS = 1000L
    private const val MAX_CONSECUTIVE_LOCK_FAILURES = 5

    private val surfaceLock = Any()

    @Volatile
    private var activeSurface: Surface? = null

    @Volatile
    private var surfaceWidth: Int = 0

    @Volatile
    private var surfaceHeight: Int = 0

    @Volatile
    private var visibleRect: Rect = Rect()

    @Volatile
    private var latestFrameBitmap: Bitmap? = null

    @Volatile
    private var latestFrameValidWidth: Int = 0

    @Volatile
    private var pixelCopyBufferBitmap: Bitmap? = null

    @Volatile
    private var mediaProjectionBufferBitmap: Bitmap? = null

    private val mediaProjectionLock = Any()

    @Volatile
    private var webViewRef: WeakReference<WebView>? = null

    @Volatile
    private var captureRootRef: WeakReference<View>? = null

    @Volatile
    private var fullscreenViewRef: WeakReference<View>? = null

    @Volatile
    private var isFullscreenVideo: Boolean = false

    private var renderThread: HandlerThread? = null
    private var renderHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val isLoopRunning = AtomicBoolean(false)
    private val isPixelCopyInFlight = AtomicBoolean(false)
    private val renderedFrameCount = AtomicLong(0L)
    private var lastLockErrorLogAtMs = 0L

    @Volatile
    private var consecutiveLockFailures = 0

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val hudBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(180, 15, 23, 42)
    }
    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f
        isFakeBoldText = true
    }
    private val hudSubTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(148, 163, 184)
        textSize = 15f
    }

    /**
     * Telefon tarafındaki aktif [WebView] ve kapsayıcı görünümü kaydeder; böylece MediaProjection
     * izni beklenmeden dahi YouTube videosu anında araç ekranında canlı oynatılır.
     */
    fun attachPhoneViews(webView: WebView, rootContainer: View? = null) {
        webViewRef = WeakReference(webView)
        captureRootRef = if (rootContainer != null) WeakReference(rootContainer) else null
        ensureRenderLoop()
    }

    fun detachPhoneViews(webView: WebView) {
        if (webViewRef?.get() === webView) {
            webViewRef = null
            captureRootRef = null
        }
    }

    /**
     * Telefonda HTML5 video tam ekran moduna geçildiğinde veya çıkıldığında çağrılır;
     * böylece araç ekranı da videoyu kenardan kenara tam ekran oynatır.
     */
    fun setFullscreenVideoView(view: View?) {
        val nextFullscreen = view != null
        val changed = isFullscreenVideo != nextFullscreen
        fullscreenViewRef = view?.let { WeakReference(it) }
        isFullscreenVideo = nextFullscreen
        if (changed) {
            Log.i(TAG, "Tam ekran video modu: $nextFullscreen")
        }
    }

    /**
     * Araç ekranındaki "Oynat / Duraklat" butonundan telefonun aktif YouTube / HTML5 `<video>`
     * öğesini doğrudan oynatır veya duraklatır.
     */
    fun togglePlayPauseOnPhone() {
        val wv = webViewRef?.get() ?: return
        wv.post {
            wv.evaluateJavascript(
                """
                (function() {
                    var v = document.querySelector('video');
                    if (v) {
                        if (v.paused) { v.play(); } else { v.pause(); }
                    }
                })();
                """.trimIndent(),
                null
            )
        }
    }

    /**
     * Araç ekranından yapılan tıklamayı telefonun WebView koordinatlarına dönüştürerek iletir.
     */
    override fun onClick(x: Float, y: Float) {
        val wv = webViewRef?.get() ?: return
        val sw = surfaceWidth
        val sh = surfaceHeight
        if (sw <= 0 || sh <= 0) return

        wv.post {
            if (wv.width <= 0 || wv.height <= 0) return@post
            val targetX = (x / sw.toFloat()) * wv.width
            val targetY = (y / sh.toFloat()) * wv.height
            val now = android.os.SystemClock.uptimeMillis()
            val down = android.view.MotionEvent.obtain(
                now,
                now,
                android.view.MotionEvent.ACTION_DOWN,
                targetX,
                targetY,
                0
            )
            val up = android.view.MotionEvent.obtain(
                now,
                now + 40,
                android.view.MotionEvent.ACTION_UP,
                targetX,
                targetY,
                0
            )
            wv.dispatchTouchEvent(down)
            wv.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        val wv = webViewRef?.get() ?: return
        wv.post {
            wv.scrollBy(distanceX.toInt(), distanceY.toInt())
        }
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val surface = surfaceContainer.surface
        val width = surfaceContainer.width
        val height = surfaceContainer.height
        if (surface == null || width <= 0 || height <= 0) {
            Log.w(TAG, "Araç yüzeyi henüz hazır değil: ${width}x$height")
            return
        }

        val previousSurface: Surface?
        synchronized(surfaceLock) {
            previousSurface = if (activeSurface !== surface) activeSurface else null
            activeSurface = surface
            surfaceWidth = width
            surfaceHeight = height
            visibleRect = Rect(0, 0, width, height)
            consecutiveLockFailures = 0
        }
        // Önceki Binder Surface kopyasını serbest bırak ki BufferQueueProducer::disconnect(API_CPU)
        // hemen çalışsın ve yeni Surface'te 'already connected (cur=2 req=2)' hatası oluşmasın.
        if (previousSurface != null) {
            try {
                previousSurface.release()
            } catch (_: Exception) {
            }
        }
        Log.i(TAG, "Araç video yüzeyi bağlandı: ${width}x$height (${surfaceContainer.dpi} dpi)")
        ensureRenderLoop()
        renderHandler?.post { drawCurrentFrameToSurface() }
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        if (!visibleArea.isEmpty) {
            synchronized(surfaceLock) {
                visibleRect = Rect(visibleArea)
            }
            renderHandler?.post { drawCurrentFrameToSurface() }
        }
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        // Tam ekran video deneyimi için tüm görünür alanı kullanıyoruz
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        releaseActiveSurface(surfaceContainer.surface)
        Log.i(TAG, "Araç video yüzeyi ayrıldı.")
    }

    /**
     * Aktif araç [Surface] bağlantısını sonlandırır ve `Surface.release()` çağırarak
     * `BufferQueueProducer` CPU üretici kilidini anında bırakır.
     */
    fun releaseActiveSurface(destroyedSurface: Surface? = null) {
        val surfaceToRelease: Surface?
        synchronized(surfaceLock) {
            surfaceToRelease = activeSurface
            activeSurface = null
            surfaceWidth = 0
            surfaceHeight = 0
            consecutiveLockFailures = 0
        }
        stopRenderLoop()
        if (surfaceToRelease != null) {
            try {
                surfaceToRelease.release()
            } catch (_: Exception) {
            }
        }
        if (destroyedSurface != null && destroyedSurface !== surfaceToRelease) {
            try {
                destroyedSurface.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * [ScreenMirrorService] içindeki `ImageReader`'dan gelen `RGBA_8888` donanım ekran karesini
     * yeniden kullanılabilir [Bitmap] tamponuna kopyalayıp anında araç ekranındaki [Surface] üzerine çizer.
     */
    fun onMediaProjectionImage(image: Image): Boolean {
        val plane = image.planes.firstOrNull() ?: return false
        val buffer: ByteBuffer = plane.buffer ?: return false
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return false

        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width
        val paddedWidth = (width + if (pixelStride > 0) rowPadding / pixelStride else 0)
            .coerceAtLeast(width)

        return try {
            synchronized(mediaProjectionLock) {
                buffer.rewind()
                val existing = mediaProjectionBufferBitmap
                val reusable = if (
                    existing != null &&
                    !existing.isRecycled &&
                    existing.width == paddedWidth &&
                    existing.height == height
                ) {
                    existing
                } else {
                    createBitmap(paddedWidth, height).also { mediaProjectionBufferBitmap = it }
                }
                reusable.copyPixelsFromBuffer(buffer)
                latestFrameBitmap = reusable
                latestFrameValidWidth = width
                drawBitmapToCarSurface(
                    bitmap = reusable,
                    validWidth = width,
                    isMediaProjectionFrame = true
                )
            }
            true
        } catch (ex: Exception) {
            Log.w(TAG, "MediaProjection karesi işlenemedi: ${ex.message}")
            false
        }
    }

    /**
     * Doğrudan bir [Bitmap] karesini araç ekranına gönderir.
     */
    fun submitBitmapFrame(bitmap: Bitmap) {
        latestFrameBitmap = bitmap
        latestFrameValidWidth = bitmap.width
        drawBitmapToCarSurface(bitmap, validWidth = bitmap.width)
    }

    private fun ensureRenderLoop() {
        if (activeSurface == null) return
        if (!isLoopRunning.compareAndSet(false, true)) return

        val thread = HandlerThread("CarVideoSurfaceThread").apply { start() }
        val handler = Handler(thread.looper)
        renderThread = thread
        renderHandler = handler

        val tick = object : Runnable {
            override fun run() {
                if (!isLoopRunning.get() || activeSurface == null) return
                val inBackoff = shouldBackoffSurfaceRetry(consecutiveLockFailures)
                val mirrorStatus = CompanionStateRepository.mirrorStatus.value
                if (!inBackoff && mirrorStatus !is MirrorStatus.Active) {
                    captureFromAttachedViewAndDraw()
                } else {
                    drawCurrentFrameToSurface()
                }
                val delayMs = if (shouldBackoffSurfaceRetry(consecutiveLockFailures)) {
                    SURFACE_RECOVERY_RETRY_MS
                } else {
                    CAPTURE_INTERVAL_MS
                }
                handler.postDelayed(this, delayMs)
            }
        }
        handler.post(tick)
    }

    private fun stopRenderLoop() {
        isLoopRunning.set(false)
        isPixelCopyInFlight.set(false)
        renderHandler?.removeCallbacksAndMessages(null)
        renderThread?.quitSafely()
        renderThread = null
        renderHandler = null
    }

    private fun findActivity(context: Context?): Activity? {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    private fun captureFromAttachedViewAndDraw() {
        val targetView = fullscreenViewRef?.get()?.takeIf { it.width > 0 && it.height > 0 }
            ?: captureRootRef?.get()?.takeIf { it.width > 0 && it.height > 0 }
            ?: webViewRef?.get()?.takeIf { it.width > 0 && it.height > 0 }

        if (targetView == null) {
            drawCurrentFrameToSurface()
            return
        }

        val targetW = (surfaceWidth.takeIf { it > 0 } ?: 800).coerceAtMost(1280)
        val targetH = (surfaceHeight.takeIf { it > 0 } ?: 480).coerceAtMost(720)
        val bgHandler = renderHandler ?: mainHandler

        // Donanım hızlandırmalı HTML5 YouTube video yüzeyini yakalamak için PixelCopy kullan
        val activity = findActivity(targetView.context)
        val window = activity?.window
        if (window != null &&
            targetView.isAttachedToWindow &&
            isPixelCopyInFlight.compareAndSet(false, true)
        ) {
            targetView.post {
                try {
                    val captureView = if (isFullscreenVideo) window.decorView else targetView
                    val vw = captureView.width
                    val vh = captureView.height
                    if (vw <= 0 || vh <= 0 || !captureView.isAttachedToWindow) {
                        isPixelCopyInFlight.set(false)
                        return@post
                    }

                    val srcRect = if (isFullscreenVideo) {
                        Rect(0, 0, vw, vh)
                    } else {
                        val loc = IntArray(2)
                        captureView.getLocationInWindow(loc)
                        Rect(loc[0], loc[1], loc[0] + vw, loc[1] + vh)
                    }

                    val scale = minOf(
                        targetW.toFloat() / vw.toFloat(),
                        targetH.toFloat() / vh.toFloat()
                    ).coerceIn(0.25f, 1.0f)
                    val bmpW = (vw * scale).toInt().coerceAtLeast(1)
                    val bmpH = (vh * scale).toInt().coerceAtLeast(1)
                    val existing = pixelCopyBufferBitmap
                    val destBitmap = if (
                        existing != null &&
                        !existing.isRecycled &&
                        existing.width == bmpW &&
                        existing.height == bmpH
                    ) {
                        existing
                    } else {
                        createBitmap(bmpW, bmpH).also { pixelCopyBufferBitmap = it }
                    }

                    PixelCopy.request(
                        window,
                        srcRect,
                        destBitmap,
                        { copyResult ->
                            try {
                                if (copyResult == PixelCopy.SUCCESS) {
                                    latestFrameBitmap = destBitmap
                                    latestFrameValidWidth = destBitmap.width
                                    drawBitmapToCarSurface(destBitmap, validWidth = destBitmap.width)
                                } else {
                                    targetView.post {
                                        fallbackSoftwareCapture(targetView, bmpW, bmpH, scale)
                                    }
                                }
                            } finally {
                                isPixelCopyInFlight.set(false)
                            }
                        },
                        bgHandler
                    )
                } catch (ex: Exception) {
                    isPixelCopyInFlight.set(false)
                    Log.v(TAG, "PixelCopy yakalama hatası, yazılım moduna geçiliyor: ${ex.message}")
                    val vw = targetView.width.coerceAtLeast(1)
                    val vh = targetView.height.coerceAtLeast(1)
                    val scale = minOf(
                        targetW.toFloat() / vw.toFloat(),
                        targetH.toFloat() / vh.toFloat()
                    ).coerceIn(0.25f, 1.0f)
                    fallbackSoftwareCapture(
                        targetView,
                        (vw * scale).toInt().coerceAtLeast(1),
                        (vh * scale).toInt().coerceAtLeast(1),
                        scale
                    )
                }
            }
            return
        }

        if (!isPixelCopyInFlight.get()) {
            targetView.post {
                val vw = targetView.width
                val vh = targetView.height
                if (vw <= 0 || vh <= 0) return@post
                val scale = minOf(
                    targetW.toFloat() / vw.toFloat(),
                    targetH.toFloat() / vh.toFloat()
                ).coerceIn(0.25f, 1.0f)
                fallbackSoftwareCapture(
                    targetView,
                    (vw * scale).toInt().coerceAtLeast(1),
                    (vh * scale).toInt().coerceAtLeast(1),
                    scale
                )
            }
        }
    }

    private fun fallbackSoftwareCapture(
        targetView: View,
        bmpW: Int,
        bmpH: Int,
        scale: Float
    ) {
        if (targetView.width <= 0 || targetView.height <= 0 || bmpW <= 0 || bmpH <= 0) return
        try {
            val captured = createBitmap(bmpW, bmpH)
            val canvas = Canvas(captured)
            canvas.scale(scale, scale)
            targetView.draw(canvas)
            latestFrameBitmap = captured
            latestFrameValidWidth = captured.width
            renderHandler?.post {
                drawBitmapToCarSurface(captured, validWidth = captured.width)
            }
        } catch (ex: Exception) {
            Log.v(TAG, "Yazılım tabanlı WebView yakalama atlandı: ${ex.message}")
        }
    }

    private fun drawCurrentFrameToSurface() {
        val bmp = latestFrameBitmap
        if (bmp != null && !bmp.isRecycled) {
            val validW = latestFrameValidWidth.takeIf { it in 1..bmp.width } ?: bmp.width
            drawBitmapToCarSurface(bmp, validWidth = validW)
        } else {
            drawPlaceholderToCarSurface()
        }
    }

    private fun lockSurfaceCanvas(surface: Surface): Canvas? {
        // Android 15 / Android Auto Coolwalk yüzey geçişlerinde lockHardwareCanvas() uzak Surface
        // yok edildiğinde HWUI RenderThread üzerinde SIGABRT ('context with no surface!') üretebiliyor.
        // lockCanvas(null) yazılım/tampon kilit yolu bu native çökmeden etkilenmeden yakalanabilir.
        return try {
            surface.lockCanvas(null).also {
                consecutiveLockFailures = 0
            }
        } catch (ex: Exception) {
            consecutiveLockFailures = (consecutiveLockFailures + 1).coerceAtMost(MAX_CONSECUTIVE_LOCK_FAILURES + 1)
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastLockErrorLogAtMs >= 3000L) {
                lastLockErrorLogAtMs = now
                Log.w(TAG, "Surface canvas kilitlenemedi (${ex.javaClass.simpleName}): ${ex.message}")
            }
            null
        }
    }

    internal fun shouldBackoffSurfaceRetry(consecutiveFailures: Int): Boolean =
        consecutiveFailures >= MAX_CONSECUTIVE_LOCK_FAILURES

    private fun drawBitmapToCarSurface(
        bitmap: Bitmap,
        validWidth: Int = bitmap.width,
        isMediaProjectionFrame: Boolean = false
    ) {
        if (bitmap.isRecycled) return
        synchronized(surfaceLock) {
            val surface = activeSurface ?: return
            if (!surface.isValid || surfaceWidth <= 0 || surfaceHeight <= 0) return

            val canvas: Canvas = lockSurfaceCanvas(surface) ?: return

            try {
                canvas.drawColor(Color.BLACK)

                val effectiveWidth = validWidth.coerceIn(1, bitmap.width)
                val bw = effectiveWidth.toFloat()
                val bh = bitmap.height.toFloat()

                if (bw > 0f && bh > 0f) {
                    val isMirrorMode = isMediaProjectionFrame ||
                        CompanionStateRepository.mirrorStatus.value is MirrorStatus.Active
                    val browserUrl = CompanionStateRepository.browserState.value.currentUrl
                    val isYoutubeWatch = !isMirrorMode && (
                        browserUrl.contains("youtube.com/watch") ||
                            browserUrl.contains("youtu.be/")
                        )
                    val (srcRect, dstRect) = computeSourceAndDestRects(
                        bitmapWidth = effectiveWidth,
                        bitmapHeight = bitmap.height,
                        surfaceWidth = surfaceWidth,
                        surfaceHeight = surfaceHeight,
                        isFullscreenVideo = !isMirrorMode && isFullscreenVideo,
                        isYoutubeWatch = isYoutubeWatch
                    )
                    canvas.drawBitmap(bitmap, srcRect, dstRect, bitmapPaint)
                }

                renderedFrameCount.incrementAndGet()
            } finally {
                try {
                    surface.unlockCanvasAndPost(canvas)
                } catch (ex: Exception) {
                    Log.v(TAG, "Surface unlockCanvasAndPost hatası: ${ex.message}")
                }
            }
        }
    }

    private fun drawPlaceholderToCarSurface() {
        synchronized(surfaceLock) {
            val surface = activeSurface ?: return
            if (!surface.isValid || surfaceWidth <= 0 || surfaceHeight <= 0) return

            val canvas: Canvas = lockSurfaceCanvas(surface) ?: return

            try {
                canvas.drawColor(Color.rgb(15, 23, 42))
                val browserState = CompanionStateRepository.browserState.value
                val vehicle = CompanionStateRepository.selectedVehicle.value
                val cx = 48f
                val cy = surfaceHeight / 2f - 20f
                canvas.drawRect(
                    24f,
                    cy - 45f,
                    (surfaceWidth - 24).toFloat(),
                    cy + 65f,
                    hudBgPaint
                )
                canvas.drawText(
                    "${vehicle.shortTitle} • Canlı Video & Ekran Yansıtma Hazır",
                    cx,
                    cy,
                    hudTextPaint
                )
                canvas.drawText(
                    "Aktif Sayfa: ${browserState.pageTitle} (${browserState.currentUrl})",
                    cx,
                    cy + 32f,
                    hudSubTextPaint
                )
            } finally {
                try {
                    surface.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * Ford Focus SYNC 4 (16:9), Fiat Egea Uconnect ve DHU ekranlarında hem tam ekran
     * hem de dikey modda görüntüyü asla kırpmadan (`fitCenter` / `minOf`) ölçekler.
     */
    internal fun computeSourceAndDestRects(
        bitmapWidth: Int,
        bitmapHeight: Int,
        surfaceWidth: Int,
        surfaceHeight: Int,
        isFullscreenVideo: Boolean,
        isYoutubeWatch: Boolean
    ): Pair<Rect, RectF> {
        val bw = bitmapWidth.toFloat().coerceAtLeast(1f)
        val bh = bitmapHeight.toFloat().coerceAtLeast(1f)
        val sw = surfaceWidth.toFloat().coerceAtLeast(1f)
        val sh = surfaceHeight.toFloat().coerceAtLeast(1f)

        val srcRect = when {
            isFullscreenVideo && bh > bw * 1.15f -> {
                // Dikey tam ekranda videonun ortasındaki 16:9 video şeridini al
                val videoH = (bw * 9f / 16f).coerceAtMost(bh)
                val cropTop = ((bh - videoH) / 2f).toInt().coerceAtLeast(0)
                val cropBottom = (cropTop + videoH.toInt()).coerceAtMost(bitmapHeight)
                Rect(0, cropTop, bitmapWidth, cropBottom.coerceAtLeast(cropTop + 1))
            }
            isFullscreenVideo && bw >= bh -> {
                // 20:9 gibi ultra-geniş telefonlarda yalnızca 16:9 dışındaki yan siyah bantları çıkar
                val expectedW = bh * 16f / 9f
                if (bw > expectedW * 1.05f) {
                    val cropLeft = ((bw - expectedW) / 2f).toInt().coerceAtLeast(0)
                    val cropRight = (cropLeft + expectedW.toInt()).coerceAtMost(bitmapWidth)
                    Rect(cropLeft, 0, cropRight.coerceAtLeast(cropLeft + 1), bitmapHeight)
                } else {
                    Rect(0, 0, bitmapWidth, bitmapHeight)
                }
            }
            !isFullscreenVideo && isYoutubeWatch && bh > bw * 1.15f -> {
                // Dikey YouTube sayfasında üst çubuğu (%6) atlayıp 16:9 oynatıcıyı kırpmadan al
                val cropTop = (bh * 0.06f).toInt().coerceAtLeast(0)
                val videoH = (bw * 9f / 16f).toInt().coerceAtLeast(1)
                val cropBottom = (cropTop + videoH).coerceAtMost(bitmapHeight)
                Rect(0, cropTop, bitmapWidth, cropBottom.coerceAtLeast(cropTop + 1))
            }
            else -> Rect(0, 0, bitmapWidth, bitmapHeight)
        }

        val srcW = srcRect.width().toFloat().coerceAtLeast(1f)
        val srcH = srcRect.height().toFloat().coerceAtLeast(1f)
        val scale = minOf(sw / srcW, sh / srcH)
        val dstW = srcW * scale
        val dstH = srcH * scale
        val left = (sw - dstW) / 2f
        val top = (sh - dstH) / 2f
        return srcRect to RectF(left, top, left + dstW, top + dstH)
    }
}
