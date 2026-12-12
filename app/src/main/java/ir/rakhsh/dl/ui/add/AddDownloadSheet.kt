package ir.rakhsh.dl.ui.add

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.rakhsh.dl.AppContainer
import ir.rakhsh.dl.R
import ir.rakhsh.dl.data.model.Category
import ir.rakhsh.dl.ui.components.errorLabel
import ir.rakhsh.dl.util.extractLinks
import ir.rakhsh.dl.util.formatBytes
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDownloadSheet(
    container: AppContainer,
    initialUrl: String,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val viewModel: AddDownloadViewModel = viewModel(
        key = "add-sheet",
        factory = viewModelFactory { initializer { AddDownloadViewModel(container) } },
    )
    val inspection by viewModel.inspection.collectAsStateWithLifecycle()
    val duplicate by viewModel.duplicate.collectAsStateWithLifecycle()

    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var name by remember { mutableStateOf("") }
    var nameEdited by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(Category.OTHER) }
    var categoryEdited by remember { mutableStateOf(false) }
    var startNow by remember { mutableStateOf(false) }
    var limitMb by remember { mutableStateOf(0f) }
    var invalid by remember { mutableStateOf(false) }

    // As soon as a link looks complete, ask the server what it is — ADM's editor does this too.
    LaunchedEffect(url) {
        val trimmed = url.trim()
        nameEdited = false
        if (trimmed.startsWith("http")) {
            delay(350)
            viewModel.inspect(trimmed)
        }
    }

    // The name is known from the URL alone, so it appears before the server answers.
    LaunchedEffect(inspection.fileName) {
        val guessed = inspection.fileName ?: return@LaunchedEffect
        if (!nameEdited && name.isBlank()) name = guessed
        if (!categoryEdited) category = viewModel.guessCategory(guessed)
    }

    // The server answer can still correct the name, size and category.
    LaunchedEffect(inspection) {
        if (!inspection.hasResult) return@LaunchedEffect
        if (!nameEdited) {
            inspection.fileName?.let { name = it }
        }
        if (!categoryEdited) {
            category = viewModel.guessCategory(inspection.fileName)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.add_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    invalid = false
                    nameEdited = false
                    categoryEdited = false
                },
                label = { Text(stringResource(R.string.add_url_label)) },
                placeholder = { Text(stringResource(R.string.add_url_placeholder)) },
                singleLine = true,
                isError = invalid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                trailingIcon = {
                    IconButton(onClick = {
                        clipboard.getText()?.text?.let {
                            url = it.trim()
                            invalid = false
                            nameEdited = false
                            categoryEdited = false
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.ContentPaste,
                            contentDescription = stringResource(R.string.action_paste),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (invalid) {
                Text(
                    text = stringResource(R.string.toast_invalid_url),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            InspectionCard(inspection = inspection)

            if (duplicate) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.duplicate_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameEdited = true
                    if (!categoryEdited) category = viewModel.guessCategory(name)
                },
                label = { Text(stringResource(R.string.add_name_label)) },
                placeholder = { Text(stringResource(R.string.add_name_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.add_category),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Category.entries.forEach { option ->
                    FilterChip(
                        selected = category == option,
                        onClick = {
                            category = option
                            categoryEdited = true
                        },
                        label = { Text(categoryLabel(option)) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.add_speed_limit),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (limitMb == 0f) {
                        stringResource(R.string.unlimited)
                    } else {
                        "${limitMb.toInt()} MB/s"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = limitMb,
                onValueChange = { limitMb = it },
                valueRange = 0f..10f,
                steps = 9,
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.add_start_now),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.add_start_now_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = startNow, onCheckedChange = { startNow = it })
            }

            Spacer(Modifier.height(24.dp))

            val linkCount = remember(url) { extractLinks(url).size }

            Button(
                onClick = {
                    if (linkCount == 0) {
                        invalid = true
                        return@Button
                    }
                    viewModel.submit(
                        raw = url,
                        name = name,
                        category = category,
                        priority = startNow,
                        speedLimitKbps = (limitMb * 1024).toInt(),
                    )
                    onDismiss()
                },
                enabled = linkCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = if (linkCount > 1) {
                        stringResource(R.string.add_start_many, linkCount)
                    } else {
                        stringResource(R.string.add_start)
                    },
                )
            }
        }
    }
}

@Composable
private fun InspectionCard(inspection: LinkInspection) {
    val containerColor = when {
        inspection.errorCode != null -> MaterialTheme.colorScheme.errorContainer
        inspection.hasResult -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            when {
                inspection.inspecting -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.inspecting),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                inspection.errorCode != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = errorLabel(inspection.errorCode),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                inspection.hasResult -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = inspection.fileName ?: stringResource(R.string.inspect_no_name),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = {},
                            enabled = false,
                            label = {
                                Text(
                                    if (inspection.sizeBytes > 0) {
                                        formatBytes(inspection.sizeBytes)
                                    } else {
                                        stringResource(R.string.inspect_unknown_size)
                                    },
                                )
                            },
                        )
                        AssistChip(
                            onClick = {},
                            enabled = false,
                            label = {
                                Text(
                                    text = stringResource(
                                        if (inspection.resumeSupported) {
                                            R.string.inspect_resumable
                                        } else {
                                            R.string.inspect_single_stream
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }

                else -> {
                    Text(
                        text = stringResource(R.string.inspect_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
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
