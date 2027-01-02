package com.example.focuslock2o

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.data.repository.AppRepository
import com.example.focuslock2o.data.usage.UsageRepository
import com.example.focuslock2o.permissions.BackgroundSetup
import com.example.focuslock2o.permissions.Permissions
import com.example.focuslock2o.ui.screens.HomeScreen
import com.example.focuslock2o.ui.theme.FocusLock2OTheme
import com.example.focuslock2o.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(
                AppRepository(applicationContext),
                UsageRepository(applicationContext),
                PreferenceManager(applicationContext)
            ) as T
        }
    }

    private var hasUsageAccess by mutableStateOf(false)
    private var canDrawOverlays by mutableStateOf(false)
    private var hasAccessibility by mutableStateOf(false)

    private val setupPreferences by lazy { getSharedPreferences("setup", MODE_PRIVATE) }
    private var setupDone by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setupDone = setupPreferences.getBoolean("background_done", false)
        setContent {
            FocusLock2OTheme {
                val rows by viewModel.rows.collectAsState()
                HomeScreen(
                    rows = rows,
                    hasUsageAccess = hasUsageAccess,
                    canDrawOverlays = canDrawOverlays,
                    hasAccessibility = hasAccessibility,
                    onGrantUsageAccess = { startActivity(Permissions.usageAccessSettings()) },
                    onGrantOverlay = { startActivity(Permissions.overlaySettings(this)) },
                    onGrantAccessibility = { startActivity(Permissions.accessibilitySettings()) },
                    onSetLimit = { packageName, minutes, blockMinutes ->
                        viewModel.setLimit(packageName, minutes, blockMinutes)
                    },
                    showSetupCard = !setupDone && BackgroundSetup.isNeeded(Build.MANUFACTURER),
                    setupSteps = BackgroundSetup.steps(Build.MANUFACTURER),
                    onOpenSetupSettings = {
                        BackgroundSetup.openSettings(this, Build.MANUFACTURER)
                    },
                    onSetupDone = {
                        setupDone = true
                        setupPreferences.edit().putBoolean("background_done", true).apply()
                    }
                )
            }
        }

        // Keep the "used today" figures current while the screen is visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    viewModel.refreshUsage()
                    delay(5000)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasUsageAccess = Permissions.hasUsageAccess(this)
        canDrawOverlays = Permissions.canDrawOverlays(this)
        hasAccessibility = Permissions.hasAccessibility(this)
    }
}
