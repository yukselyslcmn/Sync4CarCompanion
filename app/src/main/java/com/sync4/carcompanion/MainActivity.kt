package com.sync4.carcompanion

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sync4.carcompanion.media.CarPlaybackForegroundService
import com.sync4.carcompanion.mirror.ScreenMirrorService
import com.sync4.carcompanion.state.BrowserState
import com.sync4.carcompanion.state.CompanionStateRepository
import com.sync4.carcompanion.state.MirrorProfile
import com.sync4.carcompanion.state.MirrorStatus
import com.sync4.carcompanion.state.VehicleModel
import com.sync4.carcompanion.ui.theme.Sync4CarCompanionTheme

private const val TAG = "CarCompanionMain"
private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionStateRepository.init(applicationContext)
        setShowWhenLocked(true)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            Sync4CarCompanionTheme(darkTheme = true) {
                CompanionAppRoot(
                    onToggleSystemBars = { fullscreen ->
                        requestedOrientation = if (fullscreen) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                        if (fullscreen) {
                            insetsController.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            insetsController.hide(WindowInsetsCompat.Type.systemBars())
                        } else {
                            insetsController.show(WindowInsetsCompat.Type.systemBars())
                        }
                    },
                    onTogglePocketDim = { dim ->
                        window.attributes = window.attributes.apply {
                            screenBrightness = if (dim) {
                                0.01f
                            } else {
                                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                            }
                        }
                    }
                )
            }
        }
    }
}

