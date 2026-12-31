package io.github.rhythmcache.dioxamine.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import io.github.rhythmcache.dioxamine.BuildConfig
import io.github.rhythmcache.dioxamine.R
import io.github.rhythmcache.dioxamine.adb.AdbViewModel
import io.github.rhythmcache.dioxamine.core.AppLogger
import io.github.rhythmcache.dioxamine.core.AppReleaseInfo
import io.github.rhythmcache.dioxamine.core.AppTheme
import io.github.rhythmcache.dioxamine.core.DeviceInfoCollector
import io.github.rhythmcache.dioxamine.core.DioxForegroundService
import io.github.rhythmcache.dioxamine.core.GoldenRatio
import io.github.rhythmcache.dioxamine.core.UiLayoutMode
import io.github.rhythmcache.dioxamine.core.UpdateChecker
import io.github.rhythmcache.dioxamine.settings.DonateDialog
import io.github.rhythmcache.dioxamine.settings.supportedLanguages
import kotlinx.coroutines.launch
import java.util.zip.ZipOutputStream

@Composable
fun KaoriosSettingsScreen(
    vm: AdbViewModel,
    layoutMode: UiLayoutMode,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val isMiuix = layoutMode == UiLayoutMode.KAORIOS_MIUIX
    val isMonetSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var themeMode by remember {
        mutableStateOf(
            runCatching { AppTheme.valueOf(prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
                .getOrDefault(AppTheme.SYSTEM),
        )
    }
    var useMonet by remember { mutableStateOf(prefs.getBoolean("use_monet", false)) }
    var frostedGlass by remember { mutableStateOf(prefs.getBoolean("frosted_glass_dock", true)) }
    var autoCheckUpdates by remember { mutableStateOf(prefs.getBoolean("auto_check_updates", true)) }
    var keepAlive by remember { mutableStateOf(prefs.getBoolean("keep_alive_enabled", false)) }
    var detectLocalhost by remember { mutableStateOf(prefs.getBoolean("adb_detect_localhost", true)) }
    var autoConnectLocalhost by remember { mutableStateOf(prefs.getBoolean("adb_autoconnect_localhost", false)) }
    var allowCustomValues by remember { mutableStateOf(prefs.getBoolean("scrcpy_allow_custom_values", false)) }
    var autoRecord by remember { mutableStateOf(prefs.getBoolean("scrcpy_auto_record", false)) }
    var loggingEnabled by remember { mutableStateOf(prefs.getBoolean("app_logging_enabled", true)) }
    var pluginWebViewDebug by remember { mutableStateOf(prefs.getBoolean("plugin_webview_debug", false)) }

    DisposableEffect(Unit) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            when (key) {
                "theme_mode" -> themeMode = runCatching { AppTheme.valueOf(p.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }.getOrDefault(AppTheme.SYSTEM)
                "use_monet" -> useMonet = p.getBoolean("use_monet", false)
                "frosted_glass_dock" -> frostedGlass = p.getBoolean("frosted_glass_dock", true)
                "auto_check_updates" -> autoCheckUpdates = p.getBoolean("auto_check_updates", true)
                "keep_alive_enabled" -> keepAlive = p.getBoolean("keep_alive_enabled", false)
                "adb_detect_localhost" -> detectLocalhost = p.getBoolean("adb_detect_localhost", true)
                "adb_autoconnect_localhost" -> autoConnectLocalhost = p.getBoolean("adb_autoconnect_localhost", false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var showLayoutDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showDonateDialog by remember { mutableStateOf(false) }
    var showAdbDialog by remember { mutableStateOf(false) }
    var showScrcpyDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showRegenDialog by remember { mutableStateOf(false) }
    var showClearLogsDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateDialogRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

    val openUrl: (String) -> Unit = { url ->
        if (url.isNotBlank()) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(context, context.getString(R.string.settings_notif_perm_denied_warning), Toast.LENGTH_LONG).show()
        }
    }
    val batteryOptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { _ ->
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
            Toast.makeText(context, context.getString(R.string.settings_battery_opt_denied_warning), Toast.LENGTH_LONG).show()
        }
    }
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) vm.loadCustomKey(bytes)
        }
    }
    val exportKeyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val pemText = vm.getPrivateKeyPem() ?: throw Exception(context.getString(R.string.err_no_adb_key_file))
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(pemText.toByteArray(Charsets.US_ASCII))
                }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.msg_key_exported), Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, context.getString(R.string.msg_export_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
    val exportLogsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ZipOutputStream(out).use { zos ->
                        AppLogger.writePersistedLogsToZip(zos, DeviceInfoCollector.collect(includeTargetDevice = false))
                    }
                }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.msg_logs_exported), Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, context.getString(R.string.msg_export_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }

    val toggleKeepAlive: (Boolean) -> Unit = { enable ->
        if (enable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
                    runCatching {
                        batteryOptLauncher.launch(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            },
                        )
                    }
                }
            }
            keepAlive = true
            prefs.edit().putBoolean("keep_alive_enabled", true).apply()
            DioxForegroundService.start(context)
        } else {
            keepAlive = false
            prefs.edit().putBoolean("keep_alive_enabled", false).apply()
            DioxForegroundService.stop(context)
        }
    }

    val currentAppLocales = AppCompatDelegate.getApplicationLocales()
    val currentTag = if (currentAppLocales.isEmpty) null else currentAppLocales.toLanguageTags()
    val currentLanguage = supportedLanguages.find { it.languageTag == currentTag } ?: supportedLanguages.first()

    val cardColor = kaoriosGlassCardColor(frostedGlass)
    val cardBorder = kaoriosGlassCardBorder(layoutMode, frostedGlass)
    val cardShape = RoundedCornerShape(if (isMiuix) 20.dp else 22.dp)
    val iconTint = if (isMiuix) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface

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
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = GoldenRatio.SpaceSm),
        )

        // Banner Card (Bubu & Dudu + App Info)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = cardBorder,
            onClick = { showDonateDialog = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                KaoriosBrandAvatar(sizeDp = 50, cornerDp = 16)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = BuildConfig.APP_NAME,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} • by ArundharaMods",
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
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Appearance Section
        KaoriosSectionLabel(stringResource(R.string.kaorios_section_appearance))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = cardBorder,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                KaoriosPainterRow(
                    iconRes = R.drawable.ic_k_palette,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_ui_layout_title),
                    subtitle = stringResource(layoutMode.labelRes),
                    onClick = { showLayoutDialog = true },
                )
                KaoriosRowDivider()
                KaoriosNavRow(
                    icon = Icons.Filled.AutoAwesome,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_theme_mode_header),
                    subtitle = stringResource(themeMode.labelRes),
                    onClick = { showThemeDialog = true },
                )
                KaoriosRowDivider()
                KaoriosPainterSwitchRow(
                    iconRes = R.drawable.ic_k_screen,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_frosted_dock_title),
                    subtitle = stringResource(R.string.settings_frosted_dock_desc),
                    checked = frostedGlass,
                    onCheckedChange = {
                        frostedGlass = it
                        prefs.edit().putBoolean("frosted_glass_dock", it).apply()
                    },
                )
                if (isMonetSupported) {
                    KaoriosRowDivider()
                    KaoriosSwitchRow(
                        icon = Icons.Filled.Tune,
                        iconTint = iconTint,
                        title = stringResource(R.string.settings_ui_style_material_you),
                        subtitle = stringResource(R.string.settings_theme_dynamic_desc),
                        checked = useMonet,
                        onCheckedChange = {
                            useMonet = it
                            prefs.edit().putBoolean("use_monet", it).apply()
                        },
                    )
                }
                KaoriosRowDivider()
                KaoriosPainterRow(
                    iconRes = R.drawable.ic_k_globe,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(currentLanguage.nameRes),
                    onClick = { showLanguageDialog = true },
                )
            }
        }

        // Updates & Support Section
        KaoriosSectionLabel(stringResource(R.string.kaorios_section_updates_support))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = cardBorder,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                KaoriosPainterSwitchRow(
                    iconRes = R.drawable.ic_k_update,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_auto_update_title),
                    subtitle = "Pritam34/ReDioxamine",
                    checked = autoCheckUpdates,
                    onCheckedChange = {
                        autoCheckUpdates = it
                        prefs.edit().putBoolean("auto_check_updates", it).apply()
                    },
                )
                KaoriosRowDivider()
                KaoriosPainterRow(
                    iconRes = R.drawable.ic_k_refresh,
                    iconTint = iconTint,
                    title = if (isCheckingUpdate) {
                        stringResource(R.string.settings_about_checking_updates)
                    } else {
                        stringResource(R.string.settings_about_check_updates)
                    },
                    subtitle = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                    onClick = {
                        if (!isCheckingUpdate) {
                            isCheckingUpdate = true
                            Toast.makeText(context, context.getString(R.string.update_checking), Toast.LENGTH_SHORT).show()
                            scope.launch {
                                val result = UpdateChecker.fetchLatestRelease()
                                isCheckingUpdate = false
                                result.onSuccess { release ->
                                    if (release.isNewer) {
                                        updateDialogRelease = release
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.update_already_latest), Toast.LENGTH_SHORT).show()
                                    }
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.update_check_failed, err.localizedMessage ?: "Unknown error"),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        }
                    },
                )
                KaoriosRowDivider()
                KaoriosPainterRow(
                    iconRes = R.drawable.ic_k_heart,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = stringResource(R.string.settings_about_donate),
                    subtitle = "${BuildConfig.UPI_ID} • Tap for QR",
                    onClick = { showDonateDialog = true },
                )
                if (BuildConfig.TELEGRAM_URL.isNotBlank()) {
                    KaoriosRowDivider()
                    KaoriosPainterRow(
                        iconRes = R.drawable.ic_tg,
                        iconTint = iconTint,
                        title = stringResource(R.string.cd_telegram),
                        subtitle = "@arundhara",
                        onClick = { openUrl(BuildConfig.TELEGRAM_URL) },
                    )
                }
                KaoriosRowDivider()
                KaoriosNavRow(
                    icon = Icons.Filled.Code,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_about_source_code),
                    subtitle = "Pritam34/ReDioxamine-by-ArundharaMods",
                    onClick = { openUrl(BuildConfig.SOURCE_CODE_URL) },
                )
            }
        }

        // System & Tools Section
        KaoriosSectionLabel(stringResource(R.string.kaorios_section_system))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            color = cardColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = cardBorder,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                KaoriosSwitchRow(
                    icon = Icons.Filled.Tune,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_keep_alive_title),
                    subtitle = stringResource(R.string.settings_keep_alive_desc),
                    checked = keepAlive,
                    onCheckedChange = toggleKeepAlive,
                )
                KaoriosRowDivider()
                KaoriosNavRow(
                    icon = Icons.Filled.Key,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_key_title),
                    subtitle = stringResource(R.string.settings_adb_subtitle),
                    onClick = { showAdbDialog = true },
                )
                KaoriosRowDivider()
                KaoriosNavRow(
                    icon = Icons.AutoMirrored.Filled.ScreenShare,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_scrcpy_title),
                    subtitle = stringResource(R.string.settings_scrcpy_subtitle),
                    onClick = { showScrcpyDialog = true },
                )
                KaoriosRowDivider()
                KaoriosNavRow(
                    icon = Icons.AutoMirrored.Filled.Article,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_logs_title),
                    subtitle = stringResource(R.string.settings_logs_subtitle),
                    onClick = { showLogsDialog = true },
                )
                KaoriosRowDivider()
                KaoriosSwitchRow(
                    icon = Icons.Filled.Extension,
                    iconTint = iconTint,
                    title = stringResource(R.string.settings_plugins_webview_debug_title),
                    subtitle = stringResource(R.string.settings_plugins_webview_debug_desc),
                    checked = pluginWebViewDebug,
                    onCheckedChange = {
                        pluginWebViewDebug = it
                        prefs.edit().putBoolean("plugin_webview_debug", it).apply()
                    },
                )
            }
        }
    }

    // Dialogs
    if (showLayoutDialog) {
        AlertDialog(
            onDismissRequest = { showLayoutDialog = false },
            title = { Text(stringResource(R.string.settings_ui_layout_title)) },
            text = {
                Column {
                    UiLayoutMode.entries.forEach { mode ->
                        val selected = mode == layoutMode
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        prefs.edit().putString("ui_layout_mode", mode.name).apply()
                                        showLayoutDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(mode.labelRes),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLayoutDialog = false }) { Text(stringResource(R.string.btn_close)) }
            },
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.settings_theme_mode_header)) },
            text = {
                Column {
                    AppTheme.entries.forEach { mode ->
                        val selected = mode == themeMode
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        themeMode = mode
                                        prefs.edit().putString("theme_mode", mode.name).apply()
                                        showThemeDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(mode.labelRes),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(stringResource(R.string.btn_close)) }
            },
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(stringResource(R.string.settings_language_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    supportedLanguages.forEach { option ->
                        val selected = option.languageTag == currentTag
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val locales =
                                            if (option.languageTag == null) {
                                                LocaleListCompat.getEmptyLocaleList()
                                            } else {
                                                LocaleListCompat.forLanguageTags(option.languageTag)
                                            }
                                        AppCompatDelegate.setApplicationLocales(locales)
                                        showLanguageDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(option.nameRes),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(stringResource(R.string.btn_close)) }
            },
        )
    }

    if (showAdbDialog) {
        AlertDialog(
            onDismissRequest = { showAdbDialog = false },
            title = { Text(stringResource(R.string.settings_key_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KaoriosSimpleSwitch(
                        label = stringResource(R.string.settings_adb_detect_localhost_title),
                        checked = detectLocalhost,
                        onCheckedChange = {
                            detectLocalhost = it
                            prefs.edit().putBoolean("adb_detect_localhost", it).apply()
                            if (it) vm.triggerLocalAdbCheck()
                        },
                    )
                    KaoriosSimpleSwitch(
                        label = stringResource(R.string.settings_adb_autoconnect_localhost_title),
                        checked = autoConnectLocalhost,
                        enabled = detectLocalhost,
                        onCheckedChange = {
                            autoConnectLocalhost = it
                            prefs.edit().putBoolean("adb_autoconnect_localhost", it).apply()
                            if (it) vm.triggerLocalAdbCheck()
                        },
                    )
                    HorizontalDivider()
                    Text(
                        text = vm.keyFingerprint ?: stringResource(R.string.settings_no_key),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { filePickerLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_btn_load_custom_key), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = { exportKeyLauncher.launch("adbkey") }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_btn_export_key), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(
                        onClick = { showRegenDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(stringResource(R.string.btn_regenerate))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAdbDialog = false }) { Text(stringResource(R.string.btn_close)) }
            },
        )
    }

    if (showScrcpyDialog) {
        AlertDialog(
            onDismissRequest = { showScrcpyDialog = false },
            title = { Text(stringResource(R.string.tab_scrcpy)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KaoriosSimpleSwitch(
                        label = stringResource(R.string.settings_scrcpy_allow_custom_title),
                        checked = allowCustomValues,
                        onCheckedChange = {
                            allowCustomValues = it
                            prefs.edit().putBoolean("scrcpy_allow_custom_values", it).apply()
                        },
                    )
                    KaoriosSimpleSwitch(
                        label = stringResource(R.string.settings_scrcpy_auto_record_title),
                        checked = autoRecord,
                        onCheckedChange = {
                            autoRecord = it
                            prefs.edit().putBoolean("scrcpy_auto_record", it).apply()
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showScrcpyDialog = false }) { Text(stringResource(R.string.btn_close)) }
            },
        )
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text(stringResource(R.string.settings_logs_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    KaoriosSimpleSwitch(
                        label = stringResource(R.string.settings_enable_logging_title),
                        checked = loggingEnabled,
                        onCheckedChange = {
                            loggingEnabled = it
                            AppLogger.enabled = it
                            prefs.edit().putBoolean("app_logging_enabled", it).apply()
                        },
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportLogsLauncher.launch("redioxamine-logs.zip") }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.btn_export), maxLines = 1)
                        }
                        OutlinedButton(onClick = { showClearLogsDialog = true }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.btn_clear), maxLines = 1, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogsDialog = false }) { Text(stringResource(R.string.btn_close)) }
            },
        )
    }

    if (showRegenDialog) {
        AlertDialog(
            onDismissRequest = { showRegenDialog = false },
            title = { Text(stringResource(R.string.dialog_regen_key_title)) },
            text = { Text(stringResource(R.string.dialog_regen_key_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.regenerateKey()
                    showRegenDialog = false
                }) { Text(stringResource(R.string.btn_regenerate)) }
            },
            dismissButton = {
                TextButton(onClick = { showRegenDialog = false }) { Text(stringResource(R.string.btn_cancel)) }
            },
        )
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            title = { Text(stringResource(R.string.dialog_clear_logs_title)) },
            text = { Text(stringResource(R.string.dialog_clear_logs_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppLogger.clearPersistedLogs()
                        showClearLogsDialog = false
                        Toast.makeText(context, context.getString(R.string.msg_logs_cleared), Toast.LENGTH_SHORT).show()
                    },
                ) { Text(stringResource(R.string.btn_clear), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsDialog = false }) { Text(stringResource(R.string.btn_cancel)) }
            },
        )
    }

    if (showDonateDialog) {
        DonateDialog(onDismiss = { showDonateDialog = false })
    }

    updateDialogRelease?.let { release ->
        AlertDialog(
            onDismissRequest = { updateDialogRelease = null },
            title = { Text(stringResource(R.string.update_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.update_dialog_msg, release.versionName, BuildConfig.VERSION_NAME))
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
                    updateDialogRelease = null
                    openUrl(url)
                }) { Text(stringResource(R.string.update_btn_download)) }
            },
            dismissButton = {
                TextButton(onClick = { updateDialogRelease = null }) { Text(stringResource(R.string.btn_cancel)) }
            },
        )
    }
}

@Composable
private fun KaoriosSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun KaoriosRowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun KaoriosNavRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            painter = painterResource(R.drawable.ic_k_chev_r),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun KaoriosPainterRow(
    iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painter = painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            painter = painterResource(R.drawable.ic_k_chev_r),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun KaoriosPainterSwitchRow(
    iconRes: Int,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painter = painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun KaoriosSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun KaoriosSimpleSwitch(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}
