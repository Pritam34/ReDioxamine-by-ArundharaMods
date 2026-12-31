package io.github.rhythmcache.dioxamine.home

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import io.github.rhythmcache.dioxamine.BuildConfig
import io.github.rhythmcache.dioxamine.R
import io.github.rhythmcache.dioxamine.core.FormatUtils
import io.github.rhythmcache.dioxamine.core.GoldenRatio
import io.github.rhythmcache.dioxamine.core.LocalDarkTheme
import io.github.rhythmcache.dioxamine.core.UiLayoutMode

enum class KaoriosNavTab(
    val labelRes: Int,
    @DrawableRes val selectedIconRes: Int,
    @DrawableRes val unselectedIconRes: Int,
) {
    HOME(R.string.kaorios_nav_home, R.drawable.ic_k_home_filled, R.drawable.ic_k_home_outline),
    TOOLS(R.string.kaorios_nav_tools, R.drawable.ic_k_tools, R.drawable.ic_k_tools),
    PLUGINS(R.string.tab_plugins, R.drawable.ic_k_plugins, R.drawable.ic_k_plugins),
    SETTINGS(R.string.tab_settings, R.drawable.ic_k_settings, R.drawable.ic_k_settings),
}

enum class KaoriosToolPage(val titleRes: Int) {
    ADB(R.string.kaorios_tool_adb_title),
    SCRCPY(R.string.kaorios_tool_scrcpy_title),
    FASTBOOT(R.string.kaorios_tool_fastboot_title),
    FLASH(R.string.kaorios_tool_flash_title),
}

private data class HostDeviceSpecs(
    val modelLabel: String,
    val androidVersion: String,
    val storageUsed: String,
    val storageTotal: String,
    val storageFree: String,
    val chipset: String,
    val ramSummary: String,
    val batterySummary: String,
    val resolutionSummary: String,
)

private fun readHostDeviceSpecs(context: Context): HostDeviceSpecs {
    val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
    val model = Build.MODEL.orEmpty()
    val modelLabel = if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model".trim()

    val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    val totalBytes = statFs?.totalBytes ?: 0L
    val availBytes = statFs?.availableBytes ?: 0L
    val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)

    val chipset =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !Build.SOC_MODEL.isNullOrBlank() && Build.SOC_MODEL != Build.UNKNOWN) {
            Build.SOC_MODEL
        } else {
            Build.HARDWARE.orEmpty().ifBlank { "Android" }
        }

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val ramUsed = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)
    val ramSummary =
        if (memInfo.totalMem > 0L) {
            "${FormatUtils.formatFileSize(ramUsed)} / ${FormatUtils.formatFileSize(memInfo.totalMem)}"
        } else {
            "-"
        }

    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    val battIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = battIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val batterySummary =
        if (cap in 0..100) {
            if (isCharging) "$cap% • Charging" else "$cap%"
        } else {
            "-"
        }

    val dm = DisplayMetrics()
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    @Suppress("DEPRECATION")
    val realOk = runCatching { wm?.defaultDisplay?.getRealMetrics(dm); dm.widthPixels > 0 && dm.heightPixels > 0 }.getOrDefault(false)
    if (!realOk) {
        dm.setTo(context.resources.displayMetrics)
    }
    val w = minOf(dm.widthPixels, dm.heightPixels)
    val h = maxOf(dm.widthPixels, dm.heightPixels)
    val resolution = "$w × $h"

    return HostDeviceSpecs(
        modelLabel = modelLabel.ifBlank { "Android Device" },
        androidVersion = "Android ${Build.VERSION.RELEASE}",
        storageUsed = FormatUtils.formatFileSize(usedBytes),
        storageTotal = FormatUtils.formatFileSize(totalBytes),
        storageFree = FormatUtils.formatFileSize(availBytes),
        chipset = chipset,
        ramSummary = ramSummary,
        batterySummary = batterySummary,
        resolutionSummary = resolution,
    )
}

