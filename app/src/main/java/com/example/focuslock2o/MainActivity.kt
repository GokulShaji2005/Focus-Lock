package com.example.focuslock2o

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.data.repository.AppRepository
import com.example.focuslock2o.service.AppLockService
import com.example.focuslock2o.ui.screens.HomeScreen
import com.example.focuslock2o.ui.theme.FocusLock2OTheme
import com.example.focuslock2o.ui.viewmodel.HomeViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val preferenceManager = PreferenceManager(applicationContext)
                val repository = AppRepository(applicationContext, preferenceManager)
                return HomeViewModel(repository) as T
            }
        }
    }

    private var isAccessibilityEnabled by mutableStateOf(false)
    private var isBatteryOptimized by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusLock2OTheme {
                val apps by viewModel.apps.collectAsState()
                HomeScreen(
                    apps = apps,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isBatteryOptimized = isBatteryOptimized,
                    onToggleLock = { selectedApp ->
                        viewModel.toggleAppLock(selectedApp)
                    },
                    onEnableAccessibility = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        startActivity(intent)
                    },
                    onDisableBatteryOptimization = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:$packageName")
                        }
                        startActivity(intent)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isAccessibilityEnabled = isAccessibilityServiceEnabled(this, AppLockService::class.java)
        isBatteryOptimized = isBatteryOptimizationEnabled(this)
    }

    private fun isAccessibilityServiceEnabled(context: Context, service: Class<*>): Boolean {
        val expectedComponentName = "${context.packageName}/${service.name}"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        if (enabledServices == null) return false
        val colonSplitter = TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServices)
        while (colonSplitter.hasNext()) {
            val componentName = colonSplitter.next()
            if (componentName.equals(expectedComponentName, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun isBatteryOptimizationEnabled(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return !powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }
}
