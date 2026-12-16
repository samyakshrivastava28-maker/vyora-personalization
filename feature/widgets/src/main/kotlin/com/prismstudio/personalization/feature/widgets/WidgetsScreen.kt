package com.prismstudio.personalization.feature.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.designsystem.liquidGlassLensOverlay
import com.prismstudio.personalization.core.model.LiquidGlassLook
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WidgetsScreen(
    clockProviderClassName: String = "com.prismstudio.personalization.widget.VyoraGlassClockWidgetProvider",
    batteryProviderClassName: String = "com.prismstudio.personalization.widget.VyoraBatteryStatusWidgetProvider",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var pinStatus by remember { mutableStateOf<String?>(null) }
    val timeStr = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val dateStr = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()).uppercase(Locale.getDefault()) }

    fun pinWidget(className: String, label: String) {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context.packageName, className)
        if (manager.isRequestPinAppWidgetSupported) {
            val requested = manager.requestPinAppWidget(provider, null, null)
            pinStatus = if (requested) {
                "Home-screen prompt opened—tap Add to place $label."
            } else {
                "Long-press Home screen → Widgets → VYORA."
            }
        } else {
            pinStatus = "Long-press Home screen → Widgets → VYORA."
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(StudioSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.xs)) {
                Text("Glass Widgets", style = MaterialTheme.typography.displaySmall)
                Text(
                    "iOS-style frosted & prism glass panels—no KWGT required.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                pinStatus?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = StudioColors.SolarGold)
                }
            }
        }

        // 1. 4x2 Liquid Glass Clock Widget
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.FROST,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF04060B), Color(0xFF102A3F), Color(0xFF281242)),
                                ),
                            )
                            .liquidGlassLensOverlay(look = LiquidGlassLook.CRYSTAL, lensScale = 0.65f)
                            .padding(16.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xCC0D1422))
                                .border(
                                    1.5.dp,
                                    Brush.linearGradient(listOf(StudioColors.CyanPrism, Color.White.copy(alpha = 0.6f), StudioColors.SolarGold)),
                                    RoundedCornerShape(18.dp),
                                )
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            Text(timeStr, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(dateStr, fontSize = 12.sp, color = StudioColors.CyanPrism)
                            Text("VYORA • S WEB HUB", fontSize = 10.sp, color = StudioColors.TextSecondary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Liquid Glass Clock (4×2)", style = MaterialTheme.typography.titleMedium)
                            Text("Live TextClock • Zero polling", style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                            onClick = { pinWidget(clockProviderClassName, "Liquid Glass Clock") },
                        ) { Text("Add", color = Color.Black) }
                    }
                }
            }
        }

        // 2. 2x2 Liquid Glass Battery Ring Widget
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                look = LiquidGlassLook.PRISM,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF05070B), Color(0xFF1A1625), Color(0xFF0B2735)),
                                ),
                            )
                            .padding(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color(0xCC111624))
                                .border(
                                    2.dp,
                                    Brush.linearGradient(listOf(StudioColors.SolarGold, StudioColors.CyanPrism)),
                                    RoundedCornerShape(26.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .border(
                                        4.dp,
                                        Brush.sweepGradient(listOf(StudioColors.SolarGold, StudioColors.CyanPrism, StudioColors.SolarGold)),
                                        CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("100%", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text("S24", fontSize = 10.sp, color = StudioColors.SolarGold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Glass Battery Ring (2×2)", style = MaterialTheme.typography.titleMedium)
                            Text("Live battery % & charging state", style = MaterialTheme.typography.bodyMedium)
                        }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SolarGold, contentColor = Color.Black),
                            onClick = { pinWidget(batteryProviderClassName, "Glass Battery Ring") },
                        ) { Text("Add", color = Color.Black) }
                    }
                }
            }
        }
    }
}
