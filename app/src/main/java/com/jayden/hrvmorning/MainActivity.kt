package com.jayden.hrvmorning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.jayden.hrvmorning.data.preferences.DarkMode
import com.jayden.hrvmorning.data.preferences.UserPreferences
import com.jayden.hrvmorning.ui.navigation.NavGraph
import com.jayden.hrvmorning.ui.navigation.Screen
import com.jayden.hrvmorning.ui.theme.MorningHRVTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val preferences = UserPreferences(this)

        // Check if launched from notification with start_measurement intent
        val startMeasurement = intent.getBooleanExtra("start_measurement", false)

        setContent {
            val darkMode by preferences.darkMode.collectAsState(initial = DarkMode.FOLLOW_SYSTEM)

            MorningHRVTheme(darkMode = darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavGraph(
                        navController = navController,
                        startDestination = if (startMeasurement) {
                            Screen.Measurement.route
                        } else {
                            Screen.Dashboard.route
                        }
                    )
                }
            }
        }
    }
}
