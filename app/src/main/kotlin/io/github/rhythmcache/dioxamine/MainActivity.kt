package io.github.rhythmcache.dioxamine

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rhythmcache.dioxamine.adb.*
import io.github.rhythmcache.dioxamine.core.*
import io.github.rhythmcache.dioxamine.fastboot.FastbootScreen
import io.github.rhythmcache.dioxamine.fastboot.FastbootViewModel
import io.github.rhythmcache.dioxamine.fastboot.ListenForFastbootDevices
import io.github.rhythmcache.dioxamine.flash.FlashScriptScreen
import io.github.rhythmcache.dioxamine.flash.FlashScriptViewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import io.github.rhythmcache.dioxamine.home.KaoriosAmbientBackdrop
import io.github.rhythmcache.dioxamine.home.KaoriosBottomDock
import io.github.rhythmcache.dioxamine.home.KaoriosHomeScreen
import io.github.rhythmcache.dioxamine.home.KaoriosNavTab
import io.github.rhythmcache.dioxamine.home.KaoriosSettingsScreen
import io.github.rhythmcache.dioxamine.home.KaoriosToolPage
import io.github.rhythmcache.dioxamine.home.KaoriosToolSubHeader
import io.github.rhythmcache.dioxamine.home.KaoriosToolsScreen
import io.github.rhythmcache.dioxamine.home.LocalDockHazeState
import io.github.rhythmcache.dioxamine.home.LocalFrostedGlassEnabled
import io.github.rhythmcache.dioxamine.scrcpy.ScrcpyScreen
import io.github.rhythmcache.dioxamine.scrcpy.ScrcpyViewModel
import io.github.rhythmcache.dioxamine.settings.DonateDialog
import io.github.rhythmcache.dioxamine.settings.SettingsScreen
import io.github.rhythmcache.dioxamine.plugin.PluginsScreen
import kotlinx.coroutines.launch
import io.github.rhythmcache.adb.AdbDeviceMode
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File

// ---------------------------------------------------------------------------
// Navigation
// ---------------------------------------------------------------------------

enum class Tab(@StringRes val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    ADB(R.string.tab_adb, Icons.Filled.PhoneAndroid),
    SCRCPY(R.string.tab_scrcpy, Icons.AutoMirrored.Filled.ScreenShare),
    FASTBOOT(R.string.tab_fastboot, Icons.Filled.Bolt),
    PLUGINS(R.string.tab_plugins, Icons.Filled.Extension),
    FLASH(R.string.tab_flash, Icons.Filled.SystemUpdate),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings)
}

