package com.amurcanov.tgwsproxy.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.BuildConfig
import com.amurcanov.tgwsproxy.LogManager
import com.amurcanov.tgwsproxy.ProxyService
import com.amurcanov.tgwsproxy.R
import com.amurcanov.tgwsproxy.SettingsStore

@Composable
fun InfoTab(settingsStore: SettingsStore) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val port by settingsStore.port.collectAsStateWithLifecycle(initialValue = "1443")
    val cf by settingsStore.cfproxyEnabled.collectAsStateWithLifecycle(initialValue = true)
    val pool by settingsStore.poolSize.collectAsStateWithLifecycle(initialValue = 4)
    val logs by LogManager.logs.collectAsStateWithLifecycle()
    val ready by ProxyService.isVerifiedRunning.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppSectionCard {
            Text("TG Proxy ${BuildConfig.VERSION_NAME}", color = colors.onSurface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        AppSectionCard {
            Text(stringResource(R.string.pulse_diagnostics), color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.pulse_diagnostics_detail), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            FilledTonalButton(onClick = {
                val report = buildString {
                    appendLine("TG Proxy ${BuildConfig.VERSION_NAME}")
                    appendLine("Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT}")
                    appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
                    appendLine("Local ready: $ready; CF: $cf; port: $port; pool: $pool")
                    appendLine("Recent warnings and errors:")
                    logs.filter { it.priority >= 5 }.takeLast(15).forEach {
                        // Never copy raw 32-hex secrets into diagnostic reports.
                        appendLine(it.message.replace(Regex("(?i)[0-9a-f]{32,}"), "[redacted]"))
                    }
                }
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("TG Proxy diagnostics", report))
                Toast.makeText(context, R.string.report_copied, Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)) { Text(stringResource(R.string.build_report)) }
        }
        AppSectionCard {
            Text(stringResource(R.string.pulse_credits), color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.pulse_license_detail), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { openUrlInBrowser(context, "https://github.com/amurcanov/tg-ws-proxy-android") }) {
                Text("amurcanov / tg-ws-proxy-android", Modifier.weight(1f))
                Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(18.dp))
            }
            TextButton(onClick = { openUrlInBrowser(context, "https://github.com/Flowseal/tg-ws-proxy") }) {
                Text("Flowseal / tg-ws-proxy", Modifier.weight(1f))
                Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(18.dp))
            }
        }
    }
}