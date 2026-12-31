package io.github.rhythmcache.dioxamine.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.rhythmcache.dioxamine.BuildConfig
import io.github.rhythmcache.dioxamine.R
import io.github.rhythmcache.dioxamine.core.GoldenRatio

private enum class DonateMethod { UPI, PAYPAL }

@Composable
fun DonateDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var method by remember { mutableStateOf(DonateMethod.UPI) }

    val activeGradient = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.tertiary,
        ),
    )

    fun copyText(label: String, value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, context.getString(R.string.donate_copied, value), Toast.LENGTH_SHORT).show()
    }

    fun launchPayment(uriString: String, fallbackMsg: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, fallbackMsg, Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(GoldenRatio.RadiusLg + 5.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        ) {
            Column(
                modifier = Modifier.padding(GoldenRatio.SpaceLg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceMd),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.donate_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.donate_dialog_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                // Segmented toggle: UPI (India) vs PayPal
                Surface(
                    shape = RoundedCornerShape(GoldenRatio.RadiusLg),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DonateMethod.entries.forEach { option ->
                            val selected = method == option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(GoldenRatio.RadiusMd + 3.dp))
                                    .then(
                                        if (selected) {
                                            Modifier.background(activeGradient)
                                        } else {
                                            Modifier.background(Color.Transparent)
                                        },
                                    )
                                    .clickable { method = option }
                                    .padding(vertical = GoldenRatio.SpaceSm),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(
                                        if (option == DonateMethod.UPI) R.string.donate_tab_upi else R.string.donate_tab_paypal,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // White QR card (always pure white background so every camera/scanner reads it instantly)
                Surface(
                    shape = RoundedCornerShape(GoldenRatio.RadiusLg),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(GoldenRatio.SpaceMd),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceSm),
                    ) {
                        Image(
                            painter = painterResource(
                                if (method == DonateMethod.UPI) R.drawable.qr_donate_upi else R.drawable.qr_donate_paypal,
                            ),
                            contentDescription = if (method == DonateMethod.UPI) "UPI QR Code" else "PayPal QR Code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(GoldenRatio.RadiusMd)),
                        )
                        Text(
                            text = if (method == DonateMethod.UPI) "PRITAM BHAKTA" else "Pritam Bhakta",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F0D15),
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFFBEBF0),
                        ) {
                            Text(
                                text = if (method == DonateMethod.UPI) BuildConfig.UPI_ID else "paypal.com/.../YCW967UA3VUB4",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = Color(0xFF4A0420),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GoldenRatio.SpaceSm),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (method == DonateMethod.UPI) {
                                copyText("UPI ID", BuildConfig.UPI_ID)
                            } else {
                                copyText("PayPal Link", BuildConfig.DONATE_URL)
                            }
                        },
                        shape = RoundedCornerShape(GoldenRatio.RadiusMd + 3.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(
                                if (method == DonateMethod.UPI) R.string.donate_copy_upi else R.string.donate_copy_paypal,
                            ),
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = {
                            if (method == DonateMethod.UPI) {
                                launchPayment(BuildConfig.UPI_URI, context.getString(R.string.donate_no_upi_app))
                            } else {
                                launchPayment(BuildConfig.DONATE_URL, context.getString(R.string.donate_open_failed))
                            }
                        },
                        shape = RoundedCornerShape(GoldenRatio.RadiusMd + 3.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(
                                if (method == DonateMethod.UPI) R.string.donate_open_upi else R.string.donate_open_paypal,
                            ),
                            maxLines = 1,
                        )
                    }
                }

                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.btn_close))
                }
            }
        }
    }
}