private enum class CompanionTab(val label: String) {
    DASHBOARD("Kontrol Paneli"),
    BROWSER("Tarayıcı & Video")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompanionAppRoot(
    onToggleSystemBars: (Boolean) -> Unit,
    onTogglePocketDim: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val selectedVehicle by CompanionStateRepository.selectedVehicle.collectAsStateWithLifecycle()
    val mirrorStatus by CompanionStateRepository.mirrorStatus.collectAsStateWithLifecycle()
    val selectedProfile by CompanionStateRepository.selectedProfile.collectAsStateWithLifecycle()
    val browserState by CompanionStateRepository.browserState.collectAsStateWithLifecycle()
    val isCarConnected by CompanionStateRepository.isCarConnected.collectAsStateWithLifecycle()
    val pendingUrl by CompanionStateRepository.pendingNavigationUrl.collectAsStateWithLifecycle()
    val isBackgroundPlaybackActive by CompanionStateRepository.isBackgroundPlaybackActive.collectAsStateWithLifecycle()
    val isPocketDimMode by CompanionStateRepository.isPocketDimMode.collectAsStateWithLifecycle()

    var activeTabIndex by rememberSaveable { mutableIntStateOf(CompanionTab.DASHBOARD.ordinal) }
    val activeTab = CompanionTab.entries[activeTabIndex]

    var hasNotificationPermission by remember {
        mutableStateOf(checkNotificationPermission(context))
    }
    var pendingMirrorAfterNotifPermission by remember { mutableStateOf(false) }

    // HTML5 Tam ekran video görünümü (WebChromeClient.onShowCustomView)
    var fullscreenCustomView by remember { mutableStateOf<View?>(null) }
    var fullscreenCustomViewCallback by remember {
        mutableStateOf<WebChromeClient.CustomViewCallback?>(null)
    }

    DisposableEffect(Unit) {
        onDispose {
            com.sync4.carcompanion.mirror.CarSurfaceRenderer.setFullscreenVideoView(null)
        }
    }

    // Ekran yansıtma, araç bağlantısı, tam ekran video veya yolculuk karartma modu aktifken
    // telefon ekranının zaman aşımıyla kapanmasını önle
    val hostView = LocalView.current
    val shouldKeepScreenOn = isCarConnected ||
        activeTab == CompanionTab.BROWSER ||
        mirrorStatus is MirrorStatus.Active ||
        mirrorStatus is MirrorStatus.Starting ||
        fullscreenCustomView != null ||
        isPocketDimMode
    DisposableEffect(hostView, shouldKeepScreenOn) {
        hostView.keepScreenOn = shouldKeepScreenOn
        onDispose {
            hostView.keepScreenOn = false
        }
    }

    DisposableEffect(isPocketDimMode) {
        onTogglePocketDim(isPocketDimMode)
        onDispose {
            if (isPocketDimMode) {
                onTogglePocketDim(false)
            }
        }
    }

    // Sekmeler arasında geçiş yapıldığında video akışının kesilmemesi için WebView örneğini koruyoruz;
    // render süreci çökerse yalnızca WebView örneğini yeniliyoruz.
    var webViewGeneration by remember { mutableIntStateOf(0) }
    val webView = remember(webViewGeneration) {
        createConfiguredWebView(
            context = context,
            initialUrl = browserState.currentUrl,
            desktopMode = browserState.isDesktopMode,
            onEnterFullscreen = { view, callback ->
                fullscreenCustomView = view
                fullscreenCustomViewCallback = callback
                onToggleSystemBars(true)
            },
            onExitFullscreen = {
                com.sync4.carcompanion.mirror.CarSurfaceRenderer.setFullscreenVideoView(null)
                fullscreenCustomView = null
                fullscreenCustomViewCallback = null
                onToggleSystemBars(false)
            },
            onRenderProcessGone = {
                com.sync4.carcompanion.mirror.CarSurfaceRenderer.setFullscreenVideoView(null)
                fullscreenCustomView = null
                fullscreenCustomViewCallback = null
                onToggleSystemBars(false)
                Toast.makeText(
                    context,
                    "Tarayıcı yeniden başlatılıyor...",
                    Toast.LENGTH_SHORT
                ).show()
                webViewGeneration++
            }
        )
    }

    // Yaşam döngüsü takibi: Bildirim izni durumunu ve WebView durumunu güncel tut
    DisposableEffect(lifecycleOwner, webView) {
        com.sync4.carcompanion.mirror.CarSurfaceRenderer.attachPhoneViews(webView)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasNotificationPermission = checkNotificationPermission(context)
                    webView.onResume()
                    com.sync4.carcompanion.mirror.CarSurfaceRenderer.attachPhoneViews(webView)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    // Araç ekranı veya arka plan medya koruması aktifken WebView duraklatılmasın
                    if (!CompanionStateRepository.isCarConnected.value &&
                        !CompanionStateRepository.isBackgroundPlaybackActive.value
                    ) {
                        webView.onPause()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            com.sync4.carcompanion.mirror.CarSurfaceRenderer.detachPhoneViews(webView)
            webView.stopLoading()
            webView.destroy()
        }
    }

    // Araç ekranından (Fiat Uconnect 7" veya Ford SYNC 4) gelen URL isteklerini yakala
    LaunchedEffect(pendingUrl) {
        val targetUrl = CompanionStateRepository.consumePendingUrl()
        if (targetUrl != null) {
            activeTabIndex = CompanionTab.BROWSER.ordinal
            webView.loadUrl(targetUrl)
        }
    }

    // Android 14/15/16+ (API 34+): Her yeni yansıtma oturumu için taze MediaProjection izni alınır
    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            CompanionStateRepository.setMirrorStatus(MirrorStatus.Starting)
            ScreenMirrorService.start(
                context = context,
                resultCode = result.resultCode,
                resultData = data,
                profile = selectedProfile
            )
        } else {
            Toast.makeText(
                context,
                "Ekran yakalama izni iptal edildi.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val launchScreenCaptureDialog: () -> Unit = {
        val projectionManager =
            context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    // İki sistem izin penceresinin aynı anda çakışmasını önlemek için sıralı izin akışı
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (pendingMirrorAfterNotifPermission) {
            pendingMirrorAfterNotifPermission = false
            launchScreenCaptureDialog()
        }
    }

    val requestMirrorStart: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            pendingMirrorAfterNotifPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            launchScreenCaptureDialog()
        }
    }

    // Geri tuşu yönetimi: Önce tam ekran videodan çık, sonra WebView geçmişinde geri git,
    // geçmiş yoksa Tarayıcı sekmesinden Kontrol Paneli sekmesine dön.
    BackHandler(
        enabled = fullscreenCustomView != null || activeTab == CompanionTab.BROWSER
    ) {
        when {
            fullscreenCustomView != null -> {
                com.sync4.carcompanion.mirror.CarSurfaceRenderer.setFullscreenVideoView(null)
                fullscreenCustomViewCallback?.onCustomViewHidden()
                fullscreenCustomView = null
                fullscreenCustomViewCallback = null
                onToggleSystemBars(false)
            }
            activeTab == CompanionTab.BROWSER && webView.canGoBack() -> {
                webView.goBack()
            }
            activeTab == CompanionTab.BROWSER -> {
                CompanionStateRepository.updateBrowserState { it.copy(canGoBack = false) }
                activeTabIndex = CompanionTab.DASHBOARD.ordinal
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    title = {
                        Column {
                            Text(
                                text = "Araç Companion",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedVehicle.displayName} • ${selectedVehicle.systemName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        StatusPill(
                            connectedLabel = selectedVehicle.connectedBadge,
                            isConnected = isCarConnected,
                            isMirroring = mirrorStatus is MirrorStatus.Active
                        )
                    }
                )
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = Color(0xFF0F1219),
                        tonalElevation = 0.dp
                    ) {
                        val navColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        NavigationBarItem(
                            selected = activeTab == CompanionTab.DASHBOARD,
                            onClick = { activeTabIndex = CompanionTab.DASHBOARD.ordinal },
                            colors = navColors,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = CompanionTab.DASHBOARD.label
                                )
                            },
                            label = { Text(CompanionTab.DASHBOARD.label) }
                        )
                        NavigationBarItem(
                            selected = activeTab == CompanionTab.BROWSER,
                            onClick = { activeTabIndex = CompanionTab.BROWSER.ordinal },
                            colors = navColors,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = CompanionTab.BROWSER.label
                                )
                            },
                            label = { Text(CompanionTab.BROWSER.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    CompanionTab.DASHBOARD -> {
                        DashboardPane(
                            selectedVehicle = selectedVehicle,
                            mirrorStatus = mirrorStatus,
                            selectedProfile = selectedProfile,
                            isCarConnected = isCarConnected,
                            isBackgroundPlaybackActive = isBackgroundPlaybackActive,
                            isPocketDimMode = isPocketDimMode,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onSelectVehicle = CompanionStateRepository::selectVehicle,
                            onSelectProfile = CompanionStateRepository::selectProfile,
                            onStartMirror = requestMirrorStart,
                            onStopMirror = { ScreenMirrorService.stop(context) },
                            onToggleBackgroundPlayback = {
                                if (isBackgroundPlaybackActive) {
                                    CarPlaybackForegroundService.stop(context)
                                } else {
                                    CarPlaybackForegroundService.start(context)
                                }
                            },
                            onTogglePocketDimMode = {
                                CompanionStateRepository.setPocketDimMode(!isPocketDimMode)
                            },
                            onOpenBookmark = { url ->
                                CompanionStateRepository.requestOpenUrl(url)
                            }
                        )
                    }

                    CompanionTab.BROWSER -> {
                        BrowserPane(
                            webView = webView,
                            browserState = browserState,
                            isPocketDimMode = isPocketDimMode,
                            onTogglePocketDimMode = {
                                CompanionStateRepository.setPocketDimMode(!isPocketDimMode)
                            },
                            onNavigateToUrl = { rawInput ->
                                val normalized = CompanionStateRepository.normalizeUrl(rawInput)
                                webView.loadUrl(normalized)
                            },
                            onToggleDesktopMode = {
                                val nextDesktop = !browserState.isDesktopMode
                                webView.settings.userAgentString =
                                    if (nextDesktop) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
                                webView.settings.useWideViewPort = true
                                webView.settings.loadWithOverviewMode = nextDesktop
                                CompanionStateRepository.updateBrowserState {
                                    it.copy(isDesktopMode = nextDesktop)
                                }
                                webView.reload()
                            }
                        )
                    }
                }
            }
        }

        // Tam ekran HTML5 video katmanı
        fullscreenCustomView?.let { videoView ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    if (videoView.parent !== container) {
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        container.removeAllViews()
                        container.addView(
                            videoView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                    com.sync4.carcompanion.mirror.CarSurfaceRenderer.setFullscreenVideoView(container)
                }
            )
        }

        // Uzun Yol Karartma & Dokunma Kilidi Katmanı (GPU video tamponunu karartmadan korur)
        if (isPocketDimMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                OutlinedButton(
                    onClick = { CompanionStateRepository.setPocketDimMode(false) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 96.dp),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DarkMode,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Karartma Modundan Çık")
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    connectedLabel: String,
    isConnected: Boolean,
    isMirroring: Boolean
) {
    val dotColor = when {
        isMirroring -> Color(0xFF10D9A3)
        isConnected -> Color(0xFFFF6B35)
        else -> Color(0xFF64748B)
    }
    val statusText = when {
        isMirroring -> "Yansıtma Aktif"
        isConnected -> connectedLabel
        else -> "Hazır"
    }

    Surface(
        modifier = Modifier.padding(end = 12.dp),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (isMirroring || isConnected) dotColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SectionIconBadge(
    icon: ImageVector,
    accentColor: Color,
    sizeDp: Int = 40
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size((sizeDp * 0.54f).dp)
        )
    }
}

private fun bookmarkAccentColor(title: String): Color {
    return when {
        title.contains("YouTube", ignoreCase = true) -> Color(0xFFFF4D6D)
        title.contains("tabii", ignoreCase = true) -> Color(0xFF10D9A3)
        title.contains("Fiat", ignoreCase = true) || title.contains("Ford", ignoreCase = true) -> Color(0xFFFF6B35)
        else -> Color(0xFFA78BFA)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardPane(
    selectedVehicle: VehicleModel,
    mirrorStatus: MirrorStatus,
    selectedProfile: MirrorProfile,
    isCarConnected: Boolean,
    isBackgroundPlaybackActive: Boolean,
    isPocketDimMode: Boolean,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSelectVehicle: (VehicleModel) -> Unit,
    onSelectProfile: (MirrorProfile) -> Unit,
    onStartMirror: () -> Unit,
    onStopMirror: () -> Unit,
    onToggleBackgroundPlayback: () -> Unit,
    onTogglePocketDimMode: () -> Unit,
    onOpenBookmark: (String) -> Unit
) {
    val isMirrorActive = mirrorStatus is MirrorStatus.Active || mirrorStatus is MirrorStatus.Starting
    val cardShape = RoundedCornerShape(22.dp)
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Bildirim İzni Uyarısı (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            Card(
                shape = cardShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionIconBadge(
                            icon = Icons.Rounded.NotificationsActive,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            sizeDp = 36
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Ön plan yansıtma kontrol bildirimi için izin verin.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("İzin Ver")
                    }
                }
            }
        }

        // Araç Modeli Seçimi Kartı (Fiat Egea 2020 1.4 Fire & Ford Focus SYNC 4)
        Card(
            shape = cardShape,
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionIconBadge(
                        icon = Icons.Rounded.DirectionsCar,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Araç Modeli & Multimedya Profili",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Aracınızı seçtiğinizde ideal ekran çözünürlüğü otomatik ayarlanır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VehicleModel.entries.forEach { vehicle ->
                    val isSelected = vehicle == selectedVehicle
                    val vehicleGradient = if (isSelected) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            )
                        )
                    }

                    OutlinedCard(
                        onClick = { onSelectVehicle(vehicle) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = Color.Transparent
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(vehicleGradient)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vehicle.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${vehicle.systemName} • Önerilen: ${vehicle.recommendedProfile.width}×${vehicle.recommendedProfile.height}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Seçili",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Usb,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedVehicle.connectionTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // MediaProjection Ekran Yansıtma Kartı
        Card(
            shape = cardShape,
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionIconBadge(
                        icon = if (isMirrorActive) {
                            Icons.Rounded.CastConnected
                        } else {
                            Icons.Rounded.Cast
                        },
                        accentColor = if (isMirrorActive) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "MediaProjection Ekran Yansıtma",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when (mirrorStatus) {
                                MirrorStatus.Idle -> "Hazır • Henüz ekran yakalama başlatılmadı"
                                MirrorStatus.Starting -> "Ön plan servisi ve VirtualDisplay hazırlanıyor..."
                                is MirrorStatus.Active ->
                                    "Aktif (${mirrorStatus.profile.width}×${mirrorStatus.profile.height}) • ${mirrorStatus.capturedFrames} kare işlendi"
                                is MirrorStatus.Error -> "Hata: ${mirrorStatus.message}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isMirrorActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Çözünürlük Profili (${selectedVehicle.systemName})",
                    style = MaterialTheme.typography.labelLarge
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MirrorProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = selectedProfile == profile,
                            enabled = !isMirrorActive,
                            onClick = { onSelectProfile(profile) },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            label = { Text(profile.title) }
                        )
                    }
                }

                Text(
                    text = selectedProfile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isMirrorActive) {
                    Button(
                        onClick = onStartMirror,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircle,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ekran Yansıtmayı Başlat", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = onStopMirror,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ekran Yansıtmayı Durdur", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Android Auto Bağlantı Durum Kartı
        Card(
            shape = cardShape,
            border = if (isCarConnected) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
            } else {
                cardBorder
            },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionIconBadge(
                        icon = Icons.Rounded.DirectionsCar,
                        accentColor = if (isCarConnected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Android Auto (${selectedVehicle.shortTitle})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = if (isCarConnected) {
                        "${selectedVehicle.displayName} (${selectedVehicle.systemName}) veya DHU şu anda bağlı ve aktif."
                    } else {
                        "Araç bağlantısı bekleniyor. Telefonunuzu ${selectedVehicle.displayName} multimedya sistemine veya DHU emülatörüne bağladığınızda araç ekranı otomatik devreye girer."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Uzun Yol & Arka Plan Oynatma Kartı
        Card(
            shape = cardShape,
            border = if (isBackgroundPlaybackActive || isPocketDimMode) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
            } else {
                cardBorder
            },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionIconBadge(
                        icon = Icons.Rounded.Headphones,
                        accentColor = if (isBackgroundPlaybackActive) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Uzun Yol & Arka Plan Oynatma",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isBackgroundPlaybackActive) {
                                "Aktif • Tuş kilidi kapansa da tarayıcı sesi sürdürülür"
                            } else {
                                "Tuş kilidinde sesi koruyun veya ekranı %1 parlaklığa düşürün"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBackgroundPlaybackActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = onToggleBackgroundPlayback,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isBackgroundPlaybackActive) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isBackgroundPlaybackActive) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (isBackgroundPlaybackActive) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBackgroundPlaybackActive) {
                            "Arka Plan Ses Korumasını Durdur"
                        } else {
                            "Arka Plan Ses & Kilit Koruması"
                        }
                    )
                }

                OutlinedButton(
                    onClick = onTogglePocketDimMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isPocketDimMode) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isPocketDimMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (isPocketDimMode) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DarkMode,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPocketDimMode) {
                            "Yolculuk Karartma Modunu Kapat"
                        } else {
                            "Yolculuk Karartma Modu (%1 Parlaklık)"
                        }
                    )
                }
            }
        }

        // Hızlı Web & Video Kısayolları
        Card(
            shape = cardShape,
            border = cardBorder,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionIconBadge(
                        icon = Icons.Rounded.Language,
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Hızlı Web & Video Kaynakları",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Seçilen kaynak dahili WebView sekmesinde tam ekran video desteğiyle açılır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                CompanionStateRepository.defaultBookmarks.forEachIndexed { index, bookmark ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val accent = bookmarkAccentColor(bookmark.title)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenBookmark(bookmark.url) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionIconBadge(
                                icon = Icons.Rounded.PlayCircle,
                                accentColor = accent,
                                sizeDp = 36
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bookmark.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = bookmark.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserPane(
    webView: WebView,
    browserState: BrowserState,
    isPocketDimMode: Boolean,
    onTogglePocketDimMode: () -> Unit,
    onNavigateToUrl: (String) -> Unit,
    onToggleDesktopMode: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var urlInput by remember(browserState.currentUrl) {
        mutableStateOf(browserState.currentUrl)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = Color(0xFF0F1219),
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = browserState.canGoBack,
                        onClick = { if (webView.canGoBack()) webView.goBack() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri"
                        )
                    }
                    IconButton(
                        enabled = browserState.canGoForward,
                        onClick = { if (webView.canGoForward()) webView.goForward() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "İleri"
                        )
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        textStyle = MaterialTheme.typography.bodySmall,
                        placeholder = {
                            Text(
                                text = "URL veya arama girin...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailingIcon = if (urlInput.isNotEmpty()) {
                            {
                                IconButton(onClick = { urlInput = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Adresi Temizle"
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                focusManager.clearFocus()
                                onNavigateToUrl(urlInput)
                            }
                        )
                    )

                    IconButton(onClick = { webView.reload() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Yenile"
                        )
                    }
                    IconButton(onClick = onToggleDesktopMode) {
                        Icon(
                            imageVector = Icons.Rounded.DesktopWindows,
                            contentDescription = "Masaüstü Modu",
                            tint = if (browserState.isDesktopMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = onTogglePocketDimMode) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = "Yolculuk Karartma Modu",
                            tint = if (isPocketDimMode) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (browserState.isLoading) {
                    LinearProgressIndicator(
                        progress = { (browserState.progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { container ->
                if (webView.parent !== container) {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    container.removeAllViews()
                    container.addView(
                        webView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: Context,
    initialUrl: String,
    desktopMode: Boolean,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    onRenderProcessGone: () -> Unit
): WebView {
    return WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Activity yeniden oluşturulduğunda kayıtlı masaüstü modu ile UA uyumlu kalsın
            userAgentString = if (desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
        }

        webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                CompanionStateRepository.updateBrowserState { state ->
                    state.copy(
                        currentUrl = url ?: state.currentUrl,
                        isLoading = true,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true
                    )
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                // YouTube ve TRT tabii gibi tek sayfa (SPA) uygulamalarda geri tuşu ve URL senkronizasyonu
                CompanionStateRepository.updateBrowserState { state ->
                    state.copy(
                        currentUrl = url ?: state.currentUrl,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true
                    )
                }
                injectBackgroundPlaybackGuard(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                CompanionStateRepository.updateBrowserState { state ->
                    state.copy(
                        currentUrl = url ?: state.currentUrl,
                        pageTitle = view?.title?.takeIf { it.isNotBlank() } ?: "Web Tarayıcı",
                        isLoading = false,
                        progress = 100,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true
                    )
                }
                injectBackgroundPlaybackGuard(view)
                if (url?.contains("youtube.com/watch") == true) {
                    view?.evaluateJavascript(
                        """
                        (function() {
                            var tryPlay = function(attempts) {
                                var v = document.querySelector('video');
                                if (v && v.paused) {
                                    v.play().catch(function(){});
                                }
                                var btn = document.querySelector('.ytp-large-play-button, button[aria-label*="Oynat"], button[aria-label*="Play"]');
                                if (btn) { btn.click(); }
                                if (attempts > 0) {
                                    setTimeout(function() { tryPlay(attempts - 1); }, 1000);
                                }
                            };
                            setTimeout(function() { tryPlay(4); }, 800);
                        })();
                        """.trimIndent(),
                        null
                    )
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase() ?: return false
                // Yalnızca http/https adreslerini WebView içinde tut; harici intent şemalarını engelle
                return scheme != "http" && scheme != "https"
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                // Video oynatırken WebView render süreci çökerse (bellek baskısı vb.) tüm
                // uygulamanın kapanmasını önle: bozuk WebView'ı bırakıp ekranı yeniden kur.
                Log.w(TAG, "WebView render süreci sonlandı (crash=${detail?.didCrash()})")
                CompanionStateRepository.updateBrowserState {
                    it.copy(isLoading = false, canGoBack = false, canGoForward = false)
                }
                onRenderProcessGone()
                return true
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                CompanionStateRepository.updateBrowserState { state ->
                    state.copy(
                        progress = newProgress,
                        isLoading = newProgress < 100
                    )
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    CompanionStateRepository.updateBrowserState { state ->
                        state.copy(pageTitle = title)
                    }
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    onEnterFullscreen(view, callback)
                } else {
                    super.onShowCustomView(view, callback)
                }
            }

            override fun onHideCustomView() {
                onExitFullscreen()
                super.onHideCustomView()
            }
        }

        loadUrl(initialUrl)
    }
}

private fun injectBackgroundPlaybackGuard(view: WebView?) {
    view?.evaluateJavascript(
        """
        (function() {
            if (window.__carCompanionVisibilityGuard) return;
            window.__carCompanionVisibilityGuard = true;
            try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
            } catch (e) {}
            document.addEventListener('visibilitychange', function(e) {
                e.stopImmediatePropagation();
            }, true);
        })();
        """.trimIndent(),
        null
    )
}

private fun checkNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