class MainActivity : AppCompatActivity() {
    companion object {
        // Owner-token pattern: prevents a disposing/unmounting screen from clobbering a newly active
        // screen's key interceptor during overlapping Compose transitions or recomposition.
        private var interceptorOwner: Any? = null
        private var activeInterceptor: ((KeyEvent) -> Boolean)? = null

        fun setKeyEventInterceptor(owner: Any, interceptor: (KeyEvent) -> Boolean) {
            interceptorOwner = owner
            activeInterceptor = interceptor
        }

        fun clearKeyEventInterceptor(owner: Any) {
            if (interceptorOwner === owner) {
                interceptorOwner = null
                activeInterceptor = null
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (activeInterceptor?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen()
        enableEdgeToEdge()

        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (prefs.getBoolean("keep_alive_enabled", false)) {
            DioxForegroundService.start(this)
        }

        setContent {
            val context = LocalContext.current
            val prefsState = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
            var currentAppTheme by remember {
                mutableStateOf(
                    runCatching { AppTheme.valueOf(prefsState.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
                        .getOrDefault(AppTheme.SYSTEM)
                )
            }

            var currentUseMonet by remember {
                mutableStateOf(prefsState.getBoolean("use_monet", false))
            }

            var currentUiLayoutMode by remember {
                mutableStateOf(
                    runCatching {
                        UiLayoutMode.valueOf(prefsState.getString("ui_layout_mode", UiLayoutMode.KAORIOS_STANDARD.name) ?: UiLayoutMode.KAORIOS_STANDARD.name)
                    }.getOrDefault(UiLayoutMode.KAORIOS_STANDARD),
                )
            }

            DisposableEffect(Unit) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
                    if (key == "theme_mode") {
                        currentAppTheme = runCatching { AppTheme.valueOf(prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
                            .getOrDefault(AppTheme.SYSTEM)
                    } else if (key == "use_monet") {
                        currentUseMonet = prefs.getBoolean("use_monet", false)
                    } else if (key == "ui_layout_mode") {
                        currentUiLayoutMode = runCatching {
                            UiLayoutMode.valueOf(prefs.getString("ui_layout_mode", UiLayoutMode.KAORIOS_STANDARD.name) ?: UiLayoutMode.KAORIOS_STANDARD.name)
                        }.getOrDefault(UiLayoutMode.KAORIOS_STANDARD)
                    }
                }
                prefsState.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefsState.unregisterOnSharedPreferenceChangeListener(listener) }
            }

            DioxamineTheme(
                appTheme = currentAppTheme,
                useMonet = currentUseMonet,
                uiLayoutMode = currentUiLayoutMode,
            ) {
                DioxamineApp(
                    keyDir = filesDir,
                    uiLayoutMode = currentUiLayoutMode,
                    isAmoled = currentAppTheme == AppTheme.AMOLED,
                )
            }
        }
    }
}

@Composable
fun DioxamineApp(
    keyDir: File,
    uiLayoutMode: UiLayoutMode = UiLayoutMode.KAORIOS_STANDARD,
    isAmoled: Boolean = false,
) {
    val context = LocalContext.current
    val tabs = Tab.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val vm: AdbViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdbViewModel(keyDir, context.applicationContext) as T
        }
    })
    val fastbootVm: FastbootViewModel = viewModel()
    val flashVm: FlashScriptViewModel = viewModel()
    val scrcpyVm: ScrcpyViewModel = viewModel()

    val coroutineScope = rememberCoroutineScope()
    val pluginRepo = remember { io.github.rhythmcache.dioxamine.plugin.PluginRepository(context.applicationContext, coroutineScope) }
    val permissionStore = remember { io.github.rhythmcache.dioxamine.plugin.PluginPermissionStore(context.applicationContext) }
    val permissionGate = remember { io.github.rhythmcache.dioxamine.plugin.PluginPermissionGate(store = permissionStore) }
    val dialogGate = remember { io.github.rhythmcache.dioxamine.plugin.PluginDialogGate() }
    val safBridge = remember { io.github.rhythmcache.dioxamine.plugin.PluginSafBridge(context.applicationContext) }

    io.github.rhythmcache.dioxamine.plugin.PluginPermissionDialogHost(permissionGate)
    io.github.rhythmcache.dioxamine.plugin.PluginDialogHost(dialogGate)
    io.github.rhythmcache.dioxamine.plugin.PluginSafLauncherHost(safBridge)

    ListenForUsbDevices(vm)
    ListenForFastbootDevices(fastbootVm)

    val adbConnectedCount = vm.devices.values.count { it.state is ConnectionState.Connected }
    val fastbootConnectedCount = if (fastbootVm.isConnected) 1 else fastbootVm.devices.size

    LaunchedEffect(adbConnectedCount, fastbootConnectedCount) {
        DioxForegroundService.updateDeviceCounts(context, adbConnectedCount, fastbootConnectedCount)
    }

    var isScrcpyFullScreen by remember { mutableStateOf(false) }
    var isPluginActive by remember { mutableStateOf(false) }
    var autoUpdateRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var showHomeDonateDialog by remember { mutableStateOf(false) }
    val kaoriosTabs = KaoriosNavTab.entries
    val kaoriosPagerState = rememberPagerState(initialPage = 0, pageCount = { kaoriosTabs.size })
    var kaoriosToolPage by remember { mutableStateOf<KaoriosToolPage?>(null) }
    val appPrefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var frostedGlassDock by remember { mutableStateOf(appPrefs.getBoolean("frosted_glass_dock", true)) }

    DisposableEffect(appPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == "frosted_glass_dock") {
                frostedGlassDock = p.getBoolean("frosted_glass_dock", true)
            }
        }
        appPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { appPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    if (showHomeDonateDialog) {
        DonateDialog(onDismiss = { showHomeDonateDialog = false })
    }

    // Silent background update check on launch against Pritam34/ReDioxamine-by-ArundharaMods
    LaunchedEffect(Unit) {
        if (!appPrefs.getBoolean("auto_check_updates", true)) return@LaunchedEffect
        UpdateChecker.fetchLatestRelease().onSuccess { release ->
            if (release.isNewer) {
                autoUpdateRelease = release
            }
        }
    }

    autoUpdateRelease?.let { release ->
        AlertDialog(
            onDismissRequest = { autoUpdateRelease = null },
            title = { Text(stringResource(R.string.update_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                            R.string.update_dialog_msg,
                            release.versionName,
                            BuildConfig.VERSION_NAME,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (release.releaseNotes.isNotBlank()) {
                        Text(
                            text = release.releaseNotes.take(300).trim() + if (release.releaseNotes.length > 300) "…" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val url = release.downloadUrl
                    autoUpdateRelease = null
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) {
                    Text(stringResource(R.string.update_btn_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { autoUpdateRelease = null }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }

    val isDark = LocalDarkTheme.current
    DisposableEffect(isScrcpyFullScreen, isDark) {
        val activity = context as? ComponentActivity
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
            if (isScrcpyFullScreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val activityOnDispose = context as? ComponentActivity
            val windowOnDispose = activityOnDispose?.window
            if (windowOnDispose != null) {
                val disposeController = WindowCompat.getInsetsController(windowOnDispose, windowOnDispose.decorView)
                disposeController.isAppearanceLightStatusBars = !isDark
                disposeController.isAppearanceLightNavigationBars = !isDark
                disposeController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val imeInsets = WindowInsets.ime
    val density = LocalDensity.current
    val isImeVisible by remember(imeInsets, density) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    val isFullScreen = isScrcpyFullScreen || isPluginActive

    val isClassic = uiLayoutMode == UiLayoutMode.CLASSIC

    // Navigate back inside Classic pager
    BackHandler(enabled = isClassic && pagerState.currentPage != Tab.ADB.ordinal && !isFullScreen) {
        coroutineScope.launch { pagerState.animateScrollToPage(Tab.ADB.ordinal) }
    }

    // Navigate back inside Kaorios testing layouts
    BackHandler(enabled = !isClassic && !isFullScreen && kaoriosToolPage != null) {
        kaoriosToolPage = null
    }
    BackHandler(enabled = !isClassic && !isFullScreen && kaoriosToolPage == null && kaoriosPagerState.currentPage != KaoriosNavTab.HOME.ordinal) {
        coroutineScope.launch { kaoriosPagerState.animateScrollToPage(KaoriosNavTab.HOME.ordinal) }
    }

    // Exit Scrcpy fullscreen on back gesture
    BackHandler(enabled = isScrcpyFullScreen) {
        isScrcpyFullScreen = false
    }

    if (!isClassic) {
        val showBottomDock = !isFullScreen && !isImeVisible && kaoriosToolPage == null
        val fastbootLabel = fastbootVm.connectedDeviceId?.let { id -> fastbootVm.devices[id]?.label ?: id }
        val openUrl: (String) -> Unit = { url ->
            if (url.isNotBlank()) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
        }
        val dockHazeState = rememberHazeState()
        CompositionLocalProvider(
            LocalDockHazeState provides dockHazeState,
            LocalFrostedGlassEnabled provides frostedGlassDock,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                val dockPadding = PaddingValues(bottom = if (showBottomDock) 86.dp else 0.dp)
                // Haze source captures ambient orbs + scrolling screens so the floating dock blurs real content behind it
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = dockHazeState),
                ) {
                    KaoriosAmbientBackdrop(enabled = frostedGlassDock, isAmoled = isAmoled)
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = if (isFullScreen) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .fillMaxSize()
                                    .widthIn(
                                        max = if (kaoriosToolPage == KaoriosToolPage.FLASH || kaoriosToolPage == KaoriosToolPage.SCRCPY) {
                                            GoldenRatio.MaxContentWidth
                                        } else {
                                            GoldenRatio.MaxSinglePaneWidth
                                        },
                                    )
                            },
                        ) {
                            val tool = kaoriosToolPage
                            if (tool != null) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (!isFullScreen) {
                                        KaoriosToolSubHeader(
                                            title = stringResource(tool.titleRes),
                                            onBack = { kaoriosToolPage = null },
                                        )
                                    }
                                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                                        when (tool) {
                                            KaoriosToolPage.ADB -> AdbScreen(vm)
                                            KaoriosToolPage.SCRCPY -> ScrcpyScreen(vm, scrcpyVm = scrcpyVm, onFullScreenChange = { isScrcpyFullScreen = it })
                                            KaoriosToolPage.FASTBOOT -> FastbootScreen(fastbootVm)
                                            KaoriosToolPage.FLASH -> FlashScriptScreen(fastbootVm = fastbootVm, flashVm = flashVm)
                                        }
                                    }
                                }
                            } else {
                                HorizontalPager(
                                    state = kaoriosPagerState,
                                    userScrollEnabled = !isFullScreen,
                                    beyondViewportPageCount = 1,
                                    flingBehavior = PagerDefaults.flingBehavior(
                                        state = kaoriosPagerState,
                                        snapAnimationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ),
                                    modifier = Modifier.fillMaxSize(),
                                ) { page ->
                                    when (kaoriosTabs[page]) {
                                        KaoriosNavTab.HOME ->
                                            KaoriosHomeScreen(
                                                adbConnectedCount = adbConnectedCount,
                                                fastbootConnectedCount = fastbootConnectedCount,
                                                layoutMode = uiLayoutMode,
                                                onOpenDonate = { showHomeDonateDialog = true },
                                                onOpenTools = {
                                                    coroutineScope.launch {
                                                        kaoriosPagerState.animateScrollToPage(KaoriosNavTab.TOOLS.ordinal)
                                                    }
                                                },
                                                onOpenUrl = openUrl,
                                                bottomPadding = dockPadding,
                                            )
                                        KaoriosNavTab.TOOLS ->
                                            KaoriosToolsScreen(
                                                adbConnectedCount = adbConnectedCount,
                                                fastbootConnectedCount = fastbootConnectedCount,
                                                fastbootLabel = fastbootLabel,
                                                layoutMode = uiLayoutMode,
                                                onSelectTool = { kaoriosToolPage = it },
                                                onOpenDonate = { showHomeDonateDialog = true },
                                                onRefresh = { vm.triggerLocalAdbCheck() },
                                                bottomPadding = dockPadding,
                                            )
                                        KaoriosNavTab.PLUGINS ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .then(if (isFullScreen) Modifier else Modifier.statusBarsPadding().padding(bottom = dockPadding.calculateBottomPadding())),
                                            ) {
                                                PluginsScreen(
                                                    vm = vm,
                                                    fastbootVm = fastbootVm,
                                                    pluginRepo = pluginRepo,
                                                    permissionGate = permissionGate,
                                                    dialogGate = dialogGate,
                                                    safBridge = safBridge,
                                                    onPluginActiveChange = { isPluginActive = it },
                                                )
                                            }
                                        KaoriosNavTab.SETTINGS ->
                                            KaoriosSettingsScreen(
                                                vm = vm,
                                                layoutMode = uiLayoutMode,
                                                bottomPadding = dockPadding,
                                            )
                                    }
                                }
                            }
                        }
                    }
                }
                if (showBottomDock) {
                    val pageProgress =
                        (kaoriosPagerState.currentPage + kaoriosPagerState.currentPageOffsetFraction)
                            .coerceIn(0f, (kaoriosTabs.size - 1).toFloat())
                    Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                        KaoriosBottomDock(
                            selectedTab = kaoriosTabs[kaoriosPagerState.currentPage],
                            pageProgress = pageProgress,
                            layoutMode = uiLayoutMode,
                            frostedGlassEnabled = frostedGlassDock,
                            onSelectTab = { newTab ->
                                kaoriosToolPage = null
                                coroutineScope.launch {
                                    kaoriosPagerState.animateScrollToPage(
                                        page = newTab.ordinal,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                if (!isFullScreen) {
                    GlassTopTabBar(
                        tabs = tabs,
                        selectedIndex = pagerState.currentPage,
                        onSelectTab = { index ->
                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                        },
                    )
                }
            },
        ) { padding ->
            val layoutDirection = LocalLayoutDirection.current
            val contentPadding = remember(padding, isImeVisible, layoutDirection) {
                if (isImeVisible) {
                    PaddingValues(
                        start = padding.calculateStartPadding(layoutDirection),
                        top = padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(layoutDirection),
                        bottom = 0.dp,
                    )
                } else {
                    padding
                }
            }
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isFullScreen,
                beyondViewportPageCount = 1,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ),
                modifier = if (isFullScreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .padding(contentPadding)
                        .consumeWindowInsets(contentPadding)
                        .fillMaxSize()
                },
            ) { page ->
                val tab = tabs[page]
                val maxPaneWidth = if (tab == Tab.FLASH || tab == Tab.SCRCPY || isFullScreen) {
                    GoldenRatio.MaxContentWidth
                } else {
                    GoldenRatio.MaxSinglePaneWidth
                }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = if (isFullScreen) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxHeight()
                                .widthIn(max = maxPaneWidth)
                                .fillMaxWidth()
                        },
                    ) {
                        when (tab) {
                            Tab.ADB -> AdbScreen(vm)
                            Tab.SCRCPY -> ScrcpyScreen(vm, scrcpyVm = scrcpyVm, onFullScreenChange = { isScrcpyFullScreen = it })
                            Tab.FASTBOOT -> FastbootScreen(fastbootVm)
                            Tab.PLUGINS -> PluginsScreen(
                                vm = vm,
                                fastbootVm = fastbootVm,
                                pluginRepo = pluginRepo,
                                permissionGate = permissionGate,
                                dialogGate = dialogGate,
                                safBridge = safBridge,
                                onPluginActiveChange = { isPluginActive = it },
                            )
                            Tab.FLASH -> FlashScriptScreen(fastbootVm = fastbootVm, flashVm = flashVm)
                            Tab.SETTINGS -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTopTabBar(
    tabs: List<Tab>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val dockBg = if (isDark) {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF28121C).copy(alpha = 0.90f),
                Color(0xFF1D0D15).copy(alpha = 0.92f),
                Color(0xFF28121C).copy(alpha = 0.90f),
            ),
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.94f),
                Color(0xFFFFF0F5).copy(alpha = 0.96f),
                Color.White.copy(alpha = 0.94f),
            ),
        )
    }
    val dockBorder = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFF9EC2).copy(alpha = 0.30f),
                Color(0xFFFFB4D2).copy(alpha = 0.10f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFEEC6D6).copy(alpha = 0.85f),
            ),
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= GoldenRatio.TabletBreakpoint
        Column(
            modifier = Modifier
                .widthIn(max = GoldenRatio.MaxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceSm),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GoldenRatio.SpaceXs, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                        ) {
                            append("Re")
                        }
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            ),
                        ) {
                            append("Dioxamine")
                        }
                    },
                    fontSize = if (isWide) 21.sp else 19.sp,
                    letterSpacing = 0.2.sp,
                )

                val badgeBg = Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.13f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = if (isDark) 0.18f else 0.11f),
                    ),
                )
                val badgeBorder = Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.60f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.40f),
                    ),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeBg)
                        .border(width = 1.dp, brush = badgeBorder, shape = RoundedCornerShape(50))
                        .padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceXs),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Text(
                        text = "ARUNDHARA MODS",
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                    )
                }
            }

            // Dynamic glowing expanding-pill dock — zero clipped text on phones, full labels on tablets
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (isDark) 8.dp else 10.dp,
                        shape = RoundedCornerShape(GoldenRatio.RadiusXl),
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    )
                    .clip(RoundedCornerShape(GoldenRatio.RadiusXl))
                    .background(dockBg)
                    .border(width = 1.dp, brush = dockBorder, shape = RoundedCornerShape(GoldenRatio.RadiusXl))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isWide) {
                        Arrangement.spacedBy(GoldenRatio.SpaceSm, Alignment.CenterHorizontally)
                    } else {
                        Arrangement.SpaceBetween
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = index == selectedIndex
                        val pillScale by animateFloatAsState(
                            targetValue = if (selected) 1.0f else 0.94f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "pillScale",
                        )
                        val iconColor by animateColorAsState(
                            targetValue = if (selected) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "iconColor",
                        )
                        val hPad by animateDpAsState(
                            targetValue = if (selected || isWide) GoldenRatio.SpaceMd else 11.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "tabPad",
                        )
                        val activeGradient = Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                            ),
                        )

                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = pillScale
                                    scaleY = pillScale
                                }
                                .then(
                                    if (selected) {
                                        Modifier.shadow(
                                            elevation = 6.dp,
                                            shape = RoundedCornerShape(GoldenRatio.RadiusLg),
                                            spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(RoundedCornerShape(GoldenRatio.RadiusLg))
                                .then(
                                    if (selected) {
                                        Modifier.background(activeGradient)
                                    } else {
                                        Modifier.background(Color.Transparent)
                                    },
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSelectTab(index) }
                                .padding(horizontal = hPad, vertical = GoldenRatio.SpaceSm),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (selected || isWide) 6.dp else 0.dp),
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = iconColor,
                                    modifier = Modifier.size(19.dp),
                                )
                                AnimatedVisibility(
                                    visible = selected || isWide,
                                    enter = expandHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ) + fadeIn(),
                                    exit = shrinkHorizontally(
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    ) + fadeOut(),
                                ) {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = iconColor,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
