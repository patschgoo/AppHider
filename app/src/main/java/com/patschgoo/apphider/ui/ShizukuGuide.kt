@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.patschgoo.apphider.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.patschgoo.apphider.shizuku.ShizukuManager
import com.patschgoo.apphider.shizuku.ShizukuStatus

/** Explains what to do when Shizuku is not ready. Shown at the top of the app list. */
@Composable
fun ShizukuStatusCard(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, Modifier.size(20.dp))
                Text(
                    text = title(status),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            when (status) {
                ShizukuStatus.NOT_INSTALLED -> {
                    Text(
                        "AppHider needs the free Shizuku app to hide apps without root. " +
                            "Install it, then come back here."
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { openShizukuStore(context) }) { Text("Get Shizuku") }
                        OutlinedButton(onClick = onCheckAgain) { Text("Check again") }
                    }
                }

                ShizukuStatus.NOT_RUNNING -> {
                    Text(
                        "Shizuku stops every time the phone restarts. Start it again, " +
                            "and this screen updates by itself when you come back."
                    )
                    Steps(
                        "Connect to any Wi-Fi network (it doesn't need internet).",
                        "Open Shizuku.",
                        "Under \"Start via Wireless debugging\", tap Start.",
                        "Come back to AppHider.",
                    )
                    Text(
                        "Your hidden apps stay hidden after a restart. You only need " +
                            "Shizuku running to hide or restore apps.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    FirstTimeSetup()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { openShizuku(context) }) { Text("Open Shizuku") }
                        OutlinedButton(onClick = { openDeveloperOptions(context) }) {
                            Text("Developer options")
                        }
                        TextButton(onClick = onCheckAgain) { Text("Check again") }
                    }
                }

                ShizukuStatus.OUTDATED -> {
                    Text("Your Shizuku version is too old. Update Shizuku, start it, and come back.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { openShizukuStore(context) }) { Text("Update Shizuku") }
                        OutlinedButton(onClick = onCheckAgain) { Text("Check again") }
                    }
                }

                ShizukuStatus.PERMISSION_NEEDED -> {
                    Text("Shizuku is running. Allow AppHider to use it so it can hide apps.")
                    Button(onClick = onRequestPermission) { Text("Allow AppHider") }
                }

                ShizukuStatus.PERMISSION_DENIED -> {
                    Text(
                        "AppHider was denied access to Shizuku. Open Shizuku, go to " +
                            "\"Authorized applications\", and turn AppHider on."
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { openShizuku(context) }) { Text("Open Shizuku") }
                        OutlinedButton(onClick = onRequestPermission) { Text("Ask again") }
                        TextButton(onClick = onCheckAgain) { Text("Check again") }
                    }
                }

                ShizukuStatus.READY -> Unit
            }
        }
    }
}

@Composable
private fun FirstTimeSetup() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) {
        Text(if (expanded) "Hide first-time setup" else "First time? Show setup steps")
    }
    if (expanded) {
        Steps(
            "Turn on Developer options: Settings > About phone > tap \"Build number\" 7 times.",
            "In Developer options, turn on \"Wireless debugging\".",
            "Open Shizuku and tap \"Pairing\" under \"Start via Wireless debugging\". " +
                "Shizuku shows a notification.",
            "Back in Wireless debugging, tap \"Pair device with pairing code\".",
            "Type the 6-digit code into Shizuku's notification and send it.",
            "Open Shizuku again and tap Start. Pairing is only needed once.",
        )
    }
}

@Composable
private fun Steps(vararg steps: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        steps.forEachIndexed { index, step ->
            Row {
                Text("${index + 1}.", Modifier.padding(end = 8.dp), fontWeight = FontWeight.SemiBold)
                Text(step)
            }
        }
    }
}

private fun title(status: ShizukuStatus) = when (status) {
    ShizukuStatus.NOT_INSTALLED -> "Shizuku is not installed"
    ShizukuStatus.NOT_RUNNING -> "Shizuku is not running"
    ShizukuStatus.OUTDATED -> "Shizuku needs an update"
    ShizukuStatus.PERMISSION_NEEDED -> "Allow access to Shizuku"
    ShizukuStatus.PERMISSION_DENIED -> "Access to Shizuku was denied"
    ShizukuStatus.READY -> "Shizuku is ready"
}

private fun openShizuku(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE)
    if (intent != null) context.startActivity(intent) else openShizukuStore(context)
}

private fun openShizukuStore(context: Context) {
    val pkg = ShizukuManager.SHIZUKU_PACKAGE
    val attempts = listOf(
        "market://details?id=$pkg",
        "https://play.google.com/store/apps/details?id=$pkg",
        "https://github.com/RikkaApps/Shizuku/releases",
    )
    for (uri in attempts) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next option.
        }
    }
}

private fun openDeveloperOptions(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
