package ir.rakhsh.dl.ui.downloads

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.model.Category
import ir.rakhsh.dl.data.prefs.SortOrder
import ir.rakhsh.dl.ui.components.CategoryColors
import ir.rakhsh.dl.ui.components.DownloadRow
import ir.rakhsh.dl.ui.components.HeroHeader
import ir.rakhsh.dl.ui.components.EmptyState
import ir.rakhsh.dl.util.extractFirstUrl
import ir.rakhsh.dl.util.formatSpeed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    container: AppContainer,
    onOpenDetail: (Long) -> Unit,
    onAddClick: () -> Unit,
    onQuickPaste: (String) -> Unit = {},
) {
    val viewModel: DownloadsViewModel = viewModel(
        factory = viewModelFactory { initializer { DownloadsViewModel(container) } },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val undo by viewModel.undo.collectAsStateWithLifecycle()

    var searchActive by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val selection = remember { mutableStateListOf<Long>() }
    var selectionMode by remember { mutableStateOf(false) }
    var pendingDeleteFile by remember { mutableStateOf<Long?>(null) }

    val snackbar = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.toast_deleted)
    val undoLabel = stringResource(R.string.toast_undo)

    // Back leaves selection mode before it leaves the screen.
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selection.clear()
    }

    LaunchedEffect(undo) {
        if (undo == null) return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = deletedMessage,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = androidx.compose.material3.SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete() else viewModel.dismissUndo()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.selected_count, selection.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            selectionMode = false
                            selection.clear()
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                        }
                    },
                    actions = {
                        IconButton(
                            enabled = selection.isNotEmpty(),
                            onClick = {
                                val ids = selection.toList()
                                ids.forEach { viewModel.pause(it) }
                                selectionMode = false
                                selection.clear()
                            },
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.action_pause))
                        }
                        IconButton(
                            enabled = selection.isNotEmpty(),
                            onClick = {
                                val ids = selection.toList()
                                ids.forEach { viewModel.resume(it) }
                                selectionMode = false
                                selection.clear()
                            },
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.action_resume))
                        }
                        IconButton(
                            enabled = selection.isNotEmpty(),
                            onClick = {
                                val ids = selection.toList()
                                ids.forEach { viewModel.delete(it) }
                                selectionMode = false
                                selection.clear()
                            },
                        ) {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            } else if (searchActive) {
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::setQuery,
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            viewModel.setQuery("")
                            searchActive = false
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_close))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.tab_downloads),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (state.activeCount > 0) {
                                Text(
                                    text = buildString {
                                        append(stringResource(R.string.notif_summary_title, state.activeCount))
                                        if (state.totalSpeed > 0) {
                                            append(" · ")
                                            append(formatSpeed(state.totalSpeed))
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        if (state.activeCount > 0) {
                            IconButton(
                                onClick = {
                                    if (state.pausedAll) viewModel.resumeAll() else viewModel.pauseAll()
                                },
                            ) {
                                Icon(
                                    imageVector = if (state.pausedAll) {
                                        Icons.Filled.PlayArrow
                                    } else {
                                        Icons.Filled.Pause
                                    },
                                    contentDescription = stringResource(
                                        if (state.pausedAll) R.string.action_resume_all
                                        else R.string.action_pause_all,
                                    ),
                                )
                            }
                        }
                        IconButton(onClick = { searchActive = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        Box {
                            IconButton(onClick = { sortOpen = true }) {
                                Icon(Icons.Filled.Sort, contentDescription = stringResource(R.string.action_sort))
                            }
                            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                                SortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(sortLabel(order))) },
                                        leadingIcon = {
                                            if (state.sortOrder == order) {
                                                Icon(Icons.Filled.Check, contentDescription = null)
                                            }
                                        },
                                        onClick = {
                                            sortOpen = false
                                            viewModel.setSortOrder(order)
                                        },
                                    )
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                )
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_clear_completed)) },
                                    onClick = {
                                        menuOpen = false
                                        confirmClear = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_delete_all)) },
                                    onClick = {
                                        menuOpen = false
                                        confirmDeleteAll = true
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode) {
                Column(horizontalAlignment = Alignment.End) {
                    // Long-press skips the form entirely: the clipboard link is queued at once.
                    ExtendedFloatingActionButton(
                        onClick = onAddClick,
                        modifier = Modifier.combinedClickable(
                            onClick = onAddClick,
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val clip = clipboard.getText()?.text?.toString()
                                val link = extractFirstUrl(clip)
                                if (link != null) {
                                    onQuickPaste(link)
                                } else {
                                    onAddClick()
                                }
                            },
                        ),
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_add)) },
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            HeroHeader(
                activeCount = (state.activeCount - state.queuedCount).coerceAtLeast(0),
                speedBps = state.totalSpeed,
                queuedCount = state.queuedCount,
                completedCount = state.completedCount,
                completedBytes = state.completedBytes,
                progress = state.activeProgress,
                waitingForSchedule = state.waitingForSchedule,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            if (state.waitingForSchedule) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.schedule_waiting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            FilterRow(
                selected = state.filter,
                onSelect = viewModel::setFilter,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            if (state.categoryCounts.size > 1) {
                CategoryRow(
                    counts = state.categoryCounts,
                    selected = state.category,
                    onSelect = viewModel::setCategory,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            if (state.items.isEmpty() && !state.loading) {
                EmptyState(
                    title = stringResource(R.string.empty_title),
                    subtitle = stringResource(R.string.empty_subtitle),
                    actionLabel = stringResource(R.string.empty_cta),
                    onAction = onAddClick,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(if (state.compact) 6.dp else 10.dp),
                ) {
                    items(items = state.items, key = { it.id }) { item ->
                        DownloadRow(
                            modifier = Modifier.animateItem(),
                            item = item,
                            selected = selection.contains(item.id),
                            selecting = selectionMode,
                            onLongPress = {
                                if (selectionMode) {
                                    if (selection.contains(item.id)) selection.remove(item.id) else selection.add(item.id)
                                    if (selection.isEmpty()) selectionMode = false
                                } else {
                                    selectionMode = true
                                    selection.add(item.id)
                                }
                            },
                            onOpen = { onOpenDetail(item.id) },
                            onPause = { viewModel.pause(item.id) },
                            onResume = { viewModel.resume(item.id) },
                            onRetry = { viewModel.retry(item.id) },
                            onCancel = { viewModel.cancel(item.id) },
                            onDelete = { viewModel.delete(item.id) },
                            onDeleteWithFile = {
                                if (state.confirmDelete) {
                                    pendingDeleteFile = item.id
                                } else {
                                    viewModel.deleteWithFile(item.id)
                                }
                            },
                            compact = state.compact,
                        )
                    }
                }
            }
        }
    }

    if (pendingDeleteFile != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteFile = null },
            title = { Text(stringResource(R.string.action_delete_file)) },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteFile?.let { viewModel.deleteWithFile(it) }
                    pendingDeleteFile = null
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFile = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text(stringResource(R.string.delete_all_title)) },
            text = { Text(stringResource(R.string.delete_all_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    viewModel.deleteAll(deleteFiles = false)
                }) { Text(stringResource(R.string.clear_completed_rows)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmDeleteAll = false
                    viewModel.deleteAll(deleteFiles = true)
                }) { Text(stringResource(R.string.clear_completed_files)) }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_completed_title)) },
            text = { Text(stringResource(R.string.clear_completed_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearCompleted(deleteFiles = false)
                }) { Text(stringResource(R.string.clear_completed_rows)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearCompleted(deleteFiles = true)
                }) { Text(stringResource(R.string.clear_completed_files)) }
            },
        )
    }
}

