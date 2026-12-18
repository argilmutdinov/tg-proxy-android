package com.amurcanov.tgwsproxy.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.ProxyController
import com.amurcanov.tgwsproxy.ProxyService
import com.amurcanov.tgwsproxy.SettingsStore
import com.amurcanov.tgwsproxy.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ConnectionTab(settingsStore: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val running by ProxyService.isRunning.collectAsStateWithLifecycle()
    val ready by ProxyService.isVerifiedRunning.collectAsStateWithLifecycle()
    val activeEndpoint by ProxyService.activeEndpoint.collectAsStateWithLifecycle()
    val traffic by ProxyService.traffic.collectAsStateWithLifecycle()
    val settingsReady by settingsStore.isReady.collectAsStateWithLifecycle(initialValue = false)
    val portText by settingsStore.port.collectAsStateWithLifecycle(initialValue = "1443")
    val bindIp by settingsStore.bindIp.collectAsStateWithLifecycle(initialValue = "127.0.0.1")
    val pool by settingsStore.poolSize.collectAsStateWithLifecycle(initialValue = 4)
    val secret by settingsStore.secretKey.collectAsStateWithLifecycle(initialValue = "LOADING")
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.22f

    var requested by remember { mutableStateOf(false) }
    LaunchedEffect(running, ready) { if (running || ready) requested = false }
    LaunchedEffect(requested) {
        if (requested) {
            delay(10_000)
            requested = false
        }
    }

    val pending = requested || (running && !ready)
    val isActive = running || requested || ready
    val host = bindIp.trim().ifBlank { "127.0.0.1" }
    // Never expose or use an all-zero placeholder while settings are loading.
    val savedUrl = secret.takeIf { it.matches(Regex("[0-9a-fA-F]{32}")) }?.let {
        "https://t.me/proxy?server=$host&port=${portText.toIntOrNull() ?: 1443}&secret=dd$it"
    }
    val url = when {
        ready -> activeEndpoint?.proxyLink()
        pending -> null
        else -> savedUrl
    }
    val displayHost = activeEndpoint?.host ?: host
    val displayPort = activeEndpoint?.port?.toString() ?: portText
    val displayPool = activeEndpoint?.pool ?: pool
    val statusText = stringResource(when {
        ready -> R.string.pulse_ready
        pending -> R.string.status_connecting
        else -> R.string.pulse_stopped
    })
    val actionText = stringResource(if (isActive) R.string.pulse_stop else R.string.pulse_start)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val heroShape = RoundedCornerShape(34.dp)
        Column(
            Modifier.fillMaxWidth().clip(heroShape).background(
                Brush.linearGradient(
                    if (dark) listOf(Color(0xFF21475D), Color(0xFF33365E), Color(0xFF253651))
                    else listOf(Color(0xFFADE9F8), Color(0xFFC9C6F8), Color(0xFFCADAFB))
                )
            ).border(BorderStroke(1.dp, if (dark) Color.White.copy(alpha = .14f) else Color.White.copy(alpha = .85f)), heroShape)
                .padding(horizontal = 20.dp, vertical = 19.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CatConnectionControl(
                ready = ready,
                pending = pending,
                enabled = settingsReady,
                actionText = actionText,
                statusText = statusText,
                onClick = {
                    if (isActive) {
                        requested = false
                        ProxyController.stop(context)
                    } else {
                        requested = true
                        scope.launch {
                            try {
                                if (!ProxyController.startFromSavedSettings(context, showInvalidPortToast = true)) requested = false
                            } catch (_: Exception) {
                                requested = false
                                Toast.makeText(context, R.string.pulse_start_failed, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Text(statusText, color = colors.onBackground, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(3.dp))
            Text(
                stringResource(if (isActive) R.string.pulse_cat_tap_stop else R.string.pulse_cat_tap_start),
                color = if (settingsReady) colors.primary else colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.pulse_active), if (ready) traffic.active.toString() else "—", Modifier.weight(1f))
            StatTile(stringResource(R.string.pulse_downloaded), if (ready) traffic.down else "—", Modifier.weight(1f))
            StatTile(stringResource(R.string.pulse_uploaded), if (ready) traffic.up else "—", Modifier.weight(1f))
        }
        AppSectionCard(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Send, null, modifier = Modifier.size(20.dp), tint = colors.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.pulse_telegram), color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(stringResource(R.string.pulse_telegram_detail), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { url?.let { applyToTelegramPackages(context, it) } },
                    enabled = ready && url != null,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
                ) { Text(stringResource(R.string.apply_in_telegram), textAlign = TextAlign.Center) }
                OutlinedIconButton(
                    onClick = {
                        url?.let {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("TG Proxy", it))
                            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = url != null,
                    modifier = Modifier.size(48.dp),
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = if (url != null) .5f else .20f)),
                    colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = colors.primary, disabledContentColor = colors.onSurface.copy(alpha = .38f))
                ) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.copy)) }
            }
            Text("$displayHost:$displayPort  ·  " + stringResource(R.string.pool_short, displayPool),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(3.dp))
    }
}

