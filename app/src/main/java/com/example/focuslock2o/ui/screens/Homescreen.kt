package com.example.focuslock2o.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.focuslock2o.data.model.AppInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    apps: List<AppInfo>,
    isAccessibilityEnabled: Boolean,
    isBatteryOptimized: Boolean,
    onToggleLock: (AppInfo) -> Unit,
    onEnableAccessibility: () -> Unit,
    onDisableBatteryOptimization: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Focus Lock") }
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            if (!isAccessibilityEnabled) {
                StatusCard(
                    title = "Accessibility Service Required",
                    description = "To block apps, you must enable the Focus Lock accessibility service in your phone settings.",
                    buttonText = "Enable Now",
                    onClick = onEnableAccessibility
                )
            } else if (isBatteryOptimized) {
                StatusCard(
                    title = "Battery Optimization Active",
                    description = "Focus Lock may be killed in the background. Please disable battery optimization for better persistence.",
                    buttonText = "Disable Now",
                    onClick = onDisableBatteryOptimization
                )
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(apps) { app ->
                    AppListItem(
                        app = app,
                        onToggleLock = { onToggleLock(app) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
fun StatusCard(
    title: String,
    description: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(
                onClick = onClick,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
fun AppListItem(
    app: AppInfo,
    onToggleLock: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(
                text = app.appName,
                style = MaterialTheme.typography.bodyLarge
            )
        },
        supportingContent = {
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall
            )
        },
        leadingContent = {
            app.icon?.let { drawable ->
                Image(
                    bitmap = drawable.toBitmap().asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp)
                )
            }
        },
        trailingContent = {
            Switch(
                checked = app.isLocked,
                onCheckedChange = { onToggleLock() }
            )
        }
    )
}
