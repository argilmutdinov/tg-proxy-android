package com.amurcanov.tgwsproxy

import android.Manifest
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import com.amurcanov.tgwsproxy.ui.AppSectionCard
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.ui.ConnectionTab
import com.amurcanov.tgwsproxy.ui.InfoTab
import com.amurcanov.tgwsproxy.ui.LogsTab
import com.amurcanov.tgwsproxy.ui.SettingsTab
import com.amurcanov.tgwsproxy.ui.TgWsProxyTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.BUFFERED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("lang_prefs", Context.MODE_PRIVATE)
        val locale = Locale(prefs.getString("app_language", "ru") ?: "ru")
        Locale.setDefault(locale)
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val context = LocalContext.current
            val store = remember { SettingsStore(context) }
            val themeMode by store.themeMode.collectAsStateWithLifecycle(initialValue = "system")
            LaunchedEffect(store) { store.migrateLegacyDefaults() }
            TgWsProxyTheme(themeMode = themeMode, dynamicColor = false) {
                MainContent(store, themeMode)
            }
        }
    }
}

@Composable
fun MainContent(settingsStore: SettingsStore, themeMode: String = "system") {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var themeDialog by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.22f

    DisposableEffect(Unit) {
        LogManager.startListening()
        onDispose { LogManager.stopListening() }
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                if (dark) listOf(Color(0xFF101D32), Color(0xFF151B33), Color(0xFF17233A))
                else listOf(Color(0xFFD8E9FC), Color(0xFFE7EEFC), Color(0xFFD5E5FA))
            )
        )
    ) {
        // Soft color pools behind the glass surfaces, without expensive real-time blur.
        Box(Modifier.align(Alignment.TopEnd).size(290.dp).background(
            Brush.radialGradient(listOf(
                if (dark) Color(0xFF444480).copy(alpha = .37f) else Color(0xFFB7B7F9).copy(alpha = .40f),
                Color.Transparent
            ))
        ))
        Box(Modifier.align(Alignment.CenterStart).size(280.dp).background(
            Brush.radialGradient(listOf(
                if (dark) Color(0xFF1F647A).copy(alpha = .29f) else Color(0xFF8FE5F3).copy(alpha = .35f),
                Color.Transparent
            ))
        ))
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.width(9.dp).height(32.dp).clip(RoundedCornerShape(8.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF76D7FF), Color(0xFF4265F5))))
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), color = colors.onBackground, fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    Text(stringResource(R.string.pulse_subtitle), color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.settings), tint = colors.onBackground)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false },
                        shape = RoundedCornerShape(22.dp), containerColor = colors.surface,
                        tonalElevation = 0.dp, border = BorderStroke(1.dp, colors.outline.copy(alpha = .24f))) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.theme), color = colors.onSurface) }, leadingIcon = { Icon(Icons.Default.Palette, null, tint = colors.primary) },
                            onClick = { menuOpen = false; themeDialog = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.pulse_language), color = colors.onSurface) }, leadingIcon = { Icon(Icons.Default.Language, null, tint = colors.primary) },
                            onClick = { menuOpen = false; languageDialog = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.about_project), color = colors.onSurface) }, leadingIcon = { Icon(Icons.Default.Info, null, tint = colors.primary) },
                            onClick = { menuOpen = false; selected = 3 })
                    }
                }
            }

            Crossfade(targetState = selected, modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(), label = "glass_tab") { page ->
                when (page) {
                    0 -> ConnectionTab(settingsStore)
                    1 -> LogsTab(settingsStore)
                    2 -> SettingsTab(settingsStore)
                    else -> InfoTab(settingsStore)
                }
            }

            val navItems = listOf(
                Icons.Default.Home to stringResource(R.string.pulse_home),
                Icons.Default.Terminal to stringResource(R.string.nav_logs),
                Icons.Default.Settings to stringResource(R.string.settings)
            )
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(27.dp))
                    .background(if (dark) Color(0xD9233048) else Color(0xCFFFFFFF))
                    .border(1.dp, if (dark) Color.White.copy(alpha = .10f) else Color.White.copy(alpha = .85f), RoundedCornerShape(27.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                navItems.forEachIndexed { index, item ->
                    val chosen = selected == index
                    Surface(
                        onClick = { selected = index },
                        shape = RoundedCornerShape(21.dp),
                        color = if (chosen) colors.primaryContainer.copy(alpha = .88f) else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(item.first, contentDescription = null, modifier = Modifier.size(23.dp),
                                tint = if (chosen) colors.primary else colors.onSurfaceVariant)
                            Spacer(Modifier.height(3.dp))
                            Text(item.second, style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium,
                                color = if (chosen) colors.primary else colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (themeDialog) {
        GlassChoiceDialog(stringResource(R.string.theme), listOf(
            Triple("system", stringResource(R.string.theme_system), Icons.Default.SettingsBrightness),
            Triple("light", stringResource(R.string.theme_light), Icons.Default.LightMode),
            Triple("dark", stringResource(R.string.theme_dark), Icons.Default.DarkMode)
        ), themeMode, { themeDialog = false }) { mode ->
            scope.launch { settingsStore.saveThemeMode(mode) }
            themeDialog = false
        }
    }
    if (languageDialog) {
        val prefs = context.getSharedPreferences("lang_prefs", Context.MODE_PRIVATE)
        GlassChoiceDialog(stringResource(R.string.pulse_language), listOf(
            Triple("ru", "Русский", Icons.Default.Language), Triple("en", "English", Icons.Default.Language)
        ), prefs.getString("app_language", "ru") ?: "ru", { languageDialog = false }) { code ->
            prefs.edit().putString("app_language", code).apply()
            languageDialog = false
            (context as? Activity)?.recreate()
        }
    }
}

@Composable
private fun GlassChoiceDialog(title: String, options: List<Triple<String, String, ImageVector>>,
    selected: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        AppSectionCard(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                color = colors.onSurface, modifier = Modifier.padding(bottom = 5.dp))
            options.forEach { (key, label, icon) ->
                val chosen = key == selected
                Surface(onClick = { onSelect(key) }, shape = RoundedCornerShape(17.dp),
                    color = if (chosen) colors.primaryContainer else colors.surface,
                    contentColor = if (chosen) colors.onPrimaryContainer else colors.onSurface,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = if (chosen) .45f else .12f))) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(label, Modifier.weight(1f), fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium)
                        if (chosen) Icon(Icons.Default.Check, null, tint = colors.primary)
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.close), color = colors.primary)
            }
        }
    }
}

