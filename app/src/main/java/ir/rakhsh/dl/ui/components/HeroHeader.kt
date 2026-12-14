package ir.rakhsh.dl.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.rakhsh.dl.R
import ir.rakhsh.dl.util.formatBytes
import ir.rakhsh.dl.util.formatSpeed

/**
 * The status card at the top of the list.
 *
 * The three counts — downloading, queued, free space — sit in the first row, so the state of
 * the queue is the first thing the eye lands on. Below them, the live speed takes over while
 * something moves; otherwise the card simply repeats the free space in large type, with no
 * "idle" label to read.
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
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "heroProgress",
    )

    SoftCard(modifier = modifier) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            // Counts first: downloading, queued, free.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                HeroStat(
                    value = activeCount.toString(),
                    label = stringResource(R.string.hero_stat_active),
                    emphasized = activeCount > 0,
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    value = queuedCount.toString(),
                    label = stringResource(R.string.hero_stat_queued),
                    emphasized = queuedCount > 0,
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    value = formatBytes(freeSpaceBytes),
                    label = stringResource(R.string.hero_stat_free),
                    emphasized = false,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.outlineVariant),
            )
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(
                    icon = when {
                        waitingForSchedule -> Icons.Filled.Schedule
                        else -> Icons.Filled.Bolt
                    },
                    tint = scheme.primary,
                    background = scheme.primary.copy(alpha = 0.12f),
                    size = 40.dp,
                )
                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    if (busy && !pausedAll) {
                        Text(
                            text = formatSpeed(speedBps),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.hero_speed_caption),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = formatBytes(freeSpaceBytes),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = if (pausedAll && busy) {
                                stringResource(R.string.hero_paused)
                            } else {
                                stringResource(R.string.hero_free_caption)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                if (busy) {
                    Surface(
                        onClick = onTogglePause,
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (pausedAll) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = stringResource(
                                    if (pausedAll) R.string.action_resume_all else R.string.action_pause_all,
                                ),
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            if (busy && !pausedAll && progress > 0f) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStat(
    value: String,
    label: String,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (emphasized) scheme.primary.copy(alpha = 0.10f) else scheme.surfaceVariant.copy(alpha = 0.55f),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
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
            color = if (emphasized) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
