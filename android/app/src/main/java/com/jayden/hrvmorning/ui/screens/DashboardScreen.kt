package com.jayden.hrvmorning.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jayden.hrvmorning.data.db.HRVReading
import com.jayden.hrvmorning.data.db.Readiness
import com.jayden.hrvmorning.hrv.BaselineCalculator
import com.jayden.hrvmorning.hrv.BaselineStats
import com.jayden.hrvmorning.ui.components.CopyRmssdButton
import com.jayden.hrvmorning.ui.components.HRVTrendChart
import com.jayden.hrvmorning.ui.components.ReadinessIndicator
import com.jayden.hrvmorning.ui.theme.readinessColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onStartMeasurement: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModelFactory(LocalContext.current))
) {
    val todayReading by viewModel.todayReading.collectAsState()
    val recentReadings by viewModel.recentReadings.collectAsState()
    val baseline by viewModel.baseline.collectAsState()
    val obsidianConfigured by viewModel.obsidianConfigured.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Morning HRV") },
                actions = {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(Icons.Default.History, contentDescription = "History")
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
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
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (todayReading != null) {
                TodayReadingContent(
                    reading = todayReading!!,
                    baseline = baseline,
                    recentReadings = recentReadings,
                    obsidianConfigured = obsidianConfigured,
                    onStartMeasurement = onStartMeasurement
                )
            } else {
                NoReadingContent(
                    recentReadings = recentReadings,
                    baseline = baseline,
                    onStartMeasurement = onStartMeasurement
                )
            }
        }
    }
}

@Composable
private fun TodayReadingContent(
    reading: HRVReading,
    baseline: BaselineStats?,
    recentReadings: List<HRVReading>,
    obsidianConfigured: Boolean,
    onStartMeasurement: () -> Unit
) {
    val readiness = Readiness.fromString(reading.readiness)
    val comparison = baseline?.let { BaselineCalculator.calculateComparison(reading.rmssd, it) }

    // Readiness Indicator
    ReadinessIndicator(
        readiness = readiness,
        modifier = Modifier.padding(vertical = 16.dp)
    )

    Spacer(modifier = Modifier.height(24.dp))

    // RMSSD Display - Large for groggy morning viewing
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

    // ln(RMSSD)
    Text(
        text = "ln(RMSSD): ${reading.lnRmssd}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(16.dp))

    // Resting HR
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.FavoriteBorder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Resting HR: ${reading.meanHR.toInt()} bpm",
            style = MaterialTheme.typography.bodyLarge
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    // Stats Card
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Comparison to baseline
            if (comparison != null) {
                Text(
                    text = "Today vs 7-day avg: ${comparison.formatString()}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))
            }

            // 7-day stats
            if (baseline != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "7-day avg",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${baseline.rollingAvg7d} ms",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "7-day CV",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${baseline.cv}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Trend Chart
    if (recentReadings.size >= 3) {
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
                    text = "7-Day Trend",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                HRVTrendChart(
                    readings = recentReadings.take(7),
                    baseline = baseline
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Copy Button
    CopyRmssdButton(
        rmssd = reading.rmssd,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(12.dp))

    // Start New Measurement Button
    Button(
        onClick = onStartMeasurement,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Icon(Icons.Default.PlayArrow, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Start New Measurement")
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Obsidian status
    Text(
        text = if (reading.savedToObsidian) {
            "✓ Saved to Obsidian"
        } else if (obsidianConfigured) {
            "⚠ Not saved to Obsidian"
        } else {
            "⚠ Obsidian vault not configured"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun NoReadingContent(
    recentReadings: List<HRVReading>,
    baseline: BaselineStats?,
    onStartMeasurement: () -> Unit
) {
    Spacer(modifier = Modifier.height(48.dp))

    Text(
        text = "No reading today",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Take your morning HRV measurement to see your readiness",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )

    Spacer(modifier = Modifier.height(48.dp))

    // Start Measurement Button - Large and prominent
    Button(
        onClick = onStartMeasurement,
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Icon(
            Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Start Morning Measurement",
            style = MaterialTheme.typography.titleLarge
        )
    }

    Spacer(modifier = Modifier.height(32.dp))

    // Show recent trend if available
    if (recentReadings.size >= 3) {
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
                    text = "Recent Trend",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                HRVTrendChart(
                    readings = recentReadings.take(7),
                    baseline = baseline
                )

                if (baseline != null) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "7-day avg: ${baseline.rollingAvg7d} ms",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "CV: ${baseline.cv}%",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
