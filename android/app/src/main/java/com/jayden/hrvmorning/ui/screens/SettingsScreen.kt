package com.jayden.hrvmorning.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jayden.hrvmorning.data.preferences.DarkMode
import com.jayden.hrvmorning.data.preferences.ObsidianFileFormat
import com.jayden.hrvmorning.data.preferences.UserPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModelFactory(LocalContext.current))
) {
    val polarDeviceId by viewModel.polarDeviceId.collectAsState()
    val measurementDuration by viewModel.measurementDuration.collectAsState()
    val errorThreshold by viewModel.errorThreshold.collectAsState()
    val ppiMin by viewModel.ppiMin.collectAsState()
    val ppiMax by viewModel.ppiMax.collectAsState()
    val baselinePeriod by viewModel.baselinePeriod.collectAsState()
    val amberThreshold by viewModel.amberThreshold.collectAsState()
    val redThreshold by viewModel.redThreshold.collectAsState()
    val sdThreshold by viewModel.sdThreshold.collectAsState()
    val obsidianVaultUri by viewModel.obsidianVaultUri.collectAsState()
    val obsidianSubfolder by viewModel.obsidianSubfolder.collectAsState()
    val obsidianFileFormat by viewModel.obsidianFileFormat.collectAsState()
    val reminderEnabled by viewModel.reminderEnabled.collectAsState()
    val reminderHour by viewModel.reminderHour.collectAsState()
    val reminderMinute by viewModel.reminderMinute.collectAsState()
    val darkMode by viewModel.darkMode.collectAsState()
    val healthConnectEnabled by viewModel.healthConnectEnabled.collectAsState()
    val agentSyncEnabled by viewModel.agentSyncEnabled.collectAsState()
    val agentSyncFolderUri by viewModel.agentSyncFolderUri.collectAsState()
    val obsidianSyncState by viewModel.obsidianSyncState.collectAsState()

    val context = LocalContext.current

    val vaultPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.setObsidianVaultUri(it.toString())
        }
    }

    val agentSyncFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.setAgentSyncFolderUri(it.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Polar Device Section
            SettingsSection(title = "Polar Device") {
                SettingsItem(
                    title = "Device ID",
                    subtitle = polarDeviceId ?: "Not connected",
                    onClick = { viewModel.clearPolarDeviceId() },
                    trailing = {
                        if (polarDeviceId != null) {
                            TextButton(onClick = { viewModel.clearPolarDeviceId() }) {
                                Text("Clear")
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Measurement Settings Section
            SettingsSection(title = "Measurement") {
                DurationSelector(
                    currentDuration = measurementDuration,
                    onDurationSelected = { viewModel.setMeasurementDuration(it) }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SliderSetting(
                    title = "Error threshold",
                    value = errorThreshold.toFloat(),
                    valueRange = 10f..100f,
                    steps = 8,
                    valueLabel = "${errorThreshold}ms",
                    onValueChange = { viewModel.setErrorThreshold(it.toInt()) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Baseline Settings Section
            SettingsSection(title = "Baseline") {
                BaselinePeriodSelector(
                    currentPeriod = baselinePeriod,
                    onPeriodSelected = { viewModel.setBaselinePeriod(it) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Readiness Thresholds Section
            SettingsSection(title = "Readiness Thresholds") {
                SliderSetting(
                    title = "Days below for amber",
                    value = amberThreshold.toFloat(),
                    valueRange = 1f..5f,
                    steps = 3,
                    valueLabel = "$amberThreshold day${if (amberThreshold > 1) "s" else ""}",
                    onValueChange = { viewModel.setAmberThreshold(it.toInt()) }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SliderSetting(
                    title = "Days below for red",
                    value = redThreshold.toFloat(),
                    valueRange = 1f..5f,
                    steps = 3,
                    valueLabel = "$redThreshold day${if (redThreshold > 1) "s" else ""}",
                    onValueChange = { viewModel.setRedThreshold(it.toInt()) }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SliderSetting(
                    title = "SD multiplier for significantly below",
                    value = sdThreshold.toFloat(),
                    valueRange = 0.5f..2.5f,
                    steps = 7,
                    valueLabel = "${String.format("%.1f", sdThreshold)} SD",
                    onValueChange = { viewModel.setSdThreshold(it.toDouble()) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Obsidian Settings Section
            SettingsSection(title = "Obsidian Integration") {
                SettingsItem(
                    title = "Vault folder",
                    subtitle = if (obsidianVaultUri != null) "Configured" else "Not configured",
                    onClick = { vaultPickerLauncher.launch(null) },
                    trailing = {
                        Icon(Icons.Default.Folder, contentDescription = null)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = obsidianSubfolder,
                    onValueChange = { viewModel.setObsidianSubfolder(it) },
                    label = { Text("HRV subfolder") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                FileFormatSelector(
                    currentFormat = obsidianFileFormat,
                    onFormatSelected = { viewModel.setObsidianFileFormat(it) }
                )

                if (obsidianVaultUri != null) {
                    Spacer(modifier = Modifier.height(16.dp))

                    HorizontalDivider()

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Sync Historical Data",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Export all existing HRV readings to Obsidian",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    when (val state = obsidianSyncState) {
                        is SyncState.Idle -> {
                            Button(
                                onClick = { viewModel.syncHistoricalDataToObsidian() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sync All Readings to Obsidian")
                            }
                        }
                        is SyncState.InProgress -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Syncing: ${state.current} / ${state.total}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    CircularProgressIndicator(
                                        modifier = Modifier.width(24.dp).height(24.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { state.current.toFloat() / state.total.toFloat() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        is SyncState.Success -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "✓ Successfully synced ${state.count} readings",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(
                                    onClick = { viewModel.resetObsidianSyncState() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Done")
                                }
                            }
                        }
                        is SyncState.Error -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Error: ${state.message}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(
                                        onClick = { viewModel.resetObsidianSyncState() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = { viewModel.syncHistoricalDataToObsidian() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Morning Reminder Section
            SettingsSection(title = "Morning Reminder") {
                SwitchSetting(
                    title = "Enabled",
                    checked = reminderEnabled,
                    onCheckedChange = { viewModel.setReminderEnabled(it) }
                )

                if (reminderEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))

                    TimePickerSetting(
                        hour = reminderHour,
                        minute = reminderMinute,
                        onTimeSelected = { h, m -> viewModel.setReminderTime(h, m) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Appearance Section
            SettingsSection(title = "Appearance") {
                DarkModeSelector(
                    currentMode = darkMode,
                    onModeSelected = { viewModel.setDarkMode(it) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Health Connect Section
            SettingsSection(title = "Health Connect") {
                SwitchSetting(
                    title = "Sync to Health Connect",
                    subtitle = "Write HRV and resting HR to Health Connect",
                    checked = healthConnectEnabled,
                    onCheckedChange = { viewModel.setHealthConnectEnabled(it) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Agent Sync Section (for AI agents like Openclaw)
            SettingsSection(title = "AI Agent Sync") {
                Text(
                    text = "Sync HRV data for AI agent consumption (e.g., Openclaw morning briefings)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                SettingsItem(
                    title = "Sync folder",
                    subtitle = if (agentSyncFolderUri != null) "Configured" else "Select folder (e.g., Obsidian/Triathlon/Training)",
                    onClick = { agentSyncFolderPickerLauncher.launch(null) },
                    trailing = {
                        Icon(Icons.Default.Folder, contentDescription = null)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                SwitchSetting(
                    title = "Enable agent sync",
                    subtitle = "Creates hrv_data.md in HRV subfolder after each measurement",
                    checked = agentSyncEnabled,
                    onCheckedChange = { viewModel.setAgentSyncEnabled(it) }
                )

                if (agentSyncEnabled && agentSyncFolderUri != null) {
                    Spacer(modifier = Modifier.height(12.dp))

                    TextButton(
                        onClick = { viewModel.syncAgentDataNow() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sync Now")
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsItem(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SliderSetting(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurationSelector(
    currentDuration: Int,
    onDurationSelected: (Int) -> Unit
) {
    val options = listOf(60, 120, 180, 300)
    val labels = listOf("1 minute", "2 minutes", "3 minutes", "5 minutes")
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = labels[options.indexOf(currentDuration).coerceAtLeast(0)],
            onValueChange = {},
            readOnly = true,
            label = { Text("Duration") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, duration ->
                DropdownMenuItem(
                    text = { Text(labels[index]) },
                    onClick = {
                        onDurationSelected(duration)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BaselinePeriodSelector(
    currentPeriod: Int,
    onPeriodSelected: (Int) -> Unit
) {
    val options = listOf(7, 14, 30)
    val labels = listOf("7 days", "14 days", "30 days")
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = labels[options.indexOf(currentPeriod).coerceAtLeast(0)],
            onValueChange = {},
            readOnly = true,
            label = { Text("Baseline period") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, period ->
                DropdownMenuItem(
                    text = { Text(labels[index]) },
                    onClick = {
                        onPeriodSelected(period)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileFormatSelector(
    currentFormat: ObsidianFileFormat,
    onFormatSelected: (ObsidianFileFormat) -> Unit
) {
    val options = ObsidianFileFormat.entries
    val labels = listOf("Individual files", "Append to daily note")
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = labels[options.indexOf(currentFormat).coerceAtLeast(0)],
            onValueChange = {},
            readOnly = true,
            label = { Text("File format") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, format ->
                DropdownMenuItem(
                    text = { Text(labels[index]) },
                    onClick = {
                        onFormatSelected(format)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DarkModeSelector(
    currentMode: DarkMode,
    onModeSelected: (DarkMode) -> Unit
) {
    val options = DarkMode.entries
    val labels = listOf("Follow system", "Always dark", "Always light")
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = labels[options.indexOf(currentMode).coerceAtLeast(0)],
            onValueChange = {},
            readOnly = true,
            label = { Text("Dark mode") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, mode ->
                DropdownMenuItem(
                    text = { Text(labels[index]) },
                    onClick = {
                        onModeSelected(mode)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TimePickerSetting(
    hour: Int,
    minute: Int,
    onTimeSelected: (Int, Int) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableIntStateOf(hour) }
    var selectedMinute by remember { mutableIntStateOf(minute) }

    SettingsItem(
        title = "Reminder time",
        subtitle = String.format("%02d:%02d", hour, minute),
        onClick = { showDialog = true }
    )

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Set reminder time") },
            text = {
                Column {
                    Text("Hour: $selectedHour")
                    Slider(
                        value = selectedHour.toFloat(),
                        onValueChange = { selectedHour = it.toInt() },
                        valueRange = 0f..23f,
                        steps = 22
                    )

                    Text("Minute: ${String.format("%02d", selectedMinute)}")
                    Slider(
                        value = selectedMinute.toFloat(),
                        onValueChange = { selectedMinute = it.toInt() },
                        valueRange = 0f..59f,
                        steps = 58
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onTimeSelected(selectedHour, selectedMinute)
                    showDialog = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
