package com.israadev.nuxlauncher.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.crash.CrashUtils
import com.israadev.nuxlauncher.core.crash.GameCrashInfo
import com.israadev.nuxlauncher.core.crash.MCLogsUploader
import com.israadev.nuxlauncher.ui.components.*
import com.israadev.nuxlauncher.ui.theme.NuxColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun NuxCrashDialog(
    crashInfo: GameCrashInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isUploading by remember { mutableStateOf(false) }
    var uploadSuccessUrl by remember { mutableStateOf<String?>(null) }

    val settings by com.israadev.nuxlauncher.core.settings.SettingsManager.settings.collectAsState()
    var aiState by remember { mutableStateOf<com.israadev.nuxlauncher.core.crash.AIStreamState>(com.israadev.nuxlauncher.core.crash.AIStreamState.Idle) }
    var rightViewMode by remember { mutableStateOf("ai") } // "ai" or "raw"
    val isAutoAnalyze = settings.aiAutoAnalyze

    fun runAiAnalysis() {
        rightViewMode = "ai"
        if (!com.israadev.nuxlauncher.core.crash.AICrashQuotaManager.hasQuota(context, settings)) {
            aiState = com.israadev.nuxlauncher.core.crash.AIStreamState.Error(
                "Kuota AI harian habis (5/5). VIP memiliki akses Unlimited."
            )
            return
        }
        com.israadev.nuxlauncher.core.crash.AICrashQuotaManager.consumeQuota(context, settings)
        coroutineScope.launch {
            val crashFile = crashInfo.crashReportPath
                ?.takeIf { it.isNotBlank() }
                ?.let(::File)
            val latestLogFile = crashInfo.fullLogPath
                .takeIf { it.isNotBlank() && it != crashInfo.crashReportPath }
                ?.let(::File)
                ?: File(context.filesDir, "latestlog.txt")

            com.israadev.nuxlauncher.core.crash.AICrashAnalyzer.analyzeCrashStreaming(
                settings = settings,
                crashFile = crashFile,
                latestLogFile = latestLogFile
            ).collect { state ->
                aiState = state
            }
        }
    }

    LaunchedEffect(crashInfo, isAutoAnalyze) {
        if (isAutoAnalyze) {
            runAiAnalysis()
        }
    }

    var isCursorBlinkVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(500)
            isCursorBlinkVisible = !isCursorBlinkVisible
        }
    }

    val logFile = remember(crashInfo.fullLogPath) {
        if (crashInfo.fullLogPath.isNotBlank()) File(crashInfo.fullLogPath)
        else File(context.filesDir, "latestlog.txt")
    }

    val exitDetailMessage = remember(crashInfo) {
        if (crashInfo.isLauncherCrash) {
            "Peluncur mengalami kesalahan internal pada komponen UI atau proses background sistem."
        } else {
            CrashUtils.getExitMessage(crashInfo.exitCode, crashInfo.isSignal)
        }
    }

    val statusBadge = remember(crashInfo) {
        crashInfo.getStatusBadgeText()
    }

    val mainMessage = remember(crashInfo) {
        crashInfo.getMainMessage()
    }

    val outerShape = RoundedCornerShape(20.dp)
    val cardShape = RoundedCornerShape(14.dp)
    val innerShape = RoundedCornerShape(10.dp)

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.96f),
        fillMaxHeight = true
    ) {
        // Outer Shell Container with subtle Crimson/Rose ambient glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF181014),
                            Color(0xFF0F0B0E)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFFF43F5E), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "INCIDENT DIAGNOSTICS · JVM TERMINATION",
                                color = Color(0xFFF43F5E).copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                letterSpacing = 1.2.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = crashInfo.getDisplayTitle(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    letterSpacing = (-0.3).sp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFF43F5E).copy(alpha = 0.2f))
                                        .border(1.dp, Color(0xFFF43F5E).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = statusBadge,
                                        color = Color(0xFFFDA4AF),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }

                    // Close Button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF26191E))
                            .border(1.dp, Color(0x33FFFFFF), CircleShape)
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color(0xFFFDA4AF),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Two-Column Content
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // ==========================================
                    // LEFT COLUMN: Details, Diagnosis & Actions
                    // ==========================================
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(cardShape)
                            .background(Color(0xFF140D11))
                            .border(1.dp, Color(0x26F43F5E), cardShape)
                            .padding(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // 1. Session Information Card
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(innerShape)
                                        .background(Color(0xFF1C1318))
                                        .border(1.dp, Color(0x1AFFFFFF), innerShape)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (crashInfo.isLauncherCrash) "STATUS PELUNCUR" else "INFORMASI SESI GAME",
                                        color = Color(0xFFA1A1AA),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (crashInfo.isLauncherCrash) "NUX Launcher Android Engine" else "${crashInfo.instanceName} (MC ${crashInfo.mcVersion})",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.5.sp
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = mainMessage,
                                        color = Color(0xFFFDA4AF),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                    if (crashInfo.fullLogPath.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = crashInfo.fullLogPath,
                                            color = Color(0xFF71717A),
                                            fontSize = 8.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                // 2. Exit Code Explanation
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(innerShape)
                                        .background(Color(0xFF1C1318))
                                        .border(1.dp, Color(0x1AFFFFFF), innerShape)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "DIAGNOSIS OTOMATIS",
                                        color = Color(0xFFA1A1AA),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = exitDetailMessage,
                                        color = Color(0xFFE4E4E7),
                                        fontSize = 10.5.sp,
                                        lineHeight = 15.sp
                                    )
                                }

                                // 3. Suggested Actions
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(innerShape)
                                        .background(Color(0xFF1C1318))
                                        .border(1.dp, Color(0x1AFFFFFF), innerShape)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "SARAN PERBAIKAN",
                                        color = Color(0xFFA1A1AA),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    val suggestions = CrashUtils.getSuggestions(crashInfo.exitCode, crashInfo.isSignal)
                                    suggestions.forEachIndexed { index, suggestion ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 1.5.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 4.dp)
                                                    .size(5.dp)
                                                    .background(Color(0xFFF43F5E), CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = suggestion,
                                                color = Color(0xFFD4D4D8),
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // Bottom Action Buttons
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                NuxButton(
                                    text = if (isUploading) "MENGUNGGAH..." else "BAGIKAN LOG",
                                    onClick = {
                                        if (!isUploading) {
                                            isUploading = true
                                            coroutineScope.launch {
                                                try {
                                                    val result = MCLogsUploader.uploadLog(logFile)
                                                    result.onSuccess { url ->
                                                        uploadSuccessUrl = url
                                                        copyToClipboard(context, url)
                                                        Toast.makeText(context, "URL log berhasil disalin!", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { e ->
                                                        Toast.makeText(context, "Gagal upload: ${e.message}", Toast.LENGTH_LONG).show()
                                                    }
                                                } finally {
                                                    isUploading = false
                                                }
                                            }
                                        }
                                    },
                                    icon = if (isUploading) null else Icons.Default.CloudUpload,
                                    modifier = Modifier.weight(1f),
                                    enabled = !isUploading
                                )
                                NuxButton(
                                    text = "BUKA FILE LOG",
                                    onClick = {
                                        if (logFile.exists()) {
                                            try {
                                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    logFile
                                                )
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, "text/plain")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Buka dengan"))
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Tidak ada aplikasi yang mendukung", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    icon = Icons.Default.OpenInNew,
                                    modifier = Modifier.weight(1f),
                                    isOutlined = true
                                )
                            }

                            if (uploadSuccessUrl != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 5.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF064E3B).copy(alpha = 0.3f))
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("✓ Tautan log disalin ke clipboard", color = Color(0xFF6EE7B7), fontSize = 8.5.sp)
                                }
                            }
                        }
                    }

                    // ==========================================
                    // RIGHT COLUMN: AI Analysis or Raw Log
                    // ==========================================
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(cardShape)
                            .background(Color(0xFF140D11))
                            .border(1.dp, Color(0x26F43F5E), cardShape)
                            .padding(10.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Header + Toggle Tabs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (rightViewMode == "ai") "ANALISIS AI" else "LOG MENTAH",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.7.sp
                                    )
                                    Text(
                                        text = if (rightViewMode == "ai") "Diagnosis cerdas & solusi" else "Output konsol lengkap",
                                        color = Color(0xFF71717A),
                                        fontSize = 8.sp
                                    )
                                }

                                // Tab Switcher
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF21151B))
                                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(6.dp))
                                        .padding(2.dp)
                                ) {
                                    listOf("ai" to "AI", "raw" to "RAW").forEach { (mode, label) ->
                                        val selected = rightViewMode == mode
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (selected) Color(0xFFF43F5E) else Color.Transparent)
                                                .clickable { rightViewMode = mode }
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) Color.White else Color(0xFF71717A),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Content Area
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(innerShape)
                                    .background(Color(0xFF0B080A))
                                    .border(1.dp, Color(0x26FFFFFF), innerShape)
                            ) {
                                if (rightViewMode == "raw") {
                                    // Raw Log View
                                    val rawText = remember(logFile.absolutePath) {
                                        try {
                                            if (logFile.exists()) logFile.readText().takeLast(50_000)
                                            else crashInfo.logSnippet
                                        } catch (e: Exception) {
                                            crashInfo.logSnippet
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .horizontalScroll(rememberScrollState())
                                            .verticalScroll(rememberScrollState())
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = rawText,
                                            color = Color(0xFFA1A1AA),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 8.sp,
                                            lineHeight = 11.sp,
                                            softWrap = false
                                        )
                                    }
                                } else {
                                    // AI Analysis View
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    ) {
                                        when (val state = aiState) {
                                            is com.israadev.nuxlauncher.core.crash.AIStreamState.Idle -> {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Text("✦", color = Color(0xFFF43F5E), fontSize = 22.sp)
                                                        Text(
                                                            text = "AI siap menganalisis crash ini",
                                                            color = Color(0xFFA1A1AA),
                                                            fontSize = 10.sp
                                                        )
                                                        NuxButton(
                                                            text = "MULAI ANALISIS",
                                                            onClick = { runAiAnalysis() },
                                                            icon = Icons.Default.Refresh
                                                        )
                                                    }
                                                }
                                            }
                                            is com.israadev.nuxlauncher.core.crash.AIStreamState.Connecting -> {
                                                Row(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(14.dp),
                                                        strokeWidth = 2.dp,
                                                        color = Color(0xFFF43F5E)
                                                    )
                                                    Text("Menghubungi AI...", color = Color(0xFFA1A1AA), fontSize = 9.sp)
                                                }
                                            }
                                            is com.israadev.nuxlauncher.core.crash.AIStreamState.Streaming -> {
                                                Text(
                                                    text = state.fullText + if (isCursorBlinkVisible) "▋" else "",
                                                    color = Color(0xFFE4E4E7),
                                                    fontSize = 10.sp,
                                                    lineHeight = 15.sp
                                                )
                                            }
                                            is com.israadev.nuxlauncher.core.crash.AIStreamState.Completed -> {
                                                Text(
                                                    text = state.fullText,
                                                    color = Color(0xFFE4E4E7),
                                                    fontSize = 10.sp,
                                                    lineHeight = 15.sp
                                                )
                                            }
                                            is com.israadev.nuxlauncher.core.crash.AIStreamState.Error -> {
                                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                                    Text(
                                                        text = "⚠ ANALISIS GAGAL",
                                                        color = Color(0xFFFCA5A5),
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 9.sp
                                                    )
                                                    Text(
                                                        text = state.errorMessage,
                                                        color = Color(0xFFA1A1AA),
                                                        fontSize = 9.sp
                                                    )
                                                    NuxButton(
                                                        text = "COBA LAGI",
                                                        onClick = { runAiAnalysis() },
                                                        icon = Icons.Default.Refresh,
                                                        isOutlined = true
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("NUX Log URL", text)
    clipboard.setPrimaryClip(clip)
}