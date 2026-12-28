package com.example.jarvis.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.jarvis.automation.ActivePlanState
import com.example.jarvis.automation.StepRunStatus
import com.example.jarvis.data.ConversationMessageEntity
import com.example.jarvis.launcher.InstalledAppInfo
import com.example.jarvis.security.PendingConfirmation
import com.example.jarvis.viewmodel.AmbiguousAppPrompt
import com.example.ui.theme.JetBrainsMonoFontFamily as ThemeMono
import com.example.ui.theme.LocalJarvisColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatusPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun ConversationBubble(
    message: ConversationMessageEntity,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == "user"
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    val context = LocalContext.current

    val badgeColor = when (message.statusBadge) {
        "VERIFIED", "GEMINI" -> ext.verified
        "FAILED", "ERROR" -> cs.error
        "SELECT APP", "PERMISSION", "ANALYZING" -> ext.warning
        "CANCELLED", "UNSUPPORTED" -> cs.onSurfaceVariant
        else -> cs.primary
    }

    val timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            color = if (isUser) cs.secondaryContainer else cs.surfaceContainer,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (isUser) cs.primary.copy(alpha = 0.35f) else ext.borderSubtle,
            ),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 0.96f),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isUser) "YOU" else "JARVIS X",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUser) cs.secondary else cs.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!message.statusBadge.isNullOrBlank()) {
                            StatusPill(text = message.statusBadge, accent = badgeColor)
                        }
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(6.dp))

                if (message.text.isEmpty() && !isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = cs.primary,
                        )
                        Text(
                            text = "Streaming response…",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                } else {
                    RichMessageContent(message.text)
                }

                if (!isUser && message.text.isNotBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = { onSpeak(message.text) },
                            modifier = Modifier.testTag("msg_speak_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Speak response",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Jarvis X", message.text))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("msg_copy_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy response",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RichMessageContent(rawText: String) {
    val cs = MaterialTheme.colorScheme
    val parts = rawText.split("```")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.forEachIndexed { index, part ->
            if (index % 2 == 1) {
                val lines = part.lines()
                val lang = lines.firstOrNull()?.trim().orEmpty()
                val code = if (lang.length <= 16 && lines.size > 1) {
                    lines.drop(1).joinToString("\n").trimEnd()
                } else {
                    part.trim()
                }
                Surface(
                    color = cs.surfaceContainerLowest,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, cs.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        if (lang.isNotBlank() && lang.length <= 16) {
                            Text(
                                text = lang.uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            text = code,
                            fontFamily = ThemeMono,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        )
                    }
                }
            } else {
                val trimmed = part.trim()
                if (trimmed.isNotBlank()) {
                    Text(
                        text = trimmed,
                        style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
fun ActivePlanCard(
    plan: ActivePlanState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current

    AnimatedVisibility(visible = plan.steps.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "ACTION PLAN • ${plan.intent.uppercase(Locale.ROOT)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.primary,
                    )
                    if (!plan.isFinished) {
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cancel_plan_button"),
                        ) {
                            Text("Cancel", color = cs.error)
                        }
                    }
                }
                plan.steps.forEach { step ->
                    val (icon, tint) = when (step.status) {
                        StepRunStatus.VERIFIED -> Icons.Rounded.CheckCircle to ext.verified
                        StepRunStatus.FAILED -> Icons.Rounded.ErrorOutline to cs.error
                        StepRunStatus.CANCELLED -> Icons.Rounded.Cancel to cs.onSurfaceVariant
                        StepRunStatus.AWAITING_CONFIRM -> Icons.Rounded.Security to ext.warning
                        StepRunStatus.RUNNING -> Icons.Rounded.HourglassTop to cs.primary
                        else -> Icons.Rounded.HourglassTop to cs.onSurfaceVariant
                    }
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = step.status.name,
                            tint = tint,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.toolCall.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface,
                                fontWeight = FontWeight.Medium,
                            )
                            if (step.resultDetail.isNotBlank()) {
                                Text(
                                    text = step.resultDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmbiguousAppPickerCard(
    prompt: AmbiguousAppPrompt,
    onSelect: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, tint = ext.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Which app for \"${prompt.query}\"?",
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss picker", modifier = Modifier.size(18.dp))
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                prompt.candidates.forEach { app ->
                    AssistChip(
                        onClick = { onSelect(app) },
                        label = { Text(app.label) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("ambiguous_app_${app.packageName}"),
                    )
                }
            }
        }
    }
}

@Composable
fun SensitiveConfirmationDialog(
    confirmation: PendingConfirmation,
    onConfirm: () -> Unit,
    onDeny: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalJarvisColors.current
    AlertDialog(
        onDismissRequest = onDeny,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = "Confirmation required",
                tint = if (confirmation.isDestructive) cs.error else ext.warning,
            )
        },
        title = {
            Text(confirmation.title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(confirmation.description, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (confirmation.isDestructive) cs.error else cs.primary,
                ),
                modifier = Modifier.testTag("confirm_sensitive_action"),
            ) {
                Text(confirmation.confirmLabel)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDeny,
                modifier = Modifier.testTag("deny_sensitive_action"),
            ) {
                Text("Cancel")
            }
        },
    )
}
