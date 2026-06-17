package com.jayden.hrvmorning.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jayden.hrvmorning.data.db.Readiness
import com.jayden.hrvmorning.ui.theme.ReadinessAmber
import com.jayden.hrvmorning.ui.theme.ReadinessGreen
import com.jayden.hrvmorning.ui.theme.ReadinessRed
import com.jayden.hrvmorning.ui.theme.readinessColor

@Composable
fun ReadinessIndicator(
    readiness: Readiness,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true
) {
    val color by animateColorAsState(
        targetValue = readinessColor(readiness),
        animationSpec = tween(300),
        label = "readiness_color"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Traffic Light
        Surface(
            modifier = Modifier
                .shadow(8.dp, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TrafficLight(
                    color = ReadinessGreen,
                    isActive = readiness == Readiness.GREEN
                )
                TrafficLight(
                    color = ReadinessAmber,
                    isActive = readiness == Readiness.AMBER
                )
                TrafficLight(
                    color = ReadinessRed,
                    isActive = readiness == Readiness.RED
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = when (readiness) {
                    Readiness.GREEN -> "Train as planned"
                    Readiness.AMBER -> "Proceed with awareness"
                    Readiness.RED -> "Back off, swap for easy/rest"
                },
                style = MaterialTheme.typography.titleMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TrafficLight(
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.2f,
        animationSpec = tween(300),
        label = "light_alpha"
    )

    Box(
        modifier = modifier
            .size(40.dp)
            .alpha(alpha)
            .shadow(if (isActive) 4.dp else 0.dp, CircleShape)
            .background(color, CircleShape)
    )
}

@Composable
fun ReadinessIndicatorCompact(
    readiness: Readiness,
    modifier: Modifier = Modifier
) {
    val color = readinessColor(readiness)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, CircleShape)
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = when (readiness) {
                Readiness.GREEN -> "Green"
                Readiness.AMBER -> "Amber"
                Readiness.RED -> "Red"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}
