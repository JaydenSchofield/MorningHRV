package com.jayden.hrvmorning.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import com.jayden.hrvmorning.hrv.BaselineStats
import com.jayden.hrvmorning.ui.components.HRVCalendarView
import com.jayden.hrvmorning.ui.components.HRVTrendChart
import com.jayden.hrvmorning.ui.theme.readinessColor
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class HistoryViewMode {
    CALENDAR, LIST, TREND
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onNavigateBack: () -> Unit,
    onReadingClick: (Long) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModelFactory(LocalContext.current))
) {
    val readings by viewModel.allReadings.collectAsState()
    val baseline by viewModel.baseline.collectAsState()
    val context = LocalContext.current

    var viewMode by remember { mutableStateOf(HistoryViewMode.LIST) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        viewModel.exportCsv { success, message ->
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.Download, contentDescription = "Export CSV")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // View mode selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = viewMode == HistoryViewMode.LIST,
                    onClick = { viewMode = HistoryViewMode.LIST },
                    label = { Text("List") },
                    leadingIcon = {
                        Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
                FilterChip(
                    selected = viewMode == HistoryViewMode.CALENDAR,
                    onClick = { viewMode = HistoryViewMode.CALENDAR },
                    label = { Text("Calendar") },
                    leadingIcon = {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
                FilterChip(
                    selected = viewMode == HistoryViewMode.TREND,
                    onClick = { viewMode = HistoryViewMode.TREND },
                    label = { Text("Trend") },
                    leadingIcon = {
                        Icon(Icons.Default.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )
            }

            if (readings.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No HRV readings yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                when (viewMode) {
                    HistoryViewMode.LIST -> {
                        HistoryListView(
                            readings = readings,
                            onReadingClick = onReadingClick
                        )
                    }
                    HistoryViewMode.CALENDAR -> {
                        HistoryCalendarView(
                            readings = readings,
                            onDateClick = { date ->
                                readings.find { it.date == date }?.let { reading ->
                                    onReadingClick(reading.id)
                                }
                            }
                        )
                    }
                    HistoryViewMode.TREND -> {
                        HistoryTrendView(
                            readings = readings,
                            baseline = baseline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryListView(
    readings: List<HRVReading>,
    onReadingClick: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp)
    ) {
        items(readings) { reading ->
            ReadingListItem(
                reading = reading,
                onClick = { onReadingClick(reading.id) }
            )
        }
    }
}

@Composable
private fun ReadingListItem(
    reading: HRVReading,
    onClick: () -> Unit
) {
    val readiness = Readiness.fromString(reading.readiness)
    val timestamp = Instant.ofEpochMilli(reading.timestamp)
        .atZone(ZoneId.systemDefault())

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Readiness indicator
            Surface(
                modifier = Modifier.size(12.dp),
                shape = CircleShape,
                color = readinessColor(readiness)
            ) {}

            Spacer(modifier = Modifier.width(12.dp))

            // Date and time
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timestamp.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = timestamp.format(DateTimeFormatter.ofPattern("HH:mm")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // RMSSD
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${reading.rmssd} ms",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = readinessColor(readiness)
                )
                Text(
                    text = "${reading.meanHR.toInt()} bpm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HistoryCalendarView(
    readings: List<HRVReading>,
    onDateClick: (String) -> Unit
) {
    Column(
        modifier = Modifier.padding(16.dp)
    ) {
        HRVCalendarView(
            readings = readings,
            onDateClick = onDateClick
        )
    }
}

@Composable
private fun HistoryTrendView(
    readings: List<HRVReading>,
    baseline: BaselineStats?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // 7-day trend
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
                    readings = readings.take(7),
                    baseline = baseline
                )

                if (baseline != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Avg: ${baseline.rollingAvg7d} ms",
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

        Spacer(modifier = Modifier.height(16.dp))

        // 30-day trend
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
                    text = "30-Day Trend",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                HRVTrendChart(
                    readings = readings.take(30),
                    baseline = baseline,
                    modifier = Modifier.height(200.dp)
                )
            }
        }
    }
}
