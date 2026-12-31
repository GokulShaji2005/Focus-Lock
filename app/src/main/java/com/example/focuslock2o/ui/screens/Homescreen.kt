package com.example.focuslock2o.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.focuslock2o.domain.LimitPolicy
import com.example.focuslock2o.ui.viewmodel.AppRow

private val PRESET_MINUTES = listOf(15, 30, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    rows: List<AppRow>?,
    hasUsageAccess: Boolean,
    canDrawOverlays: Boolean,
    hasNotifications: Boolean,
    onGrantUsageAccess: () -> Unit,
    onGrantOverlay: () -> Unit,
    onAllowNotifications: () -> Unit,
    onSetLimit: (packageName: String, minutes: Int) -> Unit
) {
    var editing by remember { mutableStateOf<String?>(null) }
    var turningOff by remember { mutableStateOf<String?>(null) }
    val ready = hasUsageAccess && canDrawOverlays

    Scaffold(
        topBar = { TopAppBar(title = { Text("Focus Lock") }) }
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues)) {
            when {
                !hasUsageAccess -> StatusCard(
                    title = "Usage access needed",
                    description = "Focus Lock uses it to count how long each app is on screen. " +
                        "It stays on your phone.",
                    buttonText = "Allow",
                    onClick = onGrantUsageAccess
                )

                !canDrawOverlays -> StatusCard(
                    title = "Display over other apps needed",
                    description = "Focus Lock uses it to show the block screen when your time is up.",
                    buttonText = "Allow",
                    onClick = onGrantOverlay
                )

                !hasNotifications -> StatusCard(
                    title = "Show the running notification",
                    description = "Optional. It tells you when Focus Lock is watching your limits.",
                    buttonText = "Allow",
                    onClick = onAllowNotifications
                )
            }

            if (rows == null) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(32.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(rows, key = { it.app.packageName }) { row ->
                        val name = row.app.packageName
                        AppListItem(
                            row = row,
                            enabled = ready && !row.locked,
                            onEdit = { editing = name },
                            onSwitch = { on ->
                                val rule = row.rule
                                when {
                                    !on -> turningOff = name
                                    rule == null -> editing = name
                                    // Cancels a pending "off".
                                    else -> onSetLimit(name, rule.limitMinutes)
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }

    rows?.firstOrNull { it.app.packageName == editing && !it.locked }?.let { row ->
        LimitDialog(
            row = row,
            onDismiss = { editing = null },
            onConfirm = { minutes ->
                onSetLimit(row.app.packageName, minutes)
                editing = null
            }
        )
    }

    rows?.firstOrNull { it.app.packageName == turningOff && !it.locked }?.let { row ->
        AlertDialog(
            onDismissRequest = { turningOff = null },
            title = { Text("Turn off ${row.app.appName} limit?") },
            text = { Text("It stays on for the rest of today and turns off at midnight.") },
            confirmButton = {
                TextButton(onClick = {
                    onSetLimit(row.app.packageName, LimitPolicy.OFF)
                    turningOff = null
                }) { Text("Turn off tomorrow") }
            },
            dismissButton = { TextButton(onClick = { turningOff = null }) { Text("Keep it") } }
        )
    }
}

@Composable
private fun LimitDialog(row: AppRow, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf((row.rule?.limitMinutes ?: 30).toString()) }
    val minutes = text.toIntOrNull()?.takeIf { it in 1..1440 }
    val usedMinutes = row.usedMillis / 60_000

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily limit for ${row.app.appName}") },
        text = {
            Column {
                Text("Used today: $usedMinutes min")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESET_MINUTES.forEach { preset ->
                        FilterChip(
                            selected = minutes == preset,
                            onClick = { text = preset.toString() },
                            label = { Text("$preset min") }
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(4) },
                    label = { Text("Minutes per day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        minutes != null && usedMinutes >= minutes ->
                            "You have already used this much, so the app will be blocked " +
                                "now until midnight."
                        row.rule != null && minutes != null && minutes > row.rule.limitMinutes ->
                            "A higher limit starts tomorrow."
                        else -> "Once the time is used up, you can't change this until midnight."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { minutes?.let(onConfirm) }, enabled = minutes != null) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
private fun AppListItem(
    row: AppRow,
    enabled: Boolean,
    onEdit: () -> Unit,
    onSwitch: (Boolean) -> Unit
) {
    val rule = row.rule
    val used = row.usedMillis / 60_000
    val status = when {
        rule == null -> "$used min today"
        row.blocked -> "Blocked until midnight"
        row.locked -> "Extra time after reboot, then blocked"
        rule.turnsOffLater -> "$used of ${rule.limitMinutes} min · turns off tomorrow"
        rule.pendingMinutes != null ->
            "$used of ${rule.limitMinutes} min · ${rule.pendingMinutes} min from tomorrow"
        else -> "$used of ${rule.limitMinutes} min today"
    }
    val icon = remember(row.app.packageName) { row.app.icon?.toBitmap()?.asImageBitmap() }

    ListItem(
        modifier = Modifier.clickable(enabled = enabled, onClick = onEdit),
        headlineContent = {
            Text(text = row.app.appName, style = MaterialTheme.typography.bodyLarge)
        },
        supportingContent = {
            Text(text = status, style = MaterialTheme.typography.bodySmall)
        },
        leadingContent = {
            icon?.let {
                Image(bitmap = it, contentDescription = null, modifier = Modifier.size(40.dp))
            }
        },
        trailingContent = {
            Switch(
                checked = rule != null && !rule.turnsOffLater,
                enabled = enabled,
                onCheckedChange = onSwitch
            )
        }
    )
}
