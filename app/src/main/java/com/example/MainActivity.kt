package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.vcam.*
import java.security.MessageDigest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    GThangMainScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GThangMainScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(GThangConfigManager.loadConfig(context)) }
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Control Center", "Diagnostics", "LSPatch Guide", "CI & Integrity")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // App Header Banner
        HeaderBanner(
            isEnabled = state.isVirtualCameraEnabled,
            onTogglePower = {
                val newState = state.copy(isVirtualCameraEnabled = !state.isVirtualCameraEnabled)
                state = newState
                GThangConfigManager.saveConfig(context, newState)
                GThangHookBridge.logEvent(
                    if (newState.isVirtualCameraEnabled) "Virtual Camera Feed Enabled"
                    else "Virtual Camera Feed Disabled"
                )
                Toast.makeText(
                    context,
                    if (newState.isVirtualCameraEnabled) "G Thang VCAM Activated" else "VCAM Paused",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )

        // Navigation Tabs
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = DarkSurface,
            contentColor = GThangCyan,
            divider = {}
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("tab_$index"),
                    text = {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == index) GThangCyan else TextSecondary
                        )
                    }
                )
            }
        }

        // Tab Content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            when (selectedTab) {
                0 -> ControlCenterTab(
                    state = state,
                    onStateChange = { newState ->
                        state = newState
                        GThangConfigManager.saveConfig(context, newState)
                    }
                )
                1 -> DiagnosticsTab(state = state)
                2 -> LSPatchGuideTab()
                3 -> IntegrityAndCITab()
            }
        }
    }
}

