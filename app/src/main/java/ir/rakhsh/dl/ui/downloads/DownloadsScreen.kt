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
import androidx.compose.foundation.lazy.stickyHeader
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SelectAll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.model.Category
import ir.rakhsh.dl.data.model.DownloadItem
import ir.rakhsh.dl.data.model.DownloadStatus
import ir.rakhsh.dl.data.prefs.SortOrder
import ir.rakhsh.dl.ui.components.CategoryColors
import ir.rakhsh.dl.ui.components.DeleteDownloadDialog
import ir.rakhsh.dl.ui.components.DownloadRow
import ir.rakhsh.dl.ui.components.HeroHeader
import ir.rakhsh.dl.ui.components.IconTile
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
    val messageRes by viewModel.message.collectAsStateWithLifecycle()
    val finished by viewModel.justFinished.collectAsStateWithLifecycle()

    var searchActive by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val selection = remember { mutableStateListOf<Long>() }
    var selectionMode by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingBulkDelete by remember { mutableStateOf<List<Long>?>(null) }

    // The free-space figure only changes when a file lands, so keying it on the finished count
    // avoids hitting the file system on every progress tick.
    val freeSpace = remember(state.completedCount) { container.storage.freeSpaceBytes() }

    val snackbar = remember { SnackbarHostState() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // A download that was just added belongs at the top of the screen, not only at the top
    // of the list: scroll there once, without fighting the user afterwards.
    val newestId = state.items.maxOfOrNull { it.id }
    var seenNewest by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(newestId) {
        val current = newestId ?: return@LaunchedEffect
        val previous = seenNewest
        seenNewest = current
        if (previous != null && current > previous) {
            listState.animateScrollToItem(0)
        }
    }
    val deletedMessage = stringResource(R.string.toast_deleted)
    val undoLabel = stringResource(R.string.toast_undo)

    // Back leaves selection mode before it leaves the screen.
    BackHandler(enabled = selectionMode) {
        selectionMode = false
        selection.clear()
    }

    val openLabel = stringResource(R.string.action_open)

    // The system notification lives at the top of the screen and is easy to miss, so a
    // finished download also shows up here with a one-tap open.
    LaunchedEffect(finished) {
        val done = finished ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = context.getString(R.string.toast_finished, done.fileName),
            actionLabel = openLabel,
            withDismissAction = true,
            duration = androidx.compose.material3.SnackbarDuration.Long,
        )
        viewModel.dismissFinished()
        if (result == SnackbarResult.ActionPerformed) viewModel.openFile(done.id)
    }

    LaunchedEffect(messageRes) {
        val res = messageRes ?: return@LaunchedEffect
        snackbar.showSnackbar(context.getString(res))
        viewModel.dismissMessage()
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
                            onClick = {
                                val visibleIds = state.items.map { it.id }
                                if (selection.size == visibleIds.size) {
                                    selection.clear()
                                } else {
                                    selection.clear()
                                    selection.addAll(visibleIds)
                                }
                            },
                        ) {
                            Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.action_select_all))
                        }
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
                                pendingBulkDelete = selection.toList()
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(
                                icon = Icons.Filled.Download,
                                tint = MaterialTheme.colorScheme.primary,
                                size = 36.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (state.activeCount > 0) {
                                        buildString {
                                            append(
                                                stringResource(
                                                    R.string.notif_summary_title,
                                                    state.activeCount,
                                                ),
                                            )
                                            if (state.totalSpeed > 0) {
                                                append(" · ")
                                                append(formatSpeed(state.totalSpeed))
                                            }
                                        }
                                    } else {
                                        stringResource(R.string.tab_downloads)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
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
                                    text = { Text(stringResource(R.string.action_open_download_folder)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                    },
                                    onClick = {
                                        menuOpen = false
                                        scope.launch { openDownloadFolder(context, container) }
                                    },
                                )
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
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        text = {
                            Text(
                                text = stringResource(R.string.action_add),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                    )
                }
            }
        },
    ) { padding ->
        val archiveOnly = state.filter == DownloadFilter.ALL && state.completedCount > 0
        val showEmpty = state.items.isEmpty() && !state.loading && !archiveOnly

        // One list for the whole page: the status card scrolls away with the rows, and the
        // filters stay pinned under the title. Nothing jumps when the content changes.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(if (state.compact) 6.dp else 10.dp),
        ) {
            if (!selectionMode) {
                item(key = "hero") {
                    HeroHeader(
                        activeCount = (state.activeCount - state.queuedCount).coerceAtLeast(0),
                        queuedCount = state.queuedCount,
                        speedBps = state.totalSpeed,
                        progress = state.activeProgress,
                        freeSpaceBytes = freeSpace,
                        pausedAll = state.pausedAll,
                        waitingForSchedule = state.waitingForSchedule,
                        onTogglePause = {
                            if (state.pausedAll) viewModel.resumeAll() else viewModel.pauseAll()
                        },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
                    )
                }
            }

            if (state.waitingForSchedule && !selectionMode) {
                item(key = "schedule") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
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
            }

            if (!selectionMode) {
                stickyHeader(key = "filters") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background),
                    ) {
                        FilterRow(
                            selected = state.filter,
                            counts = state.filterCounts,
                            onSelect = viewModel::setFilter,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                        if (state.categoryCounts.size > 1) {
                            CategoryRow(
                                counts = state.categoryCounts,
                                selected = state.category,
                                onSelect = viewModel::setCategory,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }
                }
            }

            if (showEmpty) {
                item(key = "empty") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                    ) {
                        val emptyTitle = when (state.filter) {
                            DownloadFilter.ACTIVE -> R.string.empty_active_title
                            DownloadFilter.PAUSED -> R.string.empty_paused_title
                            DownloadFilter.FAILED -> R.string.empty_failed_title
                            DownloadFilter.ALL -> R.string.empty_title
                        }
                        val emptySubtitle = when (state.filter) {
                            DownloadFilter.ACTIVE -> R.string.empty_active_subtitle
                            DownloadFilter.PAUSED -> R.string.empty_paused_subtitle
                            DownloadFilter.FAILED -> R.string.empty_failed_subtitle
                            DownloadFilter.ALL -> R.string.empty_subtitle
                        }
                        EmptyState(
                            title = stringResource(emptyTitle),
                            subtitle = stringResource(emptySubtitle),
                            actionLabel = stringResource(R.string.empty_cta),
                            onAction = onAddClick,
                        )
                    }
                }
            } else {
                // The archive control sits above the rows, where the eye starts.
                if (state.filter == DownloadFilter.ALL && state.completedCount > 0) {
                    item(key = "finished-toggle") {
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            FinishedToggle(
                                count = state.completedCount,
                                shown = state.showCompleted,
                                onClick = viewModel::toggleShowCompleted,
                            )
                        }
                    }
                }

                items(items = state.items, key = { it.id }) { item ->
                    DownloadRow(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .animateItem(),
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
                        onDelete = { pendingDelete = item },
                        onRedownload = { viewModel.redownload(item) },
                        onOpenFile = {
                            if (item.status == DownloadStatus.COMPLETED) {
                                viewModel.openFile(item.id)
                            }
                        },
                        onShowInFolder = { viewModel.showInFolder(item.id) },
                        compact = state.compact,
                    )
                }
            }
        }
    }

    pendingBulkDelete?.let { ids ->
        AlertDialog(
            onDismissRequest = { pendingBulkDelete = null },
            shape = RoundedCornerShape(26.dp),
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_bulk_body, ids.size)) },
            confirmButton = {
                TextButton(onClick = {
                    ids.forEach { viewModel.delete(it) }
                    pendingBulkDelete = null
                    selectionMode = false
                    selection.clear()
                }) { Text(stringResource(R.string.delete_row_only)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    ids.forEach { viewModel.deleteWithFile(it) }
                    pendingBulkDelete = null
                    selectionMode = false
                    selection.clear()
                }) {
                    Text(
                        text = stringResource(R.string.delete_with_file),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
    }

    pendingDelete?.let { item ->
        DeleteDownloadDialog(
            fileName = item.fileName,
            hasFile = item.status == DownloadStatus.COMPLETED,
            onDismiss = { pendingDelete = null },
            onRowOnly = {
                pendingDelete = null
                viewModel.delete(item.id)
            },
            onWithFile = {
                pendingDelete = null
                viewModel.deleteWithFile(item.id)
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
    counts: Map<DownloadFilter, Int>,
    onSelect: (DownloadFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Finished downloads are not a tab any more; they live folded under the list.
    val options = listOf(
        DownloadFilter.ALL to R.string.filter_all,
        DownloadFilter.ACTIVE to R.string.filter_active,
        DownloadFilter.PAUSED to R.string.filter_paused,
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
            val count = counts[filter] ?: 0
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                shape = CircleShape,
                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected == filter,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                label = {
                    Text(
                        text = if (count > 0) {
                            stringResource(R.string.filter_with_count, stringResource(label), count)
                        } else {
                            stringResource(label)
                        },
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

/** One quiet row that unfolds the archive instead of giving it a tab of its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinishedToggle(count: Int, shown: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (shown) {
                    stringResource(R.string.finished_header, count)
                } else {
                    stringResource(R.string.show_finished, count)
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (shown) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

/**
 * Opens the folder where downloads are saved, in the system file manager. A user-picked SAF
 * tree wins; otherwise the Downloads/<folder> path is handed to DocumentsUI.
 */
private suspend fun openDownloadFolder(context: android.content.Context, container: AppContainer) {
    val settings = container.settings.settings.first()

    val opened = runCatching {
        val intent = if (settings.downloadTreeUri.isNotBlank()) {
            val treeUri = android.net.Uri.parse(settings.downloadTreeUri)
            val docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
            android.content.Intent(android.content.Intent.ACTION_VIEW)
                .setDataAndType(
                    android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                    "vnd.android.document/directory",
                )
        } else {
            val folder = settings.downloadFolder.ifBlank { "Rakhsh" }
            android.content.Intent(android.content.Intent.ACTION_VIEW)
                .setDataAndType(
                    android.provider.DocumentsContract.buildDocumentUri(
                        "com.android.externalstorage.documents",
                        "primary:Download/$folder",
                    ),
                    "vnd.android.document/directory",
                )
        }
        context.startActivity(
            intent.addFlags(
                android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            ),
        )
    }.isSuccess

    if (!opened) {
        // A launcher without a directory handler: fall back to the plain Downloads root.
        runCatching {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(
                        android.provider.DocumentsContract.buildDocumentUri(
                            "com.android.externalstorage.documents",
                            "primary:Download",
                        ),
                        "vnd.android.document/directory",
                    )
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
