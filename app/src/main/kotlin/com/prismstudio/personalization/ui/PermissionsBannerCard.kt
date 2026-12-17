package com.prismstudio.personalization.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.model.LiquidGlassLook

/**
 * Only requests runtime notification permission when explicitly triggered by the user.
 * Photos use Android's scoped Photo Picker (no broad media permission needed), and
 * Weather uses manual city search (no location permission needed).
 */
fun requiredRuntimePermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}.toTypedArray()

fun hasAllRuntimePermissions(context: Context): Boolean =
    requiredRuntimePermissions().all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

@Composable
fun ContextualNotificationPromptCard(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasAllRuntimePermissions(context)) }
    var dismissed by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        granted = results.values.all { it } || hasAllRuntimePermissions(context)
    }

    if (!granted && !dismissed && requiredRuntimePermissions().isNotEmpty()) {
        LiquidGlassCard(
            modifier = modifier.fillMaxWidth(),
            look = LiquidGlassLook.FROST,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                Text("Render & Update Alerts", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Enable notifications only if you want alerts when exports or widget updates finish.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Button(onClick = { launcher.launch(requiredRuntimePermissions()) }) {
                        Text("Enable Alerts")
                    }
                    OutlinedButton(onClick = { dismissed = true }) {
                        Text("Not Now")
                    }
                }
            }
        }
    }
}