@Composable
fun HeaderBanner(
    isEnabled: Boolean,
    onTogglePower: () -> Unit
) {
    Surface(
        color = DarkSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(GThangCyan, GThangIndigo)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = "G Thang Logo",
                        tint = Color.Black,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "G Thang",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = GThangIndigo.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GThangIndigo.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "LSPatch Non-Root",
                                color = GThangCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isEnabled) "Virtual Feed Active" else "Engine Standby",
                        fontSize = 12.sp,
                        color = if (isEnabled) GThangEmerald else TextMuted
                    )
                }
            }

            // Power Switch Button
            FilledIconButton(
                onClick = onTogglePower,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("power_toggle_button"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isEnabled) GThangEmerald.copy(alpha = 0.2f) else DarkSurfaceVariant,
                    contentColor = if (isEnabled) GThangEmerald else TextSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = "Toggle Virtual Camera Power",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlCenterTab(
    state: GThangState,
    onStateChange: (GThangState) -> Unit
) {
    val context = LocalContext.current
    var localPathInput by remember(state.localVideoPath) { mutableStateOf(state.localVideoPath) }
    var streamUrlInput by remember(state.streamUrl) { mutableStateOf(state.streamUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Status Card
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (state.isVirtualCameraEnabled) GThangEmerald else GThangRose)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isVirtualCameraEnabled) "CAMERA REPLACEMENT ARMED" else "REPLACEMENT MUTED",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (state.isVirtualCameraEnabled) GThangEmerald else GThangRose
                        )
                    }
                    Text(
                        text = "Hook: Camera1 & 2",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "G Thang intercepts Camera preview/capture pipelines inside LSPatch-embedded target apps and replaces the hardware optical feed.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        // Feed Source Selector
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Video Input Source",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                SourceType.values().forEach { source ->
                    val isSelected = state.sourceType == source
                    Surface(
                        onClick = {
                            val updated = state.copy(sourceType = source)
                            onStateChange(updated)
                            GThangHookBridge.logEvent("Source changed to ${source.displayName}")
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) GThangIndigoDark.copy(alpha = 0.4f) else DarkSurface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) GThangCyan else Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("source_option_${source.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = GThangCyan,
                                    unselectedColor = TextMuted
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = source.displayName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = if (isSelected) GThangCyan else TextPrimary
                                )
                                Text(
                                    text = source.description,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Source Configuration Input Box
        AnimatedVisibility(visible = state.sourceType == SourceType.LOCAL_VIDEO) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Local Video File Path",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = localPathInput,
                        onValueChange = {
                            localPathInput = it
                            onStateChange(state.copy(localVideoPath = it))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_path_input"),
                        placeholder = { Text("/sdcard/DCIM/Camera1/virtual.mp4") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GThangCyan,
                            unfocusedBorderColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                localPathInput = "/sdcard/DCIM/Camera1/virtual.mp4"
                                onStateChange(state.copy(localVideoPath = localPathInput))
                            }
                        ) {
                            Text("Reset to Default Path", color = GThangCyan, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = state.sourceType == SourceType.RTSP_STREAM || state.sourceType == SourceType.RTMP_STREAM) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (state.sourceType == SourceType.RTSP_STREAM) "RTSP Stream URL" else "RTMP Stream URL",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = streamUrlInput,
                        onValueChange = {
                            streamUrlInput = it
                            onStateChange(state.copy(streamUrl = it))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stream_url_input"),
                        placeholder = { Text("rtsp://192.168.1.100:8554/live") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GThangCyan,
                            unfocusedBorderColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SuggestionChip(
                            onClick = {
                                streamUrlInput = "rtsp://127.0.0.1:8554/live"
                                onStateChange(state.copy(streamUrl = streamUrlInput))
                            },
                            label = { Text("Localhost RTSP", fontSize = 11.sp) }
                        )
                        SuggestionChip(
                            onClick = {
                                streamUrlInput = "rtsp://192.168.1.100:8554/cam"
                                onStateChange(state.copy(streamUrl = streamUrlInput))
                            },
                            label = { Text("LAN Camera", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Camera Feed Geometry Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Geometry & Orientation",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Rotation Angle
                Text(text = "Rotation Offset: ${state.rotationDegrees}°", fontSize = 13.sp, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        val isSelected = state.rotationDegrees == deg
                        FilterChip(
                            selected = isSelected,
                            onClick = { onStateChange(state.copy(rotationDegrees = deg)) },
                            label = { Text("$deg°") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GThangCyanDark,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Mirror Mode
                Text(text = "Mirror Flip Mode", fontSize = 13.sp, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MirrorMode.values().forEach { mode ->
                        val isSelected = state.mirrorMode == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = { onStateChange(state.copy(mirrorMode = mode)) },
                            label = { Text(mode.displayName, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GThangCyanDark,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsTab(state: GThangState) {
    val isXposedActive = remember { GThangHookBridge.checkXposedStatus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Module Status Card
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "System Diagnostics",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                DiagnosticRow(
                    label = "Target Architecture",
                    value = "Non-Root (LSPatch Compatible)",
                    status = true
                )
                DiagnosticRow(
                    label = "Upstream Hook Core",
                    value = "Yaahua/vcam (Camera1 + Camera2)",
                    status = true
                )
                DiagnosticRow(
                    label = "Module Status",
                    value = if (isXposedActive) "Xposed Engine Hooked" else "Manager Mode (Standby)",
                    status = isXposedActive
                )
                DiagnosticRow(
                    label = "Active Source",
                    value = state.sourceType.displayName,
                    status = true
                )
                DiagnosticRow(
                    label = "Rotation / Mirror",
                    value = "${state.rotationDegrees}° / ${state.mirrorMode.displayName}",
                    status = true
                )
            }
        }

        // Live Log Terminal
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, DarkSurfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "CONSOLE EVENT LOG",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GThangCyan
                    )
                    Text(
                        text = "LIVE",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = GThangEmerald
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = DarkSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))

                val logs = remember { GThangHookBridge.eventLogs }
                if (logs.isEmpty()) {
                    Text(
                        text = "[System] G Thang Engine standby. Ready for LSPatch injection.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                } else {
                    logs.takeLast(10).forEach { log ->
                        Text(
                            text = log,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = GThangCyan.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticRow(label: String, value: String, status: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 13.sp, color = TextSecondary)
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (status) GThangCyan else GThangAmber
        )
    }
}

@Composable
fun LSPatchGuideTab() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "No-Root LSPatch Deployment Guide",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "How to inject G Thang virtual camera hook into target apps on any unrooted Android device.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }

        GuideStepCard(
            stepNumber = 1,
            title = "Install LSPatch on Device",
            description = "Download and install LSPatch (No-Root Xposed patcher tool) on your target Android device."
        )

        GuideStepCard(
            stepNumber = 2,
            title = "Select Target App",
            description = "Open LSPatch, click the '+' button, and choose the target camera/video app from installed apps or an APK file."
        )

        GuideStepCard(
            stepNumber = 3,
            title = "Embed G Thang Module",
            description = "In LSPatch patch mode (Local Mode or Portable Mode), select the G Thang APK as the embedded module."
        )

        GuideStepCard(
            stepNumber = 4,
            title = "Install Patched Application",
            description = "Click 'Patch' in LSPatch. Once done, uninstall the original target app and install the generated patched APK."
        )

        GuideStepCard(
            stepNumber = 5,
            title = "Feed Video / RTSP Stream",
            description = "Open G Thang to configure your video file or RTSP stream, then launch your patched app. The camera feed will be replaced automatically!"
        )
    }
}

@Composable
fun GuideStepCard(stepNumber: Int, title: String, description: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, DarkSurfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(GThangCyanDark),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$stepNumber",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun IntegrityAndCITab() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "CI Build & Upstream Architecture",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "G Thang is built automatically via GitHub Actions from the pinned upstream reference repository.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                DiagnosticRow(label = "Upstream Source", value = "https://github.com/Yaahua/vcam", status = true)
                DiagnosticRow(label = "Pinned Commit", value = "Pinned Tag / Main Tree", status = true)
                DiagnosticRow(label = "Architecture", value = "Camera1 + Camera2 Xposed Hook", status = true)
                DiagnosticRow(label = "Artifacts", value = "Release APK + ZIP Bundle", status = true)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurfaceCard),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "SHA-256 Checksum Verification",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Verify your downloaded build against GitHub Actions CI release output:",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = Color.Black,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$ sha256sum gthang-release.apk\n$ sha256sum gthang-lspatch-bundle.zip",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = GThangCyan,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}
