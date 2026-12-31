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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rhythmcache.dioxamine.BuildConfig
import io.github.rhythmcache.dioxamine.R
import io.github.rhythmcache.dioxamine.core.FormatUtils
import io.github.rhythmcache.dioxamine.core.GoldenRatio
import io.github.rhythmcache.dioxamine.core.LocalDarkTheme
import io.github.rhythmcache.dioxamine.core.UiLayoutMode

enum class KaoriosNavTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(R.string.kaorios_nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    TOOLS(R.string.kaorios_nav_tools, Icons.Filled.Terminal, Icons.Filled.Terminal),
    PLUGINS(R.string.tab_plugins, Icons.Filled.Extension, Icons.Filled.Extension),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings, Icons.Filled.Settings),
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
private fun kaoriosCardBorder(layoutMode: UiLayoutMode): BorderStroke? =
    if (layoutMode == UiLayoutMode.KAORIOS_STANDARD) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }

@Composable
private fun kaoriosCardColor(): Color = MaterialTheme.colorScheme.surfaceContainer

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
    val border = kaoriosCardBorder(layoutMode)
    val cardColor = kaoriosCardColor()
    val cardShape = RoundedCornerShape(if (isMiuix) 20.dp else 22.dp)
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
                    AppBadgeAvatar(sizeDp = 28)
                    Icon(
                        painter = painterResource(R.drawable.ic_gh),
                        contentDescription = stringResource(R.string.cd_github),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp).clickable { onOpenUrl(BuildConfig.GITHUB_URL) },
                    )
                    if (BuildConfig.TELEGRAM_URL.isNotBlank()) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tg),
                            contentDescription = stringResource(R.string.cd_telegram),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp).clickable { onOpenUrl(BuildConfig.TELEGRAM_URL) },
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isMiuix) 2.dp else 6.dp),
            ) {
                TopActionButton(isMiuix = isMiuix, icon = Icons.Filled.Refresh, desc = stringResource(R.string.btn_refresh)) {
                    refreshTick++
                }
                TopActionButton(isMiuix = isMiuix, icon = Icons.Filled.Info, desc = stringResource(R.string.settings_about_donate)) {
                    onOpenDonate()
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
            AppBadgeAvatar(sizeDp = if (isMiuix) 80 else 68, cornerDp = 22)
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
                text = "v${BuildConfig.VERSION_NAME} • ArundharaMods",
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
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
                HardwareRow(Icons.Filled.DeveloperBoard, stringResource(R.string.kaorios_spec_chipset), specs.chipset, isMiuix)
                HardwareRow(Icons.Filled.Memory, stringResource(R.string.kaorios_spec_ram), specs.ramSummary, isMiuix)
                HardwareRow(Icons.Filled.BatteryChargingFull, stringResource(R.string.kaorios_spec_battery), specs.batterySummary, isMiuix)
                HardwareRow(Icons.Filled.Smartphone, stringResource(R.string.kaorios_spec_resolution), specs.resolutionSummary, isMiuix)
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
    bottomPadding: PaddingValues,
) {
    val isMiuix = layoutMode == UiLayoutMode.KAORIOS_MIUIX
    val border = kaoriosCardBorder(layoutMode)
    val cardColor = kaoriosCardColor()
    val cardShape = RoundedCornerShape(if (isMiuix) 20.dp else 22.dp)
    val totalConnected = adbConnectedCount + fastbootConnectedCount

    val tools =
        listOf(
            Triple(KaoriosToolPage.ADB, Icons.Filled.Terminal, R.string.kaorios_tool_adb_desc),
            Triple(KaoriosToolPage.SCRCPY, Icons.AutoMirrored.Filled.ScreenShare, R.string.kaorios_tool_scrcpy_desc),
            Triple(KaoriosToolPage.FASTBOOT, Icons.Filled.Usb, R.string.kaorios_tool_fastboot_desc),
            Triple(KaoriosToolPage.FLASH, Icons.Filled.Bolt, R.string.kaorios_tool_flash_desc),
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
                )
                TopActionButton(isMiuix = true, icon = Icons.Filled.Info, desc = stringResource(R.string.settings_about_donate)) {
                    onOpenDonate()
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = GoldenRatio.SpaceSm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppBadgeAvatar(sizeDp = 26)
                    Text(text = BuildConfig.APP_NAME, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                TopActionButton(isMiuix = false, icon = Icons.Filled.Info, desc = stringResource(R.string.settings_about_donate)) {
                    onOpenDonate()
                }
            }
            Text(
                text = stringResource(R.string.kaorios_nav_tools),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        // Connection Status Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            border = border,
        ) {
            Column(modifier = Modifier.padding(GoldenRatio.SpaceMd + 3.dp)) {
                Row(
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
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (fastbootConnectedCount > 0) Icons.Filled.Bolt else Icons.Filled.Usb,
                            contentDescription = null,
                            tint = if (totalConnected > 0 || isMiuix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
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
                }
                if (!fastbootLabel.isNullOrBlank()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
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
            ) {
                Column(modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd + 3.dp)) {
                    tools.forEachIndexed { idx, (page, icon, descRes) ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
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
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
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
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        } else {
            tools.forEach { (page, icon, descRes) ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    color = cardColor,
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
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (page == KaoriosToolPage.FLASH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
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
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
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
    layoutMode: UiLayoutMode,
    frostedGlassEnabled: Boolean = false,
    onSelectTab: (KaoriosNavTab) -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val isMiuix = layoutMode == UiLayoutMode.KAORIOS_MIUIX
    val dockColor =
        when {
            frostedGlassEnabled && isDark -> Color(0xFF1C1C22).copy(alpha = 0.72f)
            frostedGlassEnabled -> Color.White.copy(alpha = 0.78f)
            isDark -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> Color.White
        }
    val dockBorder =
        when {
            frostedGlassEnabled && isDark -> BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
            frostedGlassEnabled -> BorderStroke(1.dp, Color.White.copy(alpha = 0.90f))
            isMiuix -> null
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier =
                Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .height(62.dp)
                    .shadow(
                        elevation = if (isDark) 12.dp else 10.dp,
                        shape = RoundedCornerShape(50),
                        spotColor = Color.Black.copy(alpha = 0.25f),
                    ),
            shape = RoundedCornerShape(50),
            color = dockColor,
            border = dockBorder,
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KaoriosNavTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.0f else 0.94f,
                        animationSpec =
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        label = "dockScale",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "dockColor",
                    )
                    val pillColor =
                        if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.16f else 0.12f)
                        } else {
                            Color.Transparent
                        }

                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .clip(RoundedCornerShape(50))
                                .background(pillColor)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSelectTab(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = stringResource(tab.labelRes),
                            tint = contentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                        )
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
    AppBadgeAvatar(sizeDp = sizeDp, cornerDp = cornerDp)
}

@Composable
private fun AppBadgeAvatar(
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
            modifier = Modifier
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
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit,
) {
    if (isMiuix) {
        IconButton(onClick = onClick) {
            Icon(imageVector = icon, contentDescription = desc, modifier = Modifier.size(21.dp))
        }
    } else {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            onClick = onClick,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = desc, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun HardwareRow(
    icon: ImageVector,
    label: String,
    value: String,
    isMiuix: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isMiuix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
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
