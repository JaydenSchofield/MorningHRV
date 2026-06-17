package com.jayden.hrvmorning.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jayden.hrvmorning.export.ClipboardExporter

@Composable
fun CopyRmssdButton(
    rmssd: Double,
    modifier: Modifier = Modifier,
    outlined: Boolean = false
) {
    val context = LocalContext.current
    val clipboardExporter = ClipboardExporter(context)

    val onClick = {
        val success = clipboardExporter.copyRmssdToClipboard(rmssd)
        if (success) {
            triggerHapticFeedback(context)
            Toast.makeText(
                context,
                "RMSSD copied — paste into TrainingPeaks metrics",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier
        ) {
            Icon(
                Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy for TrainingPeaks")
        }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(
                Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy for TrainingPeaks")
        }
    }
}

@Composable
fun CopyButton(
    text: String,
    label: String,
    toastMessage: String,
    modifier: Modifier = Modifier,
    outlined: Boolean = false
) {
    val context = LocalContext.current
    val clipboardExporter = ClipboardExporter(context)

    val onClick = {
        val success = clipboardExporter.copyTextToClipboard(label, text)
        if (success) {
            triggerHapticFeedback(context)
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
        }
    }

    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier
        ) {
            Icon(
                Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy RMSSD")
        }
    } else {
        Button(
            onClick = onClick,
            modifier = modifier
        ) {
            Icon(
                Icons.Default.ContentCopy,
                contentDescription = null,
                modifier = Modifier
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Copy RMSSD")
        }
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
        vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(50)
    }
}
