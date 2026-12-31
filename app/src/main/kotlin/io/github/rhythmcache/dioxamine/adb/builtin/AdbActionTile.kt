package io.github.rhythmcache.dioxamine.adb.builtin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.rhythmcache.dioxamine.R
import io.github.rhythmcache.dioxamine.core.LocalUiLayoutMode
import io.github.rhythmcache.dioxamine.core.UiLayoutMode
import io.github.rhythmcache.dioxamine.home.LocalFrostedGlassEnabled
import io.github.rhythmcache.dioxamine.home.kaoriosGlassCardBorder
import io.github.rhythmcache.dioxamine.home.kaoriosGlassCardColor

@Composable
fun AdbActionTile(
    title: String,
    description: String,
    icon: ImageVector,
    trailingIcon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val layoutMode = LocalUiLayoutMode.current
    val isKaorios = layoutMode != UiLayoutMode.CLASSIC
    val isStd = layoutMode == UiLayoutMode.KAORIOS_STANDARD
    val contentAlpha = if (enabled) 1f else 0.42f

    if (isKaorios) {
        val frosted = LocalFrostedGlassEnabled.current
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(if (isStd) 20.dp else 18.dp),
            color = kaoriosGlassCardColor(frosted),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = kaoriosGlassCardBorder(layoutMode, frosted),
            enabled = enabled,
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isStd) {
                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = contentAlpha)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.14f else 0.06f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isStd) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha)
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    )
                }

                Spacer(Modifier.width(8.dp))

                if (isStd) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = contentAlpha))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = contentAlpha), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_k_arrow_r),
                            contentDescription = stringResource(R.string.cd_open_details),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_k_chev_r),
                        contentDescription = stringResource(R.string.cd_open_details),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        return
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                modifier = Modifier.size(24.dp),
            )

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = trailingIcon,
                contentDescription = stringResource(R.string.cd_open_details),
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
