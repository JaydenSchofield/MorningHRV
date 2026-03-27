package com.jayden.hrvmorning.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import com.jayden.hrvmorning.export.ShareExporter
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.BaselineStats
import com.jayden.hrvmorning.ui.components.CopyRmssdButton
import com.jayden.hrvmorning.ui.components.ReadinessIndicator
import com.jayden.hrvmorning.ui.theme.readinessColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    readingId: Long,
    onDone: () -> Unit,
    viewModel: ResultsViewModel = viewModel(factory = ResultsViewModelFactory(LocalContext.current, readingId))
) {
    val reading by viewModel.reading.collectAsState()
    val baseline by viewModel.baseline.collectAsState()
    val context = LocalContext.current

    // Trigger haptic feedback when results appear
    LaunchedEffect(reading) {
        if (reading != null) {
            triggerHapticFeedback(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Results") }
            )
        }
    ) { padding ->
        if (reading == null) {
            // Loading state
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Loading...")
            }
        } else {
            ResultsContent(
                reading = reading!!,
                baseline = baseline,
                onNotesChanged = { notes -> viewModel.updateNotes(notes) },
                onShare = { viewModel.shareReading(context) },
                onDone = onDone,
                modifier = Modifier.padding(padding)
            )
        }
    }
}

@Composable
private fun ResultsContent(
    reading: HRVReading,
    baseline: BaselineStats?,
    onNotesChanged: (String) -> Unit,
    onShare: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val readiness = Readiness.fromString(reading.readiness)
    val comparison = baseline?.let { BaselineCalculator.calculateComparison(reading.rmssd, it) }
    var notes by remember { mutableStateOf(reading.notes) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Readiness Indicator
        ReadinessIndicator(
            readiness = readiness,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // RMSSD Display
        Text(
            text = reading.rmssd.toString(),
            style = MaterialTheme.typography.displayLarge,
            color = readinessColor(readiness),
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "ms",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Comparison
        if (comparison != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "vs 7-day avg: ${comparison.formatString()}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Metrics Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                MetricRow("RMSSD", "${reading.rmssd} ms", bold = true)
                MetricRow("ln(RMSSD)", reading.lnRmssd.toString())
                MetricRow("SDNN", "${reading.sdnn} ms")
                MetricRow("Mean HR", "${reading.meanHR.toInt()} bpm")
                MetricRow("Mean RR", "${reading.meanRR} ms")
                MetricRow("pNN50", "${reading.pnn50}%")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quality Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Signal quality",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${reading.validSamples}/${reading.totalSamples} samples",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "${reading.qualityPercent}%",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            reading.qualityPercent >= 90 -> MaterialTheme.colorScheme.primary
                            reading.qualityPercent >= 70 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Duration: ${reading.durationSeconds / 60} minutes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Notes field
        OutlinedTextField(
            value = notes,
            onValueChange = {
                notes = it
                onNotesChanged(it)
            },
            label = { Text("Notes (optional)") },
            placeholder = { Text("e.g., poor sleep, travel, race tomorrow") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Copy Button
        CopyRmssdButton(
            rmssd = reading.rmssd,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Share Button
        OutlinedButton(
            onClick = onShare,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share Results")
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Done Button
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Check, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Done")
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Obsidian status
        if (reading.savedToObsidian) {
            Text(
                text = "✓ Saved to Obsidian",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}

private fun triggerHapticFeedback(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(100)
    }
}
