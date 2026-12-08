package ir.rakhsh.dl.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    const val SECURITY = "settings/security"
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
            item { IdentityHeader() }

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
                        icon = Icons.Filled.Tune, tint = Color(0xFF6C5CE7),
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
                        icon = Icons.Filled.Schedule, tint = Color(0xFFE17055),
                        onClick = { onOpen(SettingsRoutes.SCHEDULE) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_appearance),
                        summary = stringResource(R.string.menu_appearance_summary),
                        icon = Icons.Filled.Brush, tint = Color(0xFFE84393),
                        onClick = { onOpen(SettingsRoutes.APPEARANCE) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_notifications),
                        summary = stringResource(R.string.menu_notifications_summary),
                        icon = Icons.Filled.Notifications, tint = Color(0xFFF39C12),
                        onClick = { onOpen(SettingsRoutes.NOTIFICATIONS) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_network),
                        summary = stringResource(R.string.menu_network_summary),
                        icon = Icons.Filled.Wifi, tint = Color(0xFF00B894),
                        onClick = { onOpen(SettingsRoutes.NETWORK) },
                    )
                }
            }

            item {
                SettingsCard(title = null) {
                    MenuRow(
                        title = stringResource(R.string.section_security),
                        summary = stringResource(R.string.menu_security_summary),
                        icon = Icons.Filled.Security, tint = Color(0xFFD63031),
                        onClick = { onOpen(SettingsRoutes.SECURITY) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_storage),
                        summary = viewModel.storageLabel,
                        icon = Icons.Filled.Folder, tint = Color(0xFF0E7490),
                        onClick = { onOpen(SettingsRoutes.STORAGE) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_backup),
                        summary = stringResource(R.string.menu_backup_summary),
                        icon = Icons.Filled.CloudUpload, tint = Color(0xFF27AE60),
                        onClick = { onOpen(SettingsRoutes.BACKUP) },
                    )
                    HorizontalDivider()
                    MenuRow(
                        title = stringResource(R.string.section_about),
                        summary = stringResource(R.string.app_tagline),
                        icon = Icons.Filled.Info, tint = Color(0xFF636E72),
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

@Composable
private fun IdentityHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        androidx.compose.ui.graphics.lerp(
                            MaterialTheme.colorScheme.primary,
                            Color.Black,
                            0.32f,
                        ),
                    ),
                ),
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
