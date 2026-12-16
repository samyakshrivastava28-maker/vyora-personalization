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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.prismstudio.personalization.core.designsystem.LiquidGlassCard
import com.prismstudio.personalization.core.designsystem.StudioSpacing
import com.prismstudio.personalization.core.model.LiquidGlassLook

fun requiredRuntimePermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
        add(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        add(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
}.toTypedArray()

fun hasAllRuntimePermissions(context: Context): Boolean =
    requiredRuntimePermissions().all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

@Composable
fun PermissionsBannerCard(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var allGranted by remember { mutableStateOf(hasAllRuntimePermissions(context)) }
    var promptedOnce by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        allGranted = results.values.all { it } || hasAllRuntimePermissions(context)
    }

    LaunchedEffect(allGranted, promptedOnce) {
        if (!allGranted && !promptedOnce) {
            promptedOnce = true
            launcher.launch(requiredRuntimePermissions())
        }
    }

    if (!allGranted) {
        LiquidGlassCard(
            modifier = modifier.fillMaxWidth(),
            look = LiquidGlassLook.FROST,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                Text("Permissions Required", style = MaterialTheme.typography.titleMedium)
                Text(
                    "VYORA needs Photos/Media access (for Wallpaper & Depth Studio), Notifications (for render alerts), and Approximate Location (for Weather widgets). Wallpaper apply permission is already granted.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(StudioSpacing.sm)) {
                    Button(onClick = { launcher.launch(requiredRuntimePermissions()) }) {
                        Text("Grant Permissions")
                    }
                    OutlinedButton(onClick = { allGranted = true }) {
                        Text("Later")
                    }
                }
            }
        }
    }
}