object LogManager {
    val logs = MutableStateFlow<List<LogEntry>>(emptyList())
    private var job: Job? = null
    private var logcatProcess: Process? = null
    private val nextKey = AtomicLong(0)

    // Buffered channel — absorbs bursts of log lines without blocking the reader
    private val logChannel = Channel<LogEntry>(capacity = BUFFERED)

    fun startListening() {
        if (job?.isActive == true) return
        job = CoroutineScope(Dispatchers.IO).launch {
            // Start logcat reader coroutine
            val readerJob = launch(Dispatchers.IO) {
                try {
                    val pid = android.os.Process.myPid()
                    val process = ProcessBuilder("logcat", "-v", "tag", "--pid", pid.toString())
                        .redirectErrorStream(true)
                        .start()
                        
                    logcatProcess = process
                    
                    process.inputStream.bufferedReader().use { reader ->
                        while (isActive) {
                            val line = try { reader.readLine() } catch (e: Exception) { null } ?: break
                            val entry = parseLine(line) ?: continue
                            logChannel.trySend(entry)
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    logcatProcess?.destroy()
                    logcatProcess = null
                }
            }

            // Batch consumer: collects queued entries and applies in batches
            launch {
                val pendingBatch = mutableListOf<LogEntry>()
                while (isActive) {
                    // Drain the channel (non-blocking)
                    var received = logChannel.tryReceive()
                    while (received.isSuccess) {
                        pendingBatch.add(received.getOrThrow())
                        if (pendingBatch.size >= 20) break // cap batch size
                        received = logChannel.tryReceive()
                    }

                    if (pendingBatch.isNotEmpty()) {
                        // Apply batch to state — single list mutation
                        logs.value = applyBatch(logs.value, pendingBatch)
                        pendingBatch.clear()
                    }

                    // Throttle updates — 150ms between UI refreshes
                    delay(150)
                }
            }

            readerJob.join()
        }
    }

    /**
     * Efficiently applies a batch of new entries to the current log list.
     * Merges consecutive duplicates and caps at 50 entries.
     */
    private fun applyBatch(current: List<LogEntry>, batch: List<LogEntry>): List<LogEntry> {
        val result = ArrayDeque(current)
        for (entry in batch) {
            var merged = false
            val searchDepth = minOf(result.size, 10)
            for (i in result.indices.reversed().take(searchDepth)) {
                if (result[i].message == entry.message) {
                    val existing = result.removeAt(i)
                    result.addLast(existing.copy(count = existing.count + 1))
                    merged = true
                    break
                }
            }
            if (!merged) {
                result.addLast(entry)
            }
        }
        while (result.size > 50) {
            result.removeFirst()
        }
        return result.toList()
    }

    fun stopListening() {
        job?.cancel()
        job = null
        logcatProcess?.destroy()
        logcatProcess = null
    }

    fun clearLogs() {
        logs.value = emptyList()
    }

    private fun parseLine(raw: String): LogEntry? {
        var message: String
        val isError: Boolean
        val priority: Int

        when {
            raw.contains("[ERROR]") -> {
                message = raw.substringAfter("[ERROR]").trim()
                isError = true
                priority = 6 // Log.ERROR
            }
            raw.contains("[WARN]") -> {
                message = raw.substringAfter("[WARN]").trim()
                isError = false // WARN is not ERROR, but distinctive
                priority = 5 // Log.WARN
            }
            raw.contains("[DEBUG]") -> {
                message = raw.substringAfter("[DEBUG]").trim()
                isError = false
                priority = 3 // Log.DEBUG
            }
            raw.contains("TgWsProxy") -> {
                // Info doesn't have a prefix, so we strip basically everything up to the actual message
                var msg = raw.substringAfter("TgWsProxy:").trim()
                if (msg.startsWith("[ERROR]") || msg.startsWith("[WARN]") || msg.startsWith("[DEBUG]")) {
                     return null // Handled above, but just in case
                }

                // Strip dynamic metrics like ↑3.3KB ↓1.1KB 0.3с so that lines can collapse
                if (msg.contains("↑")) {
                    msg = msg.substringBefore("↑").trim()
                }
                if (msg.contains("↓")) {
                    msg = msg.substringBefore("↓").trim()
                }

                message = msg
                isError = false
                priority = 4 // Log.INFO
            }
            else -> return null
        }

        // Remove emojis and stickers
        val emojiRegex = Regex("[\\x{1F300}-\\x{1F5FF}\\x{1F900}-\\x{1F9FF}\\x{1F600}-\\x{1F64F}\\x{1F680}-\\x{1F6FF}\\x{2600}-\\x{26FF}\\x{2700}-\\x{27BF}\\x{1F1E6}-\\x{1F1FF}\\x{1F191}-\\x{1F251}\\x{1F004}\\x{1F0CF}\\x{1F170}-\\x{1F171}\\x{1F17E}-\\x{1F17F}\\x{1F18E}\\x{3030}\\x{2B50}\\x{2B55}\\x{2934}-\\x{2935}\\x{2B05}-\\x{2B07}\\x{2B1B}-\\x{2B1C}\\x{3297}\\x{3299}\\x{303D}\\x{00A9}\\x{00AE}\\x{2122}\\x{23F3}\\x{24C2}\\x{23E9}-\\x{23EF}\\x{25B6}\\x{23F8}-\\x{23FA}⚠✅❌⚡🔥🔄🔗]")
        message = message.replace(emojiRegex, "").trim()
        if (message.contains("bad handshake (wrong secret or proto)", ignoreCase = true)) {
            message = message.replace(Regex("""\[127\.0\.0\.1:\d+\]"""), "[127.0.0.1]")
        }

        val isEssential = listOf(
            "pool", "key:", "started", "address:", "error", "failed", "blocked",
            "Пул", "Ключ:", "запущен", "Адрес:", "ошибка", "провалены", "заблокирован"
        ).any { marker -> message.contains(marker, ignoreCase = true) }

        return LogEntry(
            key = "log_${nextKey.getAndIncrement()}",
            message = message,
            count = 1,
            isError = isError,
            priority = priority,
            isEssential = isEssential
        )
    }}
