package com.example.focuslock2o.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.focuslock2o.R
import com.example.focuslock2o.domain.LimitPolicy
import com.example.focuslock2o.ui.theme.Indigo
import com.example.focuslock2o.ui.theme.IndigoDeep
import com.example.focuslock2o.ui.theme.Mint
import com.example.focuslock2o.ui.viewmodel.AppRow
import java.text.DateFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date

private val PRESET_MINUTES = listOf(15, 30, 60)
private val PRESET_BLOCKS = listOf(
    LimitPolicy.UNTIL_MIDNIGHT to "Until midnight",
    30 to "30 min",
    60 to "1 hour",
    120 to "2 hours"
)
private val CardShape = RoundedCornerShape(20.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    rows: List<AppRow>?,
    hasUsageAccess: Boolean,
    canDrawOverlays: Boolean,
    hasAccessibility: Boolean,
    onGrantUsageAccess: () -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantAccessibility: () -> Unit,
    onSetLimit: (packageName: String, minutes: Int, blockMinutes: Int) -> Unit,
    showSetupCard: Boolean,
    setupSteps: List<String>,
    onOpenSetupSettings: () -> Unit,
    onSetupDone: () -> Unit
) {
    var showHelp by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }
    var turningOff by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val ready = hasUsageAccess && canDrawOverlays && hasAccessibility

    val matches = rows.orEmpty().filter { it.app.appName.contains(query.trim(), ignoreCase = true) }
    val (limited, others) = matches.partition { it.rule != null }

    val appCard: @Composable (AppRow) -> Unit = { row ->
        val name = row.app.packageName
        AppCard(
            row = row,
            enabled = ready && !row.locked,
            onEdit = { editing = name },
            onSwitch = { on ->
                val rule = row.rule
                when {
                    !on -> turningOff = name
                    rule == null -> editing = name
                    // Cancels a pending "off".
                    else -> onSetLimit(name, rule.limitMinutes, rule.blockMinutes)
                }
            }
        )
    }

    Scaffold { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") { Header(rows.orEmpty()) }

            if (ready && showSetupCard) {
                item(key = "setup") {
                    SetupCard(setupSteps, onOpenSetupSettings, onSetupDone)
                }
            }

            when {
                !hasUsageAccess -> item(key = "usage") {
                    PermissionCard(
                        step = "Step 1 of 3",
                        title = "Allow usage access",
                        description = "This lets Focus Lock count how long each app is on " +
                            "screen. It stays on your phone.",
                        onClick = onGrantUsageAccess
                    )
                }

                !canDrawOverlays -> item(key = "overlay") {
                    PermissionCard(
                        step = "Step 2 of 3",
                        title = "Display over other apps",
                        description = "This lets Focus Lock show the block screen when your " +
                            "time is up.",
                        onClick = onGrantOverlay
                    )
                }

                !hasAccessibility -> item(key = "accessibility") {
                    PermissionCard(
                        step = "Step 3 of 3",
                        title = "Turn on Accessibility",
                        description = "Android then tells Focus Lock when you switch apps. It " +
                            "doesn't read your screen. If the switch is greyed out, open Focus " +
                            "Lock's app info and choose Allow restricted settings.",
                        onClick = onGrantAccessibility
                    )
                }
            }

            if (rows == null) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.padding(32.dp))
                    }
                }
            } else {
                item(key = "help") {
                    TextButton(onClick = { showHelp = true }) { Text("Blocking not working?") }
                }
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search apps") },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (limited.isNotEmpty()) {
                    item(key = "limited-title") { SectionTitle("Your limits") }
                    items(limited, key = { it.app.packageName }) { appCard(it) }
                }
                if (others.isNotEmpty()) {
                    item(key = "others-title") { SectionTitle("All apps") }
                    items(others, key = { it.app.packageName }) { appCard(it) }
                }
                if (matches.isEmpty()) {
                    item(key = "empty") {
                        Text("No apps match your search.", modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("Blocking not working?") },
            text = { SetupSteps(setupSteps) },
            confirmButton = {
                TextButton(onClick = onOpenSetupSettings) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { showHelp = false }) { Text("Close") } }
        )
    }

    rows?.firstOrNull { it.app.packageName == editing && !it.locked }?.let { row ->
        LimitSheet(
            row = row,
            onDismiss = { editing = null },
            onConfirm = { minutes, blockMinutes ->
                onSetLimit(row.app.packageName, minutes, blockMinutes)
                editing = null
            }
        )
    }

    rows?.firstOrNull { it.app.packageName == turningOff && !it.locked }?.let { row ->
        AlertDialog(
            onDismissRequest = { turningOff = null },
            title = { Text("Turn off ${row.app.appName} limit?") },
            text = { Text("The app will no longer be limited.") },
            confirmButton = {
                TextButton(onClick = {
                    onSetLimit(row.app.packageName, LimitPolicy.OFF, LimitPolicy.UNTIL_MIDNIGHT)
                    turningOff = null
                }) { Text("Turn off") }
            },
            dismissButton = { TextButton(onClick = { turningOff = null }) { Text("Keep it") } }
        )
    }
}

