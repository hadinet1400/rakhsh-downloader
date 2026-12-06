package ir.rakhsh.dl.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.prefs.AccentColor
import ir.rakhsh.dl.data.prefs.SortOrder
import ir.rakhsh.dl.data.prefs.SpeedPreset
import ir.rakhsh.dl.data.prefs.ThemeMode
import ir.rakhsh.dl.data.prefs.UserAgentMode
import ir.rakhsh.dl.util.formatBytes
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer) {
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container) } },
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var uaDialog by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val message = runCatching { container.backup.exportTo(uri) }
                .fold(
                    onSuccess = { count ->
                        context.getString(R.string.backup_export_done, count)
                    },
                    onFailure = { context.getString(R.string.backup_failed) },
                )
            busy = false
            snackbar.showSnackbar(message)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val message = runCatching { container.backup.importFrom(uri) }
                .fold(
                    onSuccess = { summary ->
                        context.getString(
                            R.string.backup_import_done,
                            summary.queued,
                            summary.skipped,
                        )
                    },
                    onFailure = { context.getString(R.string.backup_failed) },
                )
            busy = false
            snackbar.showSnackbar(message)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tab_settings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PresetCard(
                    settings = settings,
                    onPick = { viewModel.applyPreset(it) },
                )
            }

            item {
                SettingsCard(title = stringResource(R.string.section_download)) {
                    SliderRow(
                        title = stringResource(R.string.pref_max_concurrent),
                        description = stringResource(R.string.pref_max_concurrent_desc),
                        value = settings.maxConcurrent.toFloat(),
                        range = 1f..5f,
                        steps = 3,
                        valueLabel = settings.maxConcurrent.toString(),
                        onChange = { viewModel.setMaxConcurrent(it.roundToInt()) },
                    )
                    HorizontalDivider()
                    SliderRow(
                        title = stringResource(R.string.pref_connections),
                        description = stringResource(R.string.pref_connections_desc),
                        value = settings.connectionsPerDownload.toFloat(),
                        range = 1f..32f,
                        steps = 30,
                        valueLabel = settings.connectionsPerDownload.toString(),
                        onChange = { viewModel.setConnections(it.roundToInt()) },
                    )
                    HorizontalDivider()
                    SliderRow(
                        title = stringResource(R.string.pref_retry),
                        description = stringResource(R.string.pref_retry_desc),
                        value = settings.retryAttempts.toFloat(),
                        range = 0f..8f,
                        steps = 7,
                        valueLabel = settings.retryAttempts.toString(),
                        onChange = { viewModel.setRetryAttempts(it.roundToInt()) },
                    )
                    HorizontalDivider()
                    SliderRow(
                        title = stringResource(R.string.pref_buffer),
                        description = stringResource(R.string.pref_buffer_desc),
                        value = settings.bufferSizeKb.toFloat(),
                        range = 16f..256f,
                        steps = 14,
                        valueLabel = "${settings.bufferSizeKb} KB",
                        onChange = { viewModel.setBufferSizeKb((it / 16).roundToInt() * 16) },
                    )
                    HorizontalDivider()
                    SliderRow(
                        title = stringResource(R.string.pref_speed_limit),
                        description = stringResource(R.string.pref_speed_limit_desc),
                        value = settings.speedLimitKbps / 1024f,
                        range = 0f..20f,
                        steps = 19,
                        valueLabel = if (settings.speedLimitKbps == 0) {
                            stringResource(R.string.unlimited)
                        } else {
                            "${settings.speedLimitKbps / 1024} MB/s"
                        },
                        onChange = { viewModel.setSpeedLimit((it * 1024).roundToInt()) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_wifi_only),
                        description = stringResource(R.string.pref_wifi_only_desc),
                        checked = settings.wifiOnly,
                        onChange = { viewModel.setWifiOnly(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_smart_split),
                        description = stringResource(R.string.pref_smart_split_desc),
                        checked = settings.smartSplit,
                        onChange = { viewModel.setSmartSplit(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_auto_resume),
                        description = stringResource(R.string.pref_auto_resume_desc),
                        checked = settings.autoResume,
                        onChange = { viewModel.setAutoResume(it) },
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_list)) {
                    ChoiceRow(
                        title = stringResource(R.string.pref_sort),
                        options = SortOrder.entries.map { it to sortLabel(it) },
                        selected = settings.sortOrder,
                        onSelect = { viewModel.setSortOrder(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_compact),
                        description = stringResource(R.string.pref_compact_desc),
                        checked = settings.compactList,
                        onChange = { viewModel.setCompactList(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_confirm_delete),
                        description = stringResource(R.string.pref_confirm_delete_desc),
                        checked = settings.confirmDelete,
                        onChange = { viewModel.setConfirmDelete(it) },
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_appearance)) {
                    ChoiceRow(
                        title = stringResource(R.string.pref_theme),
                        options = listOf(
                            ThemeMode.SYSTEM to R.string.pref_theme_system,
                            ThemeMode.LIGHT to R.string.pref_theme_light,
                            ThemeMode.DARK to R.string.pref_theme_dark,
                        ),
                        selected = settings.themeMode,
                        onSelect = { viewModel.setTheme(it) },
                    )
                    HorizontalDivider()
                    AccentRow(
                        selected = settings.accent,
                        enabled = !settings.dynamicColor,
                        onSelect = { viewModel.setAccent(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_dynamic_color),
                        description = stringResource(R.string.pref_dynamic_color_desc),
                        checked = settings.dynamicColor,
                        onChange = { viewModel.setDynamicColor(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_amoled),
                        description = stringResource(R.string.pref_amoled_desc),
                        checked = settings.amoled,
                        onChange = { viewModel.setAmoled(it) },
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_notifications)) {
                    SwitchRow(
                        title = stringResource(R.string.pref_notify),
                        description = null,
                        checked = settings.notifyProgress,
                        onChange = { viewModel.setNotify(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_vibrate),
                        description = null,
                        checked = settings.vibrate,
                        onChange = { viewModel.setVibrate(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_sound),
                        description = null,
                        checked = settings.sound,
                        onChange = { viewModel.setSound(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_clipboard),
                        description = stringResource(R.string.pref_clipboard_desc),
                        checked = settings.clipboardPrompt,
                        onChange = { viewModel.setClipboard(it) },
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_open_after),
                        description = stringResource(R.string.pref_open_after_desc),
                        checked = settings.openAfterComplete,
                        onChange = { viewModel.setOpenAfterComplete(it) },
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_schedule)) {
                    SwitchRow(
                        title = stringResource(R.string.pref_schedule),
                        description = stringResource(R.string.pref_schedule_desc),
                        checked = settings.scheduleEnabled,
                        onChange = { viewModel.setScheduleEnabled(it) },
                    )
                    if (settings.scheduleEnabled) {
                        HorizontalDivider()
                        HourRow(
                            title = stringResource(R.string.pref_schedule_start),
                            hour = settings.scheduleStartHour,
                            onChange = { viewModel.setScheduleStart(it) },
                        )
                        HorizontalDivider()
                        HourRow(
                            title = stringResource(R.string.pref_schedule_end),
                            hour = settings.scheduleEndHour,
                            onChange = { viewModel.setScheduleEnd(it) },
                        )
                        HorizontalDivider()
                        SwitchRow(
                            title = stringResource(R.string.pref_charge_only),
                            description = stringResource(R.string.pref_charge_only_desc),
                            checked = settings.chargeOnly,
                            onChange = { viewModel.setChargeOnly(it) },
                        )
                    }
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_network)) {
                    ChoiceRow(
                        title = stringResource(R.string.pref_user_agent),
                        options = listOf(
                            UserAgentMode.DEFAULT to R.string.ua_default,
                            UserAgentMode.DESKTOP to R.string.ua_desktop,
                            UserAgentMode.CUSTOM to R.string.ua_custom,
                        ),
                        selected = settings.userAgentMode,
                        onSelect = { mode ->
                            if (mode == UserAgentMode.CUSTOM) uaDialog = true
                            viewModel.setUserAgentMode(mode)
                        },
                    )
                    if (settings.userAgentMode == UserAgentMode.CUSTOM) {
                        Text(
                            text = settings.customUserAgent.ifBlank { stringResource(R.string.ua_not_set) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                    HorizontalDivider()
                    InfoRow(
                        label = stringResource(R.string.pref_storage),
                        value = viewModel.storageLabel,
                    )
                    HorizontalDivider()
                    InfoRow(
                        label = stringResource(R.string.pref_free_space),
                        value = formatBytes(viewModel.freeSpaceBytes),
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_backup)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                exportLauncher.launch("rakhsh-backup.json")
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.backup_export))
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json")) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.backup_import))
                        }
                    }
                    Text(
                        text = stringResource(R.string.backup_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    )
                }
            }

            item { PlusCard() }
            item {
                Column {
                    Text(
                        text = stringResource(R.string.section_about),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                    )
                    AboutCard(onReset = { showReset = true })
                }
            }
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text(stringResource(R.string.reset_settings_title)) },
            text = { Text(stringResource(R.string.reset_settings_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showReset = false
                    viewModel.resetToDefaults()
                }) { Text(stringResource(R.string.reset_settings_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showReset = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (uaDialog) {
        UserAgentDialog(
            initial = settings.customUserAgent,
            onDismiss = { uaDialog = false },
            onSave = {
                viewModel.setCustomUserAgent(it)
                viewModel.setUserAgentMode(UserAgentMode.CUSTOM)
                uaDialog = false
            },
        )
    }
}

@Composable
private fun PresetCard(
    settings: ir.rakhsh.dl.data.prefs.AppSettings,
    onPick: (SpeedPreset) -> Unit,
) {
    val options = listOf(
        Triple(SpeedPreset.BATTERY, R.string.preset_battery, Icons.Filled.BatteryFull),
        Triple(SpeedPreset.BALANCED, R.string.preset_balanced, Icons.Filled.Tune),
        Triple(SpeedPreset.TURBO, R.string.preset_turbo, Icons.Filled.Speed),
    )

    Column {
        Text(
            text = stringResource(R.string.section_preset),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { (preset, label, icon) ->
                    val active = preset.matches(settings)
                    Surface(
                        onClick = { onPick(preset) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = { content() })
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A 24-hour picker that reads naturally right-to-left, with quick jumps by the hour. */
@Composable
private fun HourRow(title: String, hour: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onChange((hour + 23) % 24) }) {
            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.hour_less))
        }
        Text(
            text = formatHour(hour),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(64.dp),
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { onChange((hour + 1) % 24) }) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.hour_more))
        }
    }
}

private fun formatHour(hour: Int): String {
    val safe = hour.coerceIn(0, 23)
    return "%02d:00".format(safe)
}

@Composable
private fun SliderRow(
    title: String,
    description: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onChange(local) },
            valueRange = range,
            steps = steps,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        // Wrapping instead of squeezing: long Persian labels used to collapse into a column.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    label = {
                        Text(
                            text = stringResource(label),
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun AccentRow(
    selected: AccentColor,
    enabled: Boolean,
    onSelect: (AccentColor) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.pref_accent), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccentColor.entries.forEach { accent ->
                val color = accentPreview(accent)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = if (enabled) 1f else 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected == accent) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.9f)),
                        )
                    }
                }
            }
        }
        if (!enabled) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.pref_accent_disabled),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun accentPreview(accent: AccentColor): Color = when (accent) {
    AccentColor.BRAND -> Color(0xFF5B3DF5)
    AccentColor.OCEAN -> Color(0xFF0E7490)
    AccentColor.AMBER -> Color(0xFFB45309)
    AccentColor.FOREST -> Color(0xFF15803D)
}

private fun sortLabel(order: SortOrder): Int = when (order) {
    SortOrder.NEWEST -> R.string.sort_newest
    SortOrder.OLDEST -> R.string.sort_oldest
    SortOrder.NAME -> R.string.sort_name
    SortOrder.SIZE -> R.string.sort_size
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UserAgentDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ua_dialog_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.ua_dialog_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value.trim()) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun PlusCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.special_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            text = stringResource(R.string.special_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.special_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun AboutCard(onReset: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.1.0"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.about_version, version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_license),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_made_with),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            TextButton(onClick = onReset) {
                Text(
                    text = stringResource(R.string.reset_settings),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
