package app.rakhsh.downloader.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rakhsh.downloader.R
import app.rakhsh.downloader.data.model.DownloadItem
import app.rakhsh.downloader.data.model.DownloadStatus
import app.rakhsh.downloader.util.formatBytes
import app.rakhsh.downloader.util.formatEta
import app.rakhsh.downloader.util.formatSpeed

@Composable
fun DownloadRow(
    item: DownloadItem,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onDeleteWithFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen),
        color = scheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryBadge(item.category)
            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = statusLine(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == DownloadStatus.FAILED) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.status != DownloadStatus.COMPLETED) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { item.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (item.status == DownloadStatus.PAUSED) scheme.outline else scheme.primary,
                        trackColor = scheme.surfaceVariant,
                    )
                }
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                        tint = scheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    when (item.status) {
                        DownloadStatus.CONNECTING, DownloadStatus.DOWNLOADING -> {
                            MenuItem(stringResource(R.string.action_pause)) {
                                menuOpen = false
                                onPause()
                            }
                            MenuItem(stringResource(R.string.action_cancel)) {
                                menuOpen = false
                                onCancel()
                            }
                        }

                        DownloadStatus.QUEUED -> {
                            MenuItem(stringResource(R.string.action_cancel)) {
                                menuOpen = false
                                onCancel()
                            }
                        }

                        DownloadStatus.PAUSED -> {
                            MenuItem(stringResource(R.string.action_resume)) {
                                menuOpen = false
                                onResume()
                            }
                            MenuItem(stringResource(R.string.action_delete)) {
                                menuOpen = false
                                onDelete()
                            }
                        }

                        DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                            MenuItem(stringResource(R.string.action_retry)) {
                                menuOpen = false
                                onRetry()
                            }
                            MenuItem(stringResource(R.string.action_delete)) {
                                menuOpen = false
                                onDelete()
                            }
                        }

                        DownloadStatus.COMPLETED -> {
                            MenuItem(stringResource(R.string.action_delete)) {
                                menuOpen = false
                                onDelete()
                            }
                            MenuItem(stringResource(R.string.action_delete_file)) {
                                menuOpen = false
                                onDeleteWithFile()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick)
}

@Composable
private fun statusLine(item: DownloadItem): String {
    return when (item.status) {
        DownloadStatus.QUEUED -> stringResource(R.string.status_queued)
        DownloadStatus.CONNECTING -> stringResource(R.string.status_connecting)
        DownloadStatus.DOWNLOADING -> {
            val eta = formatEta(item.total - item.downloaded, item.speedBps)
            val etaLabel = if (eta != null) " · ${stringResource(R.string.eta_left, eta)}" else ""
            val sizeLabel = if (item.total > 0) " · ${formatBytes(item.total)}" else ""
            "${formatSpeed(item.speedBps)}$etaLabel$sizeLabel"
        }

        DownloadStatus.PAUSED -> {
            val totalLabel = if (item.total > 0) " / ${formatBytes(item.total)}" else ""
            "${stringResource(R.string.status_paused)} · ${formatBytes(item.downloaded)}$totalLabel"
        }

        DownloadStatus.COMPLETED ->
            "${formatBytes(item.total)} · ${stringResource(R.string.status_completed)}"

        DownloadStatus.FAILED -> item.errorMessage ?: stringResource(R.string.status_failed)
        DownloadStatus.CANCELED -> stringResource(R.string.status_canceled)
    }
}
