package ir.rakhsh.dl.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.rakhsh.dl.R
import ir.rakhsh.dl.util.formatBytes
import ir.rakhsh.dl.util.formatSpeed

/**
 * The status card at the top of the list.
 *
 * It reads as one sentence, top to bottom: what is happening (a coloured dot and a label),
 * how fast, how far, and then the three numbers that matter — downloading, queued, free.
 * While the queue is quiet the speed block folds away, so nothing looks like it is running
 * when it is not; the free space simply takes the large type.
 */
@Composable
fun HeroHeader(
    activeCount: Int,
    queuedCount: Int,
    speedBps: Long,
    progress: Float,
    freeSpaceBytes: Long,
    pausedAll: Boolean,
    waitingForSchedule: Boolean,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val busy = activeCount > 0 || waitingForSchedule
    val running = busy && !pausedAll
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "heroProgress",
    )

    // A whisper of colour at the top so the card has a focal point without a heavy gradient.
    val wash = Brush.verticalGradient(
        listOf(
            scheme.primary.copy(alpha = 0.07f),
            scheme.surface,
        ),
    )

    SoftCard(modifier = modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(wash)
                .padding(horizontal = 18.dp, vertical = 15.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                waitingForSchedule -> scheme.tertiary
                                pausedAll && busy -> scheme.outline
                                busy -> scheme.primary
                                else -> scheme.primary.copy(alpha = 0.45f)
                            },
                        ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        waitingForSchedule -> stringResource(R.string.hero_waiting)
                        pausedAll && busy -> stringResource(R.string.hero_paused)
                        busy -> stringResource(R.string.hero_title_active)
                        else -> stringResource(R.string.hero_title_idle)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )

                AnimatedVisibility(
                    visible = busy,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                    Surface(
                        onClick = onTogglePause,
                        shape = CircleShape,
                        color = if (pausedAll) scheme.primary else scheme.primaryContainer,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (pausedAll) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = stringResource(
                                    if (pausedAll) R.string.action_resume_all else R.string.action_pause_all,
                                ),
                                tint = if (pausedAll) scheme.onPrimary else scheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = if (running) formatSpeed(speedBps) else formatBytes(freeSpaceBytes),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (running) scheme.primary else scheme.onSurface,
            )
            Text(
                text = if (running) {
                    stringResource(R.string.hero_speed_caption)
                } else if (pausedAll && busy) {
                    stringResource(R.string.hero_paused_caption)
                } else {
                    stringResource(R.string.hero_free_caption)
                },
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )

            AnimatedVisibility(visible = running && progress > 0f) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(scheme.primary.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(scheme.primary),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${(animatedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.outlineVariant),
            )
            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                HeroStat(
                    icon = Icons.Filled.Download,
                    value = activeCount.toString(),
                    label = stringResource(R.string.hero_stat_active),
                    emphasized = activeCount > 0,
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    icon = Icons.Filled.Schedule,
                    value = queuedCount.toString(),
                    label = stringResource(R.string.hero_stat_queued),
                    emphasized = queuedCount > 0,
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    icon = Icons.Filled.Storage,
                    value = formatBytes(freeSpaceBytes),
                    label = stringResource(R.string.hero_stat_free),
                    emphasized = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (emphasized) scheme.primary else scheme.onSurfaceVariant

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (emphasized) {
                    scheme.primary.copy(alpha = 0.10f)
                } else {
                    scheme.surfaceVariant.copy(alpha = 0.5f)
                },
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (emphasized) scheme.primary else scheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
            )
        }
    }
}
