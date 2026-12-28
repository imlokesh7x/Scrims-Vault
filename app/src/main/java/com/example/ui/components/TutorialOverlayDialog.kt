package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private data class TutorialStep(
    val icon: ImageVector,
    val accent: Color,
    val badge: String,
    val title: String,
    val body: String,
    val tip: String
)

private val TutorialSteps = listOf(
    TutorialStep(
        icon = Icons.Rounded.CalendarMonth,
        accent = Color(0xFF0277BD),
        badge = "HOME CALENDAR",
        title = "Calendar-Organized Records",
        body = "Every record is organized in a calendar format. Tap any date to instantly and easily view the selected match performance.",
        tip = "Tip: Switch between Month Grid and Week Strip anytime."
    ),
    TutorialStep(
        icon = Icons.Rounded.DocumentScanner,
        accent = Color(0xFFE85A34),
        badge = "100% OFFLINE SCAN",
        title = "One-Click Batch Screenshot",
        body = "Create a lobby record and tap Batch Scan. Simply provide the match screenshot, and this feature will automatically fill in the match details and results—saving time quickly and effortlessly.",
        tip = "Tip: Review any highlighted rows before saving to lock in total squad kills, rank & position points."
    ),
    TutorialStep(
        icon = Icons.Rounded.FolderCopy,
        accent = Color(0xFFD97706),
        badge = "VAULT MANAGEMENT",
        title = "Vault Management",
        body = "Easily track all your records in a file-manager-style structure, or switch to the new sliding view to glide through Months, Dates, and Lobbies.",
        tip = "Tip: Every file is stored safely in Documents/FF_Scrim_Log."
    ),
    TutorialStep(
        icon = Icons.Rounded.PictureAsPdf,
        accent = Color(0xFF00796B),
        badge = "REPORTS & CLEANUP",
        title = "Reports & Smart Delete",
        body = "Export any record in PDF format and smart-delete any records—empty, old, yearly, or full archives—in just a couple of taps.",
        tip = "Tip: Smart Delete includes a 5-second Undo if you change your mind."
    ),
    TutorialStep(
        icon = Icons.Rounded.Layers,
        accent = Color(0xFF5E35B1),
        badge = "OPTIONAL FEATURE",
        title = "Live Mode & Dynamic Island",
        body = "Track matches from your notification shade or float a pill near your camera cutout. Dynamic Island is completely optional — skip it anytime!",
        tip = "Tip: Replay this tutorial anytime from Settings → Replay Tutorial."
    )
)

@Composable
fun TutorialOverlayDialog(
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { TutorialSteps.size })
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(30.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FfScrimLogLogo(size = 30.dp, cornerRadius = 10.dp)
                        Text(
                            "Quick Tour",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    TextButton(onClick = onFinish) { Text("Skip") }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val step = TutorialSteps[page]
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(step.accent.copy(alpha = 0.14f))
                                .border(1.2.dp, step.accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(step.icon, contentDescription = null, tint = step.accent, modifier = Modifier.size(36.dp))
                        }
                        Surface(
                            color = step.accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                step.badge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = step.accent
                            )
                        }
                        Text(
                            step.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            step.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                step.tip,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(TutorialSteps.size) { idx ->
                            val active = pagerState.currentPage == idx
                            val w by animateDpAsState(if (active) 22.dp else 7.dp, spring(), label = "tut_w")
                            val c by animateColorAsState(
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                label = "tut_c"
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = w, height = 7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(c)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pagerState.currentPage > 0) {
                            OutlinedButton(
                                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                                shape = CircleShape
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous", modifier = Modifier.size(16.dp))
                            }
                        }
                        val isLast = pagerState.currentPage == TutorialSteps.lastIndex
                        Button(
                            onClick = {
                                if (isLast) onFinish()
                                else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("tutorial_next_button")
                        ) {
                            Text(if (isLast) "Got It!" else "Next", fontWeight = FontWeight.Bold)
                            if (!isLast) {
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
