package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.FreeFireDefaults
import com.example.data.RegionPreset
import com.example.data.RestoreSummary
import com.example.live.LiveSessionCoordinator
import com.example.ui.components.FfScrimLogLoader
import com.example.ui.components.FfScrimLogLogo
import com.example.ui.components.FluidRevealCard
import com.example.ui.components.TeamLogoAvatar
import kotlinx.coroutines.launch
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    settings: AppSettings,
    onConnectFolder: (Uri) -> Unit,
    onRestoreFromStorage: suspend () -> RestoreSummary,
    onUpdateRegion: (RegionPreset) -> Unit,
    onComplete: (teamName: String, logoUri: Uri?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    var teamName by remember { mutableStateOf(settings.defaultTeamName) }
    var selectedLogoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedRegion by remember {
        mutableStateOf(
            FreeFireDefaults.REGION_PRESETS.firstOrNull { it.regionName == settings.regionName }
                ?: FreeFireDefaults.REGION_PRESETS.first()
        )
    }
    var restoreMessage by remember { mutableStateOf<String?>(null) }
    var notifGranted by remember { mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) }
    var overlayGranted by remember { mutableStateOf(LiveSessionCoordinator.canDrawOverlays(context)) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) selectedLogoUri = uri }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onConnectFolder(uri)
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    val overlayLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { overlayGranted = LiveSessionCoordinator.canDrawOverlays(context) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = LiveSessionCoordinator.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Bar + Progress Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FfScrimLogLogo(size = 34.dp, cornerRadius = 11.dp)
                    Text(
                        "FF ScrimLog",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (pagerState.currentPage < 2) {
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(2) } }
                    ) { Text("Skip") }
                } else {
                    Text(
                        "Step 3 of 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Swipeable Multi-Tab Content
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> WelcomeOnboardingPage()
                    1 -> RegionSetupOnboardingPage(
                        selectedRegion = selectedRegion,
                        onSelectRegion = { preset ->
                            selectedRegion = preset
                            onUpdateRegion(preset)
                        }
                    )
                    else -> TeamAndPermissionsOnboardingPage(
                        teamName = teamName,
                        onTeamNameChange = { teamName = it },
                        selectedLogoUri = selectedLogoUri,
                        existingLogoPath = settings.teamLogoPath,
                        storageDisplayPath = settings.storageDisplayPath,
                        safConnected = settings.storageTreeUri != null,
                        restoreMessage = restoreMessage,
                        notifGranted = notifGranted,
                        overlayGranted = overlayGranted,
                        onPickLogo = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onLinkFolder = { folderPicker.launch(null) },
                        onRestore = {
                            scope.launch {
                                val summary = onRestoreFromStorage()
                                restoreMessage = if (summary.lobbiesRecovered > 0) {
                                    "Restored ${summary.lobbiesRecovered} lobbies & ${summary.matchesRecovered} matches!"
                                } else {
                                    "No existing FF_Scrim_Log backup found yet."
                                }
                            }
                        },
                        onRequestNotif = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onRequestOverlay = {
                            runCatching {
                                overlayLauncher.launch(LiveSessionCoordinator.buildOverlayPermissionIntent(context))
                            }.onFailure {
                                LiveSessionCoordinator.openAppInfoSettings(context)
                            }
                        },
                        onOpenAppInfo = { LiveSessionCoordinator.openAppInfoSettings(context) }
                    )
                }
            }

            // Bottom Navigation Controls + Animated Dots
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Animated pill dot indicator
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(3) { idx ->
                            val active = pagerState.currentPage == idx
                            val w by animateDpAsState(if (active) 24.dp else 8.dp, spring(), label = "dot_w")
                            val c by animateColorAsState(
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                label = "dot_c"
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = w, height = 8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(c)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (pagerState.currentPage > 0) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
                            }
                        }
                        if (pagerState.currentPage < 2) {
                            Button(
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("onboarding_next_button")
                            ) {
                                Text("Continue")
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Button(
                                onClick = { onComplete(teamName, selectedLogoUri) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("onboarding_finish_button")
                            ) {
                                Text("Enter FF ScrimLog", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeOnboardingPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        FfScrimLogLoader(size = 112.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Welcome to\nFF ScrimLog",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Your offline-first Free Fire esports logbook, live Dynamic Island tracker, and executive report studio — zero demo clutter.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OnboardingFeatureCard(
                icon = Icons.Rounded.Schedule,
                accent = Color(0xFF0277BD),
                title = "Multiple Daily Lobbies",
                subtitle = "Play lobbies at different timings (3 PM, 6 PM, 9 PM) — 6 matches form one lobby record."
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.DocumentScanner,
                accent = Color(0xFFE85A34),
                title = "Batch Scan Screenshots (Offline)",
                subtitle = "Upload all 6 match screenshots at once to auto-fill Map, Rank & Kills offline."
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.EmojiEvents,
                accent = Color(0xFFF59E0B),
                title = "Dedicated Booyah Log",
                subtitle = "Tap your Booyahs badge inside Vault Explorer to inspect every #1 win & screenshot."
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.PictureAsPdf,
                accent = Color(0xFF5E35B1),
                title = "PDF, PNG & Excel (.xlsx)",
                subtitle = "Branded matchday reports with embedded charts, KPIs, and clean breakdowns."
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.Security,
                accent = Color(0xFF00796B),
                title = "Uninstall-Safe Vault",
                subtitle = "Auto-saved in Documents/FF_Scrim_Log with 1-tap restore anytime."
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegionSetupOnboardingPage(
    selectedRegion: RegionPreset,
    onSelectRegion: (RegionPreset) -> Unit
) {
    val deviceTz = remember { TimeZone.getDefault().id }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FluidRevealCard(index = 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.secondaryContainer
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Location & Region", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Detected device timezone: $deviceTz",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        Text(
            "Select your scrim region",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FreeFireDefaults.REGION_PRESETS.forEach { preset ->
                FilterChip(
                    selected = selectedRegion.regionName == preset.regionName,
                    onClick = { onSelectRegion(preset) },
                    label = { Text(preset.regionName) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Configured Defaults", style = MaterialTheme.typography.titleSmall)
                DefaultInfoRow("Region", selectedRegion.regionName)
                DefaultInfoRow("Time Zone", selectedRegion.timeZoneId)
                DefaultInfoRow("Default Lobby Timings", "3:00 PM • 6:00 PM • 9:00 PM (6 matches each)")
                DefaultInfoRow("Scoring Preset", "Official 12-Team Free Fire (#1 = 12, Kill = 1)")
            }
        }
    }
}

@Composable
private fun TeamAndPermissionsOnboardingPage(
    teamName: String,
    onTeamNameChange: (String) -> Unit,
    selectedLogoUri: Uri?,
    existingLogoPath: String?,
    storageDisplayPath: String,
    safConnected: Boolean,
    restoreMessage: String?,
    notifGranted: Boolean,
    overlayGranted: Boolean,
    onPickLogo: () -> Unit,
    onLinkFolder: () -> Unit,
    onRestore: () -> Unit,
    onRequestNotif: () -> Unit,
    onRequestOverlay: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Squad Branding & Permissions",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(modifier = Modifier.clickable(onClick = onPickLogo)) {
                        TeamLogoAvatar(
                            logoPath = selectedLogoUri?.toString() ?: existingLogoPath,
                            teamName = teamName.ifBlank { "FF" },
                            sizeDp = 56
                        )
                    }
                    OutlinedButton(onClick = onPickLogo, modifier = Modifier.testTag("onboarding_logo_button")) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (selectedLogoUri != null) "Change Team Logo" else "Optional Team Logo")
                    }
                }
                OutlinedTextField(
                    value = teamName,
                    onValueChange = onTeamNameChange,
                    label = { Text("Default Team Name") },
                    placeholder = { Text("e.g. Phoenix Esports") },
                    supportingText = { Text("Override team name per lobby anytime.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_team_name_input")
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Uninstall-Safe Storage Vault", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Auto-saved in $storageDisplayPath.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = onLinkFolder,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("onboarding_folder_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (safConnected) "Linked" else "Link Folder",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onRestore,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("onboarding_restore_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Restore", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
                restoreMessage?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Live Controls (Optional)", style = MaterialTheme.typography.titleMedium)
                PermissionActionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Live Notification Panel",
                    subtitle = "Log Rank & Kills directly from shade",
                    granted = notifGranted,
                    buttonTag = "onboarding_notif_permission_button",
                    onRequest = onRequestNotif
                )
                PermissionActionRow(
                    icon = Icons.Rounded.Layers,
                    title = "Dynamic Island / Live Pill (Optional)",
                    subtitle = "Optional floating pill — skip anytime, app works fully without it.",
                    granted = overlayGranted,
                    buttonTag = "onboarding_overlay_permission_button",
                    onRequest = onRequestOverlay
                )
                if (!overlayGranted) {
                    TextButton(onClick = onOpenAppInfo) {
                        Text(
                            "Switch locked? Open App Info → ⋮ → Allow restricted settings",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Text(
                    "Both Live Mode controls are optional. You can enable, skip, or customize them later in Settings.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DefaultInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp))
    }
}

@Composable
private fun PermissionActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonTag: String,
    onRequest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            FilledTonalButton(onClick = onRequest, modifier = Modifier.testTag(buttonTag)) {
                Text("Allow")
            }
        } else {
            Text(
                "Ready",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
