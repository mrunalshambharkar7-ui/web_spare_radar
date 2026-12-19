package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarTheme
import java.text.NumberFormat
import java.util.Locale

private val inrFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN"))

fun formatInr(amount: Long): String = "₹${inrFormat.format(amount)}"
fun formatInr(amount: Int): String = "₹${inrFormat.format(amount)}"

fun drawableForPartKey(imageKey: String): Int = when (imageKey.lowercase()) {
    "drive", "plc" -> R.drawable.img_part_drive
    "valve", "sensor" -> R.drawable.img_part_valve
    else -> R.drawable.img_part_bearing
}

fun categoryDisplay(cat: String): String = when (cat.lowercase()) {
    "all" -> "All"
    "bearing" -> "Bearing"
    "sensor" -> "Sensor"
    "belt" -> "V-Belt"
    "valve" -> "Valve"
    "drive" -> "VFD Drive"
    "plc" -> "PLC"
    else -> "Other"
}

@Composable
fun PartThumbnail(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
) {
    Image(
        painter = painterResource(drawableForPartKey(imageKey)),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
fun LanguageSelectorPill(
    currentLang: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf("en" to "EN", "hi" to "हि", "mr" to "म")
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { (code, label) ->
                val selected = code == currentLang
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent
                        )
                        .clickable { onSelect(code) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("lang_chip_$code"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun UrgencyBadge(urgency: String, strings: UiStrings) {
    val ext = RadarTheme.colors
    when (urgency) {
        "line_down" -> StatusPill(
            text = strings.urgencyLineDown,
            containerColor = ext.lineDownContainer,
            contentColor = ext.onLineDownContainer,
            icon = Icons.Rounded.Warning,
        )
        "today" -> StatusPill(
            text = strings.urgencyToday,
            containerColor = ext.warningContainer,
            contentColor = ext.onWarningContainer,
            icon = Icons.Rounded.Schedule,
        )
        else -> StatusPill(
            text = strings.urgencyThisWeek,
            containerColor = ext.successContainer,
            contentColor = ext.onSuccessContainer,
            icon = Icons.Rounded.CheckCircle,
        )
    }
}

@Composable
fun FreshnessBadge(freshnessState: String, ageDays: Long, strings: UiStrings) {
    val ext = RadarTheme.colors
    when (freshnessState) {
        "expired" -> StatusPill(
            text = "${strings.expiredLabel} (${ageDays}d)",
            containerColor = ext.lineDownContainer,
            contentColor = ext.onLineDownContainer,
            icon = Icons.Rounded.Warning,
        )
        "check_due" -> StatusPill(
            text = "${strings.checkDue} • ${ageDays}d",
            containerColor = ext.warningContainer,
            contentColor = ext.onWarningContainer,
            icon = Icons.Rounded.Schedule,
        )
        else -> StatusPill(
            text = "${strings.freshLabel} • ${ageDays}d",
            containerColor = ext.successContainer,
            contentColor = ext.onSuccessContainer,
            icon = Icons.Rounded.CheckCircle,
        )
    }
}

@Composable
fun VerifiedGstBadge(verified: Boolean = true) {
    if (!verified) return
    val ext = RadarTheme.colors
    StatusPill(
        text = "GST",
        containerColor = ext.successContainer,
        contentColor = ext.onSuccessContainer,
        icon = Icons.Rounded.Verified,
    )
}

@Composable
fun AnonymousBadge(strings: UiStrings) {
    StatusPill(
        text = strings.anonymousBadge,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        icon = Icons.Rounded.Shield,
    )
}

@Composable
fun RadarPulseDot(color: Color, size: Dp = 10.dp) {
    val transition = rememberInfiniteTransition(label = "radar_pulse")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_scale",
    )
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_alpha",
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size * 2)) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .background(color.copy(alpha = alpha))
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun MetricCard(
    label: String,
    value: String,
    targetNote: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = RadarTheme.colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
                maxLines = 1,
            )
            if (!targetNote.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = targetNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onAction() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = RadarTheme.colors.inkMuted,
            )
        }
    }
}