private fun sortLabel(order: SortOrder): Int = when (order) {
    SortOrder.NEWEST -> R.string.sort_newest
    SortOrder.OLDEST -> R.string.sort_oldest
    SortOrder.NAME -> R.string.sort_name
    SortOrder.SIZE -> R.string.sort_size
}

@Composable
private fun FilterRow(
    selected: DownloadFilter,
    onSelect: (DownloadFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        DownloadFilter.ALL to R.string.filter_all,
        DownloadFilter.ACTIVE to R.string.filter_active,
        DownloadFilter.PAUSED to R.string.filter_paused,
        DownloadFilter.DONE to R.string.filter_done,
        DownloadFilter.FAILED to R.string.filter_failed,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (filter, label) ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

@Composable
private fun CategoryRow(
    counts: Map<Category, Int>,
    selected: Category?,
    onSelect: (Category?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        counts.entries
            .sortedByDescending { it.value }
            .forEach { (category, count) ->
                val color = CategoryColors.of(category)
                FilterChip(
                    selected = selected == category,
                    onClick = { onSelect(category) },
                    leadingIcon = {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                    },
                    label = { Text("${categoryLabel(category)} · $count") },
                )
            }
    }
}

@Composable
private fun categoryLabel(category: Category): String = when (category) {
    Category.VIDEO -> stringResource(R.string.category_video)
    Category.MUSIC -> stringResource(R.string.category_music)
    Category.IMAGE -> stringResource(R.string.category_image)
    Category.DOCUMENT -> stringResource(R.string.category_document)
    Category.ARCHIVE -> stringResource(R.string.category_archive)
    Category.APK -> stringResource(R.string.category_apk)
    Category.OTHER -> stringResource(R.string.category_other)
}
