package app.rakhsh.downloader.ui.settings

import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.rakhsh.downloader.AppContainer
import app.rakhsh.downloader.R
import app.rakhsh.downloader.data.prefs.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                        title = stringResource(R.string.pref_speed_limit),
                        description = stringResource(R.string.pref_speed_limit_desc),
                        value = settings.speedLimitKbps / 1024f,
                        range = 0f..20f,
                        steps = 19,
                        valueLabel = if (settings.speedLimitKbps == 0) {
                            "∞"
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
                        onChange = viewModel::setWifiOnly,
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_smart_split),
                        description = stringResource(R.string.pref_smart_split_desc),
                        checked = settings.smartSplit,
                        onChange = viewModel::setSmartSplit,
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_appearance)) {
                    ThemeRow(selected = settings.themeMode, onSelect = viewModel::setTheme)
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_dynamic_color),
                        description = stringResource(R.string.pref_dynamic_color_desc),
                        checked = settings.dynamicColor,
                        onChange = viewModel::setDynamicColor,
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_amoled),
                        description = stringResource(R.string.pref_amoled_desc),
                        checked = settings.amoled,
                        onChange = viewModel::setAmoled,
                    )
                }
            }

            item {
                SettingsCard(title = stringResource(R.string.section_notifications)) {
                    SwitchRow(
                        title = stringResource(R.string.pref_notify),
                        description = null,
                        checked = settings.notifyProgress,
                        onChange = viewModel::setNotify,
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_vibrate),
                        description = null,
                        checked = settings.vibrate,
                        onChange = viewModel::setVibrate,
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_sound),
                        description = null,
                        checked = settings.sound,
                        onChange = viewModel::setSound,
                    )
                    HorizontalDivider()
                    SwitchRow(
                        title = stringResource(R.string.pref_clipboard),
                        description = stringResource(R.string.pref_clipboard_desc),
                        checked = settings.clipboardPrompt,
                        onChange = viewModel::setClipboard,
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
                    AboutCard(container)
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

@Composable
private fun ThemeRow(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val options = listOf(
        ThemeMode.SYSTEM to R.string.pref_theme_system,
        ThemeMode.LIGHT to R.string.pref_theme_light,
        ThemeMode.DARK to R.string.pref_theme_dark,
    )

    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(R.string.pref_theme), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (mode, label) ->
                FilterChip(
                    selected = selected == mode,
                    onClick = { onSelect(mode) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
    }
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
private fun AboutCard(container: AppContainer) {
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
        }
    }
}