@Composable
fun KaoriosHomeScreen(
    adbConnectedCount: Int,
    fastbootConnectedCount: Int,
    layoutMode: UiLayoutMode,
    onOpenDonate: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenUrl: (String) -> Unit,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val specs = remember(refreshTick) { readHostDeviceSpecs(context) }
    val isMiuix = layoutMode == UiLayoutMode.KAORIOS_MIUIX
    val frosted = LocalFrostedGlassEnabled.current
    val border = kaoriosGlassCardBorder(layoutMode, frosted)
    val cardColor = kaoriosGlassCardColor(frosted)
    val cardShape = RoundedCornerShape(if (isMiuix) 20.dp else 22.dp)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (frosted) 0.45f else 0.65f)
    val titleGradient =
        Brush.horizontalGradient(
            colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
        )

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = GoldenRatio.SpaceMd)
                .padding(bottom = bottomPadding.calculateBottomPadding() + GoldenRatio.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = GoldenRatio.SpaceSm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isMiuix) {
                Text(
                    text = BuildConfig.APP_NAME,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KaoriosBrandAvatar(sizeDp = 28)
                    Icon(
                        painter = painterResource(R.drawable.ic_gh),
                        contentDescription = stringResource(R.string.cd_github),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(19.dp).clickable { onOpenUrl(BuildConfig.GITHUB_URL) },
                    )
                    if (BuildConfig.TELEGRAM_URL.isNotBlank()) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tg),
                            contentDescription = stringResource(R.string.cd_telegram),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(19.dp).clickable { onOpenUrl(BuildConfig.TELEGRAM_URL) },
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isMiuix) 2.dp else 6.dp),
            ) {
                TopActionButton(isMiuix = isMiuix, frosted = frosted, iconRes = R.drawable.ic_k_refresh, desc = stringResource(R.string.btn_refresh)) {
                    refreshTick++
                }
                TopActionButton(isMiuix = isMiuix, frosted = frosted, iconRes = R.drawable.ic_k_info, desc = stringResource(R.string.settings_about_donate)) {
                    onOpenDonate()
                }
                TopActionButton(isMiuix = isMiuix, frosted = frosted, iconRes = R.drawable.ic_k_power, desc = stringResource(R.string.kaorios_nav_tools)) {
                    onOpenTools()
                }
            }
        }

        // Hero Section
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (isMiuix) GoldenRatio.SpaceMd else GoldenRatio.SpaceLg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KaoriosBrandAvatar(sizeDp = if (isMiuix) 80 else 68, cornerDp = 22)
            Spacer(Modifier.height(GoldenRatio.SpaceMd))
            Text(
                text = BuildConfig.APP_NAME,
                style =
                    TextStyle(
                        fontSize = if (isMiuix) 28.sp else 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        brush = titleGradient,
                    ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "App: v${BuildConfig.VERSION_NAME} • ArundharaMods",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.kaorios_engine_status, adbConnectedCount, fastbootConnectedCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Device & Storage Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
        ) {
            Column(modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd + 3.dp)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTools() }
                            .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.kaorios_label_device),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (isMiuix) {
                            Text(
                                text = "${specs.modelLabel} • ${specs.androidVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isMiuix) {
                            Text(
                                text = specs.modelLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_k_chev_r),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                HorizontalDivider(color = dividerColor)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.kaorios_label_storage),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (isMiuix) {
                            Text(
                                text = "${specs.storageFree} free of ${specs.storageTotal}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!isMiuix) {
                        Text(
                            text = "${specs.storageUsed} / ${specs.storageTotal}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Hardware Section
        if (isMiuix) {
            Text(
                text = stringResource(R.string.kaorios_label_hardware),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
        ) {
            Column(
                modifier = Modifier.padding(GoldenRatio.SpaceMd + 3.dp),
                verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
            ) {
                if (!isMiuix) {
                    Column {
                        Text(
                            text = stringResource(R.string.kaorios_label_hardware),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.kaorios_label_hardware_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = dividerColor)
                }
                HardwareRow(R.drawable.ic_k_cpu, stringResource(R.string.kaorios_spec_chipset), specs.chipset, isMiuix)
                HardwareRow(R.drawable.ic_k_ram, stringResource(R.string.kaorios_spec_ram), specs.ramSummary, isMiuix)
                HardwareRow(R.drawable.ic_k_batt, stringResource(R.string.kaorios_spec_battery), specs.batterySummary, isMiuix)
                HardwareRow(R.drawable.ic_k_disp, stringResource(R.string.kaorios_spec_resolution), specs.resolutionSummary, isMiuix)
            }
        }
    }
}

@Composable
fun KaoriosToolsScreen(
    adbConnectedCount: Int,
    fastbootConnectedCount: Int,
    fastbootLabel: String?,
    layoutMode: UiLayoutMode,
    onSelectTool: (KaoriosToolPage) -> Unit,
    onOpenDonate: () -> Unit,
    onRefresh: () -> Unit = {},
    bottomPadding: PaddingValues,
) {
    val isMiuix = layoutMode == UiLayoutMode.KAORIOS_MIUIX
    val frosted = LocalFrostedGlassEnabled.current
    val border = kaoriosGlassCardBorder(layoutMode, frosted)
    val cardColor = kaoriosGlassCardColor(frosted)
    val cardShape = RoundedCornerShape(if (isMiuix) 20.dp else 22.dp)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (frosted) 0.45f else 0.65f)
    val totalConnected = adbConnectedCount + fastbootConnectedCount
    val isDark = LocalDarkTheme.current
    val iconBoxBg =
        if (frosted) {
            if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        }

    val tools =
        listOf(
            Triple(KaoriosToolPage.ADB, R.drawable.ic_k_tools, R.string.kaorios_tool_adb_desc),
            Triple(KaoriosToolPage.SCRCPY, R.drawable.ic_k_screen, R.string.kaorios_tool_scrcpy_desc),
            Triple(KaoriosToolPage.FASTBOOT, R.drawable.ic_k_usb, R.string.kaorios_tool_fastboot_desc),
            Triple(KaoriosToolPage.FLASH, R.drawable.ic_k_flash, R.string.kaorios_tool_flash_desc),
        )

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = GoldenRatio.SpaceMd)
                .padding(bottom = bottomPadding.calculateBottomPadding() + GoldenRatio.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
    ) {
        if (isMiuix) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = GoldenRatio.SpaceSm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.kaorios_nav_tools),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    TopActionButton(isMiuix = true, frosted = frosted, iconRes = R.drawable.ic_k_refresh, desc = stringResource(R.string.btn_refresh)) {
                        onRefresh()
                    }
                    TopActionButton(isMiuix = true, frosted = frosted, iconRes = R.drawable.ic_k_info, desc = stringResource(R.string.settings_about_donate)) {
                        onOpenDonate()
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = GoldenRatio.SpaceSm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KaoriosBrandAvatar(sizeDp = 26)
                    Text(
                        text = BuildConfig.APP_NAME,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TopActionButton(isMiuix = false, frosted = frosted, iconRes = R.drawable.ic_k_refresh, desc = stringResource(R.string.btn_refresh)) {
                        onRefresh()
                    }
                    TopActionButton(isMiuix = false, frosted = frosted, iconRes = R.drawable.ic_k_info, desc = stringResource(R.string.settings_about_donate)) {
                        onOpenDonate()
                    }
                }
            }
            Text(
                text = stringResource(R.string.kaorios_nav_tools),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // Connection Status Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = border,
        ) {
            Column(modifier = Modifier.padding(GoldenRatio.SpaceMd + 3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isMiuix) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        iconBoxBg
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(if (fastbootConnectedCount > 0) R.drawable.ic_k_flash else R.drawable.ic_k_usb),
                            contentDescription = null,
                            tint = if (totalConnected > 0 || isMiuix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.kaorios_conn_status_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (totalConnected > 0) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                            Text(
                                text =
                                    if (totalConnected > 0) {
                                        stringResource(R.string.kaorios_conn_ready, adbConnectedCount, fastbootConnectedCount)
                                    } else {
                                        stringResource(R.string.kaorios_conn_idle)
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TopActionButton(
                        isMiuix = isMiuix,
                        frosted = frosted,
                        iconRes = R.drawable.ic_k_refresh,
                        desc = stringResource(R.string.btn_refresh),
                        onClick = onRefresh,
                    )
                }
                if (!fastbootLabel.isNullOrBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = dividerColor)
                    Text(
                        text = fastbootLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (isMiuix) {
            Text(
                text = stringResource(R.string.kaorios_device_tools_header),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                color = cardColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = border,
            ) {
                Column(modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd + 3.dp)) {
                    tools.forEachIndexed { idx, (page, iconRes, descRes) ->
                        if (idx > 0) {
                            HorizontalDivider(color = dividerColor)
                        }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTool(page) }
                                    .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(page.titleRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_k_chev_r),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        } else {
            tools.forEach { (page, iconRes, descRes) ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    color = cardColor,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = border,
                    onClick = { onSelectTool(page) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(iconBoxBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = if (page == KaoriosToolPage.FLASH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(page.titleRes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(iconBoxBg)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (frosted) 0.5f else 1f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_k_arrow_r),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KaoriosToolSubHeader(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = GoldenRatio.SpaceSm, vertical = GoldenRatio.SpaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_close),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun KaoriosBottomDock(
    selectedTab: KaoriosNavTab,
    pageProgress: Float = selectedTab.ordinal.toFloat(),
    layoutMode: UiLayoutMode,
    frostedGlassEnabled: Boolean = true,
    onSelectTab: (KaoriosNavTab) -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val isMiuix = layoutMode == UiLayoutMode.KAORIOS_MIUIX
    val hazeState = LocalDockHazeState.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tabs = KaoriosNavTab.entries
    val maxIndex = (tabs.size - 1).toFloat()
    val dockShape = RoundedCornerShape(50)

    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(selectedTab.ordinal.toFloat()) }
    var lastHapticIndex by remember { mutableIntStateOf(selectedTab.ordinal) }

    val pillPos = if (isDragging) dragProgress else pageProgress.coerceIn(0f, maxIndex)
    val pillScale by animateFloatAsState(
        targetValue = if (isDragging) 1.035f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "activePillScale",
    )

    val dockFill =
        when {
            frostedGlassEnabled && isDark -> Color(0xFF1C1C24).copy(alpha = 0.56f)
            frostedGlassEnabled -> Color.White.copy(alpha = 0.62f)
            isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> Color.White
        }
    val dockBorder =
        when {
            frostedGlassEnabled && isDark ->
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f)),
                    ),
                )
            frostedGlassEnabled ->
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.08f)),
                    ),
                )
            isMiuix -> null
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }

    // Active sliding glass pill matches preview: translucent white capsule + specular top rim + pink icon & label!
    val activePillBg =
        when {
            isDark -> Color.White.copy(alpha = 0.17f)
            frostedGlassEnabled -> Color.White.copy(alpha = 0.80f)
            else -> Color.Black.copy(alpha = 0.08f)
        }
    val activePillBorder =
        when {
            frostedGlassEnabled && isDark ->
                BorderStroke(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.05f)),
                    ),
                )
            frostedGlassEnabled ->
                BorderStroke(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.96f), Color.Black.copy(alpha = 0.06f)),
                    ),
                )
            else -> null
        }
    val activeFg = if (isDark) Color(0xFFF5567C) else Color(0xFFC8105C)
    val inactiveFg = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val blurModifier =
            if (frostedGlassEnabled && hazeState != null) {
                Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = if (isDark) Color(0xFF111116) else Color(0xFFF4F2F7),
                        tint = HazeTint(dockFill),
                        blurRadius = 24.dp,
                        noiseFactor = 0.04f,
                    ),
                )
            } else {
                Modifier.background(dockFill)
            }

        Box(
            modifier =
                Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .height(62.dp)
                    .shadow(
                        elevation = if (isDark) 16.dp else 12.dp,
                        shape = dockShape,
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f),
                    )
                    .clip(dockShape)
                    .then(blurModifier)
                    .then(if (dockBorder != null) Modifier.border(dockBorder, dockShape) else Modifier)
                    .padding(5.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val slotWidth = maxWidth / tabs.size
                val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)

                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .pointerInput(tabs.size, slotWidthPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { startOffset ->
                                        isDragging = true
                                        val startSlot = (startOffset.x / slotWidthPx - 0.5f).coerceIn(0f, maxIndex)
                                        dragProgress = startSlot
                                        lastHapticIndex = startSlot.roundToInt().coerceIn(0, tabs.lastIndex)
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val next = (dragProgress + dragAmount / slotWidthPx).coerceIn(0f, maxIndex)
                                        dragProgress = next
                                        val snapped = next.roundToInt().coerceIn(0, tabs.lastIndex)
                                        if (snapped != lastHapticIndex) {
                                            lastHapticIndex = snapped
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            currentOnSelectTab(tabs[snapped])
                                        }
                                    },
                                    onDragEnd = {
                                        val target = dragProgress.roundToInt().coerceIn(0, tabs.lastIndex)
                                        isDragging = false
                                        currentOnSelectTab(tabs[target])
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                    },
                                )
                            },
                ) {
                    // Single continuous sliding frosted pill behind all tab slots
                    Box(
                        modifier =
                            Modifier
                                .width(slotWidth)
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = pillPos * slotWidthPx
                                    scaleX = pillScale
                                    scaleY = pillScale
                                }
                                .clip(RoundedCornerShape(50))
                                .background(activePillBg)
                                .then(if (activePillBorder != null) Modifier.border(activePillBorder, RoundedCornerShape(50)) else Modifier),
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val focus = (1f - abs(pillPos - index)).coerceIn(0f, 1f)
                            val itemFg = lerp(inactiveFg, activeFg, focus)
                            val iconScale = 0.95f + 0.08f * focus
                            val iconRes = if (focus >= 0.5f) tab.selectedIconRes else tab.unselectedIconRes

                            Column(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                        .clip(RoundedCornerShape(50))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) { onSelectTab(tab) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    painter = painterResource(iconRes),
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = itemFg,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(tab.labelRes),
                                    fontSize = 10.sp,
                                    fontWeight = if (focus >= 0.5f) FontWeight.Bold else FontWeight.SemiBold,
                                    color = itemFg,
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

@Composable
fun KaoriosBrandAvatar(
    sizeDp: Int,
    cornerDp: Int = sizeDp / 2,
) {
    Box(
        modifier =
            Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(cornerDp.dp))
                .background(colorResource(R.color.ic_launcher_background)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_splash_logo),
            contentDescription = BuildConfig.APP_NAME,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.65f
                        scaleY = 1.65f
                    },
        )
    }
}

@Composable
private fun TopActionButton(
    isMiuix: Boolean,
    frosted: Boolean,
    @DrawableRes iconRes: Int,
    desc: String,
    onClick: () -> Unit,
) {
    if (isMiuix) {
        IconButton(onClick = onClick) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = desc,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
    } else {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = CircleShape,
            color = kaoriosGlassCardColor(frosted),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = kaoriosGlassCardBorder(UiLayoutMode.KAORIOS_STANDARD, frosted),
            onClick = onClick,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = desc,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun HardwareRow(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
    isMiuix: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (isMiuix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