@Composable
private fun CatConnectionControl(
    ready: Boolean,
    pending: Boolean,
    enabled: Boolean,
    actionText: String,
    statusText: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.22f
    // Keep the control stationary: only the state colors fade in and out.
    val transition = tween<Color>(durationMillis = 180)
    val topColor by animateColorAsState(
        when {
            ready && dark -> lerp(colors.background, colors.primaryContainer, .45f)
            ready -> colors.primary
            else -> colors.surface.copy(alpha = .88f)
        },
        animationSpec = transition,
        label = "cat_circle_top"
    )
    val bottomColor by animateColorAsState(
        when {
            ready && dark -> lerp(colors.surface, colors.primaryContainer, .50f)
            ready -> lerp(colors.primary, colors.tertiary, .25f)
            else -> colors.primaryContainer
        },
        animationSpec = transition,
        label = "cat_circle_bottom"
    )
    val catColor by animateColorAsState(
        when {
            ready && dark -> lerp(colors.primary, Color.White, .70f)
            ready -> colors.onPrimary
            else -> colors.onPrimaryContainer.copy(alpha = if (enabled) .85f else .40f)
        },
        animationSpec = transition,
        label = "cat_tint"
    )
    val ringColor by animateColorAsState(
        when {
            ready && dark -> colors.primary.copy(alpha = .78f)
            ready -> colors.primary
            pending -> colors.primary.copy(alpha = .50f)
            else -> colors.outline.copy(alpha = .45f)
        },
        animationSpec = transition,
        label = "cat_ring"
    )

    Box(
        modifier = Modifier
            .size(160.dp)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = .20f))
            .border(2.dp, ringColor, CircleShape)
            .semantics {
                contentDescription = actionText
                stateDescription = statusText
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = actionText,
                interactionSource = null,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(142.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(topColor, bottomColor)))
                .border(1.dp, colors.surface.copy(alpha = .55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_connection_cat),
                contentDescription = null,
                tint = catColor,
                modifier = Modifier.size(104.dp)
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(21.dp),
        color = colors.surface, contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = .20f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(value, color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

private val telegramPackages = listOf(
    "org.telegram.messenger",
    "com.radolyn.ayugram",
    "com.exteragram.messenger",
    "org.telegram.plus",
    "ir.ilmili.telegraph",
    "org.telegram.BifToGram",
    "tw.nekomimi.nekogram",
    "xyz.nextalone.nagram",
    "uz.unnarsx.cherrygram",
    "org.telegram.mdgram",
    "org.forkclient.messenger.beta",
    "app.nicegram",
    "top.qwq2333.nullgram",
    "com.iMe.android",
    "ru.dahl.messenger",
    "com.scriptsaz.litegram",
    "org.thunderdog.challegram"
)

private fun applyToTelegramPackages(context: Context, url: String) {
    val pm = context.packageManager
    val availablePackages = telegramPackages.filter {
        try {
            pm.getPackageInfo(it, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    if (availablePackages.isEmpty()) {
        Toast.makeText(context, R.string.telegram_not_found, Toast.LENGTH_SHORT).show()
        return
    }

    val targetedIntents = availablePackages.map { pkg ->
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage(pkg)
        }
    }

    if (targetedIntents.size == 1) {
        val intent = targetedIntents.first().apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, R.string.pulse_client_failed, Toast.LENGTH_SHORT).show()
        }
    } else {
        val chooserIntent = Intent.createChooser(targetedIntents.first(), context.getString(R.string.pulse_choose_client))
        chooserIntent.putExtra(Intent.EXTRA_INITIAL_INTENTS, targetedIntents.drop(1).toTypedArray())
        chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(chooserIntent)
        } catch (e: Exception) {
            Toast.makeText(context, R.string.pulse_client_failed, Toast.LENGTH_SHORT).show()
        }
    }
}
