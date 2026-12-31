package io.github.rhythmcache.dioxamine.flash

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.rhythmcache.dioxamine.R
import io.github.rhythmcache.dioxamine.core.FormatUtils
import io.github.rhythmcache.dioxamine.core.GoldenRatio
import io.github.rhythmcache.dioxamine.core.LocalDarkTheme
import io.github.rhythmcache.dioxamine.fastboot.FastbootViewModel
import io.github.rhythmcache.dioxamine.fastboot.LogLevel

@Composable
fun FlashScriptScreen(
    fastbootVm: FastbootViewModel,
    flashVm: FlashScriptViewModel,
) {
    val context = LocalContext.current
    var showFlashConfirmDialog by remember { mutableStateOf(false) }
    var hostBatteryPercent by remember { mutableIntStateOf(-1) }
    val unsupportedSteps = flashVm.parsedSteps.filterIsInstance<FlashStep.Unsupported>()
    val locksBootloader = FlashScriptParser.containsBootloaderLock(flashVm.parsedSteps)

    if (showFlashConfirmDialog) {
        val isLowBattery = hostBatteryPercent in 0..29
        val batteryLabel = if (hostBatteryPercent >= 0) "$hostBatteryPercent%" else "Unknown"
        AlertDialog(
            onDismissRequest = { showFlashConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (isLowBattery || locksBootloader) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = if (isLowBattery) {
                        stringResource(R.string.flash_low_battery_title, hostBatteryPercent)
                    } else {
                        stringResource(R.string.flash_confirm_title)
                    },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceSm)) {
                    if (isLowBattery) {
                        Text(
                            text = stringResource(R.string.flash_low_battery_msg, hostBatteryPercent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                R.string.flash_confirm_msg,
                                flashVm.selectedScript?.displayName ?: "script.sh",
                                flashVm.parsedSteps.size,
                                batteryLabel,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (locksBootloader) {
                        Text(
                            text = stringResource(R.string.flash_lock_warning_msg),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        text = stringResource(R.string.flash_risk_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFlashConfirmDialog = false
                        flashVm.startFlashing(context, fastbootVm)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.flash_proceed_at_risk),
                        color = if (isLowBattery || locksBootloader) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                Button(onClick = { showFlashConfirmDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }

    val openConfirmDialog = {
        hostBatteryPercent = readHostBatteryPercent(context)
        showFlashConfirmDialog = true
    }
    val listState = rememberLazyListState()

    val folderPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                flashVm.onFolderSelected(context, uri)
            }
        }

    LaunchedEffect(flashVm.logs.size) {
        if (flashVm.logs.isNotEmpty()) {
            listState.animateScrollToItem(flashVm.logs.lastIndex)
        }
    }

    val isDark = LocalDarkTheme.current
    val cardShape = RoundedCornerShape(GoldenRatio.RadiusLg)
    val glassContainer = MaterialTheme.colorScheme.surfaceContainerHigh
    val glassBorder =
        BorderStroke(
            1.dp,
            if (isDark) {
                Color(0xFFFFB4D2).copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            },
        )

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceSm),
    ) {
        val isTablet = maxWidth >= GoldenRatio.TabletBreakpoint

        if (isTablet) {
            // Golden-ratio two-pane split for tablets / landscape: 1 : 1.618 (38.2% controls, 61.8% log console)
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
            ) {
                Column(
                    modifier =
                        Modifier
                            .weight(GoldenRatio.PHI_MINOR)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
                ) {
                    FlashDeviceCard(fastbootVm, cardShape, glassContainer, glassBorder)
                    FlashControlsCard(
                        fastbootVm = fastbootVm,
                        flashVm = flashVm,
                        cardShape = cardShape,
                        containerColor = glassContainer,
                        border = glassBorder,
                        unsupportedSteps = unsupportedSteps,
                        locksBootloader = locksBootloader,
                        onPickFolder = { folderPicker.launch(null) },
                        onRequestStart = openConfirmDialog,
                    )
                }
                FlashLogConsoleCard(
                    flashVm = flashVm,
                    listState = listState,
                    cardShape = cardShape,
                    border = glassBorder,
                    modifier =
                        Modifier
                            .weight(GoldenRatio.PHI_MAJOR)
                            .fillMaxHeight(),
                )
            }
        } else {
            // Harmonious single-column layout for standard & tall phones
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
            ) {
                FlashDeviceCard(fastbootVm, cardShape, glassContainer, glassBorder)
                FlashControlsCard(
                    fastbootVm = fastbootVm,
                    flashVm = flashVm,
                    cardShape = cardShape,
                    containerColor = glassContainer,
                    border = glassBorder,
                    unsupportedSteps = unsupportedSteps,
                    locksBootloader = locksBootloader,
                    onPickFolder = { folderPicker.launch(null) },
                    onRequestStart = openConfirmDialog,
                )
                FlashLogConsoleCard(
                    flashVm = flashVm,
                    listState = listState,
                    cardShape = cardShape,
                    border = glassBorder,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FlashDeviceCard(
    fastbootVm: FastbootViewModel,
    cardShape: Shape,
    containerColor: Color,
    border: BorderStroke,
) {
    val connectedLabel =
        fastbootVm.connectedDeviceId?.let { id ->
            fastbootVm.devices[id]?.label ?: id
        }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = containerColor,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd + 3.dp, vertical = GoldenRatio.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (fastbootVm.isConnected) Icons.Filled.Bolt else Icons.Filled.Usb,
                contentDescription = null,
                tint =
                    if (fastbootVm.isConnected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.size(21.dp),
            )
            Spacer(Modifier.width(GoldenRatio.SpaceMd))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.flash_tab_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text =
                        if (connectedLabel != null) {
                            stringResource(R.string.flash_connected_device, connectedLabel)
                        } else {
                            stringResource(R.string.flash_no_device)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FlashControlsCard(
    fastbootVm: FastbootViewModel,
    flashVm: FlashScriptViewModel,
    cardShape: Shape,
    containerColor: Color,
    border: BorderStroke,
    unsupportedSteps: List<FlashStep.Unsupported>,
    locksBootloader: Boolean,
    onPickFolder: () -> Unit,
    onRequestStart: () -> Unit,
) {
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = containerColor,
        border = border,
    ) {
        Column(
            modifier = Modifier.padding(GoldenRatio.SpaceMd + 3.dp),
            verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceSm + 2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = flashVm.folderName ?: stringResource(R.string.flash_select_folder),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (flashVm.folderName == null) {
                        Text(
                            text = stringResource(R.string.flash_no_folder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (flashVm.selectedScript != null) {
                        Text(
                            text = stringResource(R.string.flash_steps_summary, flashVm.parsedSteps.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (flashVm.scripts.isEmpty()) {
                        Text(
                            text = stringResource(R.string.flash_no_scripts),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.width(GoldenRatio.SpaceSm))
                OutlinedButton(
                    onClick = onPickFolder,
                    enabled = !flashVm.isRunning,
                    shape = RoundedCornerShape(GoldenRatio.RadiusMd),
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(GoldenRatio.SpaceXs))
                    Text(
                        text =
                            stringResource(
                                if (flashVm.folderName == null) R.string.flash_btn_browse else R.string.flash_change_folder,
                            ),
                        maxLines = 1,
                    )
                }
            }

            if (flashVm.scripts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.flash_select_script),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceSm),
                ) {
                    flashVm.scripts.forEach { entry ->
                        FilterChip(
                            selected = flashVm.selectedScript?.uri == entry.uri,
                            onClick = { flashVm.selectScript(context, entry) },
                            enabled = !flashVm.isRunning,
                            label = { Text(entry.displayName) },
                            leadingIcon = {
                                Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            shape = RoundedCornerShape(GoldenRatio.RadiusMd),
                        )
                    }
                }
            }

            if (flashVm.missingImages.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(GoldenRatio.RadiusMd),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(GoldenRatio.SpaceSm))
                        Text(
                            text =
                                stringResource(
                                    R.string.flash_missing_files_warning,
                                    flashVm.missingImages.joinToString(", "),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            if (unsupportedSteps.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(GoldenRatio.RadiusMd),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Error,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(GoldenRatio.SpaceSm))
                        Text(
                            text =
                                stringResource(
                                    R.string.flash_unsupported_warning,
                                    unsupportedSteps.size,
                                    unsupportedSteps.first().lineNumber,
                                    unsupportedSteps.first().reason,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            if (locksBootloader) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(GoldenRatio.RadiusMd),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(GoldenRatio.SpaceSm))
                        Text(
                            text = stringResource(R.string.flash_lock_warning_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            val canStart =
                !flashVm.isRunning &&
                    fastbootVm.isConnected &&
                    flashVm.selectedScript != null &&
                    flashVm.parsedSteps.isNotEmpty() &&
                    flashVm.missingImages.isEmpty() &&
                    unsupportedSteps.isEmpty()

            if (flashVm.isRunning) {
                Button(
                    onClick = { flashVm.stopFlashing() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(GoldenRatio.RadiusLg),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null)
                    Spacer(Modifier.width(GoldenRatio.SpaceSm))
                    Text(stringResource(R.string.flash_btn_stop), fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = onRequestStart,
                    enabled = canStart,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(GoldenRatio.RadiusLg),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(GoldenRatio.SpaceSm))
                    Text(stringResource(R.string.flash_btn_start), fontWeight = FontWeight.SemiBold)
                }
            }

            if (flashVm.runStatus != FlashRunStatus.IDLE && flashVm.parsedSteps.isNotEmpty()) {
                val total = flashVm.parsedSteps.size
                val done = flashVm.currentStepIndex.coerceIn(0, total)
                val overallFraction = if (total > 0) done.toFloat() / total.toFloat() else 0f
                val statusText =
                    when (flashVm.runStatus) {
                        FlashRunStatus.IDLE -> stringResource(R.string.flash_status_idle)
                        FlashRunStatus.RUNNING ->
                            flashVm.currentStepLabel ?: stringResource(R.string.flash_status_running)
                        FlashRunStatus.COMPLETED -> stringResource(R.string.flash_status_completed)
                        FlashRunStatus.FAILED -> stringResource(R.string.flash_status_failed)
                        FlashRunStatus.CANCELLED -> stringResource(R.string.flash_status_cancelled)
                    }

                Column(verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceXs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            when (flashVm.runStatus) {
                                FlashRunStatus.COMPLETED ->
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                FlashRunStatus.FAILED ->
                                    Icon(
                                        Icons.Filled.Error,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                else -> Unit
                            }
                            if (flashVm.runStatus == FlashRunStatus.COMPLETED || flashVm.runStatus == FlashRunStatus.FAILED) {
                                Spacer(Modifier.width(GoldenRatio.SpaceXs))
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(R.string.flash_step_progress, done, total),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { overallFraction },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(GoldenRatio.SpaceXs)
                                .clip(RoundedCornerShape(3.dp)),
                    )
                    val bp = flashVm.currentByteProgress
                    if (flashVm.isRunning && bp != null && bp.total > 0L) {
                        val byteFraction = (bp.current.toFloat() / bp.total.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { byteFraction },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                        Text(
                            text = "${FormatUtils.formatFileSize(bp.current)} / ${FormatUtils.formatFileSize(bp.total)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashLogConsoleCard(
    flashVm: FlashScriptViewModel,
    listState: androidx.compose.foundation.lazy.LazyListState,
    cardShape: Shape,
    border: BorderStroke,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = border,
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = GoldenRatio.SpaceMd, vertical = GoldenRatio.SpaceSm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.flash_logs_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                    onClick = { flashVm.clearLogs() },
                    enabled = flashVm.logs.isNotEmpty(),
                ) {
                    Icon(
                        Icons.Filled.DeleteSweep,
                        contentDescription = stringResource(R.string.flash_btn_clear_logs),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (flashVm.logs.isEmpty()) {
                Text(
                    text = stringResource(R.string.flash_logs_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = GoldenRatio.SpaceSm),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(flashVm.logs) { entry ->
                        val color =
                            when (entry.level) {
                                LogLevel.ERROR -> MaterialTheme.colorScheme.error
                                LogLevel.RESULT -> MaterialTheme.colorScheme.primary
                                LogLevel.COMMAND -> MaterialTheme.colorScheme.tertiary
                                LogLevel.SYSTEM -> MaterialTheme.colorScheme.secondary
                                LogLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        Text(
                            text = "[${entry.formattedTime()}] ${entry.text}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = color,
                        )
                    }
                }
            }
        }
    }
}

private fun readHostBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val prop = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    if (prop in 0..100) return prop
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    return if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else -1
}