@Composable
private fun Header(rows: List<AppRow>) {
    val limits = rows.count { it.rule != null }
    val blocked = rows.count { it.blocked }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Indigo, IndigoDeep)))
            .padding(24.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_lock),
                    contentDescription = null,
                    tint = Mint,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Focus Lock",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(20.dp))
            Row {
                Stat(limits, if (limits == 1) "app limited" else "apps limited")
                Spacer(Modifier.width(40.dp))
                Stat(blocked, "blocked now")
            }
        }
    }
}

@Composable
private fun Stat(value: Int, label: String) {
    Column {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp)
    )
}

@Composable
private fun PermissionCard(step: String, title: String, description: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(step, style = MaterialTheme.typography.labelMedium)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onClick, modifier = Modifier.padding(top = 12.dp)) {
                Text("Allow")
            }
        }
    }
}

@Composable
private fun SetupCard(steps: List<String>, onOpenSettings: () -> Unit, onDone: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                "One more step for your phone",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            SetupSteps(steps)
            Row(modifier = Modifier.padding(top = 12.dp)) {
                Button(onClick = onOpenSettings) { Text("Open settings") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onDone) { Text("I've done it") }
            }
        }
    }
}

@Composable
private fun SetupSteps(steps: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Without these, blocked apps may still open. In Focus Lock's settings:",
            style = MaterialTheme.typography.bodyMedium
        )
        steps.forEachIndexed { index, step ->
            Text("${index + 1}. $step", style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "Names differ between phones. Then test with a 1 minute limit.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun AppCard(
    row: AppRow,
    enabled: Boolean,
    onEdit: () -> Unit,
    onSwitch: (Boolean) -> Unit
) {
    val rule = row.rule
    val used = row.usedMillis / 60_000
    val until = row.blockedUntil?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) }
    val status = when {
        rule == null -> "$used min today"
        row.blocked -> if (until != null) "Blocked until $until" else "Blocked until midnight"
        row.locked -> "Extra time after reboot, then blocked"
        else -> {
            val after = if (rule.blockMinutes == LimitPolicy.UNTIL_MIDNIGHT) "today"
            else "then ${rule.blockMinutes} min block"
            val change = when {
                rule.turnsOffLater -> " · turns off tomorrow"
                rule.pendingMinutes != null -> " · changes tomorrow"
                else -> ""
            }
            "$used of ${rule.limitMinutes} min, $after$change"
        }
    }
    val icon = rememberAppIcon(row.app.packageName)

    Card(
        onClick = onEdit,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        // A locked card must stay readable, so it keeps the normal colours.
        colors = CardDefaults.cardColors(
            containerColor = if (row.blocked) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceContainer,
            disabledContainerColor = if (row.blocked) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceContainer,
            disabledContentColor = if (row.blocked) MaterialTheme.colorScheme.onErrorContainer
            else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The space is kept while the icon loads, so the text doesn't jump.
                Box(modifier = Modifier.size(44.dp)) {
                    icon?.let {
                        Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = status, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = rule != null && !rule.turnsOffLater,
                    enabled = enabled,
                    onCheckedChange = onSwitch
                )
            }
            if (rule != null) {
                val progress = if (row.blocked) 1f
                else (row.usedMillis.toFloat() / LimitPolicy.minutes(rule.limitMinutes)).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (row.blocked) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .height(6.dp)
                )
            }
        }
    }
}

/** Loads an app's icon in the background, when its card first appears. */
@Composable
private fun rememberAppIcon(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(packageName).toBitmap().asImageBitmap()
            }.getOrNull()
        }
    }
    return icon
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LimitSheet(
    row: AppRow,
    onDismiss: () -> Unit,
    onConfirm: (minutes: Int, blockMinutes: Int) -> Unit
) {
    var text by remember { mutableStateOf((row.rule?.limitMinutes ?: 30).toString()) }
    var blockText by remember {
        mutableStateOf(row.rule?.blockMinutes?.takeIf { it > 0 }?.toString() ?: "")
    }
    val minutes = text.toIntOrNull()?.takeIf { it in 1..1440 }
    // An empty field means until midnight.
    val block = if (blockText.isEmpty()) LimitPolicy.UNTIL_MIDNIGHT
    else blockText.toIntOrNull()?.takeIf { it in 1..1440 }
    val usedMinutes = row.usedMillis / 60_000

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = row.app.appName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text("Already used: $usedMinutes min", style = MaterialTheme.typography.bodyMedium)

            Text("Time you can use it", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESET_MINUTES.forEach { preset ->
                    FilterChip(
                        selected = minutes == preset,
                        onClick = { text = preset.toString() },
                        label = { Text("$preset min") }
                    )
                }
            }
            MinutesField(text, { text = it }, "Minutes of use")

            Text("Then block it for", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESET_BLOCKS.forEach { (preset, label) ->
                    FilterChip(
                        selected = block == preset,
                        onClick = { blockText = if (preset > 0) preset.toString() else "" },
                        label = { Text(label) }
                    )
                }
            }
            MinutesField(blockText, { blockText = it }, "Minutes blocked (empty: midnight)")

            Text(
                text = when {
                    minutes != null && usedMinutes >= minutes ->
                        "You have already used this much, so the app will be blocked now."
                    row.rule != null -> "Changes apply now, until the time is used up."
                    else -> "Once the time is used up, you can't change this until the block ends."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { if (minutes != null && block != null) onConfirm(minutes, block) },
                enabled = minutes != null && block != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Save limit")
            }
        }
    }
}

@Composable
private fun MinutesField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(4)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}
