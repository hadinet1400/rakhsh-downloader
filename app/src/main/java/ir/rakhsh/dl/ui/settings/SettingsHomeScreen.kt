package ir.rakhsh.dl.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.prefs.AppSettings
import ir.rakhsh.dl.data.prefs.SpeedPreset

/** Routes for the settings sub-pages; also used by the nav host. */
object SettingsRoutes {
    const val HOME = "settings"
    const val DOWNLOAD = "settings/download"
    const val APPEARANCE = "settings/appearance"
    const val NOTIFICATIONS = "settings/notifications"
    const val SCHEDULE = "settings/schedule"
    const val NETWORK = "settings/network"
    const val STORAGE = "settings/storage"
    const val BACKUP = "settings/backup"
    const val ABOUT = "settings/about"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHomeScreen(
    container: AppContainer,
    onOpen: (String) -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container) } },
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                PresetCard(settings = settings, onPick = viewModel::applyPreset)
            }

            item {
                SettingsCard(title = null) {
                    MenuRow(
                        title = stringResource(R.string.section_download),
                        summary = stringResource(
                            R.string.menu_download_summary,
                            settings.maxConcurrent,
                            settings.connectionsPerDownload,
                        ),
                        onClick = { onOpen(SettingsRoutes.DOWNLOAD) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_schedule),
                        summary = if (settings.scheduleEnabled) {
                            stringResource(
                                R.string.menu_schedule_on,
                                formatHour(settings.scheduleStartHour),
                                formatHour(settings.scheduleEndHour),
                            )
                        } else {
                            stringResource(R.string.menu_schedule_off)
                        },
                        onClick = { onOpen(SettingsRoutes.SCHEDULE) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_appearance),
                        summary = stringResource(R.string.menu_appearance_summary),
                        onClick = { onOpen(SettingsRoutes.APPEARANCE) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_notifications),
                        summary = stringResource(R.string.menu_notifications_summary),
                        onClick = { onOpen(SettingsRoutes.NOTIFICATIONS) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_network),
                        summary = stringResource(R.string.menu_network_summary),
                        onClick = { onOpen(SettingsRoutes.NETWORK) },
                    )
                }
            }

            item {
                SettingsCard(title = null) {
                    MenuRow(
                        title = stringResource(R.string.section_storage),
                        summary = viewModel.storageLabel,
                        onClick = { onOpen(SettingsRoutes.STORAGE) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_backup),
                        summary = stringResource(R.string.menu_backup_summary),
                        onClick = { onOpen(SettingsRoutes.BACKUP) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_about),
                        summary = stringResource(R.string.app_tagline),
                        onClick = { onOpen(SettingsRoutes.ABOUT) },
                    )
                }
            }

            item { PlusCard() }
        }
    }
}

@Composable
fun PresetCard(
    settings: AppSettings,
    onPick: (SpeedPreset) -> Unit,
) {
    val options = listOf(
        Triple(SpeedPreset.BATTERY, R.string.preset_battery, Icons.Filled.BatteryFull),
        Triple(SpeedPreset.BALANCED, R.string.preset_balanced, Icons.Filled.Speed),
        Triple(SpeedPreset.TURBO, R.string.preset_turbo, Icons.Filled.Tune),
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
                                modifier = Modifier.width(20.dp).height(20.dp),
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

/** Title bar shared by every sub-page, with a back arrow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        content = content,
    )
}
