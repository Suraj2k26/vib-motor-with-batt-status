package com.vibcontrol

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Battery0Bar
import androidx.compose.material.icons.outlined.Battery2Bar
import androidx.compose.material.icons.outlined.Battery3Bar
import androidx.compose.material.icons.outlined.Battery5Bar
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DensitySmall
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val Teal500  = Color(0xFF1D9E75)
private val Teal600  = Color(0xFF0F6E56)
private val Teal50   = Color(0xFFE1F5EE)
private val Teal100  = Color(0xFF9FE1CB)
private val Red400   = Color(0xFFE24B4A)
private val Amber400 = Color(0xFFBA7517)
private val Blue500  = Color(0xFF2196F3)
private val Blue50   = Color(0xFFE3F2FD)
private val Gray50   = Color(0xFFF8F9FA)
private val Gray200  = Color(0xFFE9ECEF)
private val Gray500  = Color(0xFF6C757D)

private val VibTheme = lightColorScheme(
    primary = Teal500, onPrimary = Color.White,
    primaryContainer = Teal50, onPrimaryContainer = Teal600,
    surface = Color.White, onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Gray50, onSurfaceVariant = Gray500,
    outline = Gray200, background = Color(0xFFF5F7F6), onBackground = Color(0xFF1C1B1F),
)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val enableBtLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.all { it }) vm.bleManager.startScan()
        else vm.bleManager.onLog?.invoke("Bluetooth permissions denied", BleManager.LogLevel.ERROR)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = VibTheme) {
                val state by vm.state.collectAsStateWithLifecycle()
                AppShell(state = state, vm = vm,
                    onConnect = { connectFlow() },
                    onDisconnect = { vm.bleManager.disconnect() })
            }
        }
    }

    private fun connectFlow() {
        val bt = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (bt == null || !bt.isEnabled) { enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); return }
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_FINE_LOCATION)
        permLauncher.launch(perms)
    }
}

@Composable
fun AppShell(state: UiState, vm: MainViewModel, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { BottomNav(current = state.screen, isPlaying = state.isPlaying, onNav = vm::navigate) }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (state.screen) {
                Screen.HOME     -> HomeScreen(state, vm, onConnect, onDisconnect)
                Screen.CUSTOM   -> CustomScreen(state, vm)
                Screen.PATTERNS -> PatternsScreen(state, vm)
                Screen.TOGGLE   -> ToggleScreen(state, vm)
                Screen.SETTINGS -> SettingsScreen(state, vm)
            }
        }
    }
}

@Composable
fun BottomNav(current: Screen, isPlaying: Boolean, onNav: (Screen) -> Unit) {
    data class NavItem(val screen: Screen, val label: String, val icon: ImageVector)
    val items = listOf(
        NavItem(Screen.HOME,     "Vibrate",  Icons.Outlined.Vibration),
        NavItem(Screen.CUSTOM,   "Custom",   Icons.Outlined.Tune),
        NavItem(Screen.PATTERNS, "Saved",    Icons.Outlined.FavoriteBorder),
        NavItem(Screen.TOGGLE,   "Toggle",   Icons.Outlined.ToggleOn),
        NavItem(Screen.SETTINGS, "Settings", Icons.Outlined.Settings),
    )
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
        items.forEach { item ->
            val isHome = item.screen == Screen.HOME
            NavigationBarItem(
                selected = current == item.screen,
                onClick  = { onNav(item.screen) },
                icon = {
                    Box {
                        Icon(item.icon, contentDescription = item.label, modifier = Modifier.size(22.dp))
                        // Pulsing dot when playing
                        if (isHome && isPlaying) {
                            Box(modifier = Modifier.size(8.dp).align(Alignment.TopEnd)
                                .clip(CircleShape).background(Red400))
                        }
                    }
                },
                label = { Text(item.label, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Teal500, selectedTextColor = Teal500,
                    indicatorColor = Teal50, unselectedIconColor = Gray500, unselectedTextColor = Gray500
                )
            )
        }
    }
}

// ── HOME SCREEN ───────────────────────────────────────────────
@Composable
fun HomeScreen(state: UiState, vm: MainViewModel, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val connected = state.bleState is BleManager.State.Connected

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Teal50), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Wifi, null, tint = Teal500, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("VibControl", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("ESP32-C3 Motor Controller", fontSize = 13.sp, color = Gray500)
                }
                if (state.batteryPercent >= 0) {
                    BatteryIndicator(
                        percent   = state.batteryPercent,
                        voltageMv = state.batteryVoltageMv,
                        onRefresh = { vm.bleManager.requestBattery() }
                    )
                }
            }
        }
        item { StatusCard(state.bleState, onConnect, onDisconnect) }

        // Motor selector
        if (state.motorPins.size > 1) {
            item {
                SectionLabel("Motor")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.motorPins.forEachIndexed { i, pin ->
                        FilterChip(selected = i == state.selectedMotorIndex, onClick = { vm.selectMotor(i) },
                            label = { Text("M${i+1} · GPIO$pin", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Teal50, selectedLabelColor = Teal600))
                    }
                }
            }
        }

        item {
            SectionLabel("Pattern")
            Spacer(Modifier.height(8.dp))
            PatternGrid(PRESET_PATTERNS, state.selectedPresetId, vm::selectPreset)
        }

        item {
            SectionLabel("Intensity")
            Spacer(Modifier.height(6.dp))
            IntensityRow(state.intensity, vm::setIntensity)
        }

        // Big play/pause/stop controls
        item {
            PlayControls(
                isPlaying = state.isPlaying,
                connected = connected,
                onTogglePlay = vm::togglePlay,
                onStop = { if (state.isPlaying) vm.stopPlay() }
            )
        }

        item {
            SectionLabel("Log")
            Spacer(Modifier.height(6.dp))
            LogCard(state.logs)
        }
    }
}

@Composable
fun PlayControls(isPlaying: Boolean, connected: Boolean, onTogglePlay: () -> Unit, onStop: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = if (isPlaying) 1.04f else 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "scale"
    )
    val playBg by animateColorAsState(
        targetValue = if (isPlaying) Red400 else Teal500, animationSpec = tween(300), label = "bg"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Playing indicator
        if (isPlaying) {
            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFFFF0F0), border = BorderStroke(0.5.dp, Red400.copy(0.4f))) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp, 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Red400))
                    Text("Vibrating continuously...", fontSize = 13.sp, color = Red400, fontWeight = FontWeight.Medium)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Play / Pause button
            Button(
                onClick = onTogglePlay,
                enabled = connected,
                modifier = Modifier.weight(1f).height(54.dp).scale(if (isPlaying) scale else 1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = playBg, disabledContainerColor = Gray200)
            ) {
                Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isPlaying) "Pause" else "Play", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }

            // Stop button — only shown when playing
            if (isPlaying) {
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Red400.copy(0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Red400)
                ) {
                    Icon(Icons.Outlined.Stop, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stop", fontSize = 15.sp)
                }
            }
        }
    }
}

// ── CUSTOM SCREEN ─────────────────────────────────────────────
@Composable
fun CustomScreen(state: UiState, vm: MainViewModel) {
    val connected = state.bleState is BleManager.State.Connected
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp)
    ) {
        item { ScreenTitle("Custom builder", Icons.Outlined.Tune) }
        item {
            SectionLabel("Step duration: ${state.customStepMs} ms")
            Slider(value = state.customStepMs.toFloat(), onValueChange = { vm.setCustomStepMs(it.toInt()) },
                valueRange = 20f..500f, steps = 23,
                colors = SliderDefaults.colors(thumbColor = Teal500, activeTrackColor = Teal500, inactiveTrackColor = Gray200))
        }
        item { SectionLabel("Intensity"); IntensityRow(state.intensity, vm::setIntensity) }
        if (state.motorPins.size > 1) {
            item {
                SectionLabel("Motor")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    state.motorPins.forEachIndexed { i, pin ->
                        FilterChip(selected = i == state.selectedMotorIndex, onClick = { vm.selectMotor(i) },
                            label = { Text("M${i+1} · GPIO$pin", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Teal50, selectedLabelColor = Teal600))
                    }
                }
            }
        }
        item {
            SectionLabel("Sequence (tap to toggle)")
            Spacer(Modifier.height(8.dp))
            Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(0.5.dp, Gray200), color = Color.White) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.customSeq.forEachIndexed { i, on ->
                            Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (on) Teal50 else Gray50)
                                .border(0.5.dp, if (on) Teal100 else Gray200, RoundedCornerShape(8.dp))
                                .clickable { vm.toggleCustomStep(i) },
                                contentAlignment = Alignment.Center) {
                                Text(if (on) "●" else "○", fontSize = 14.sp, color = if (on) Teal500 else Gray500)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        SmallChip("+ On")     { vm.addCustomStep(true) }
                        SmallChip("+ Off")    { vm.addCustomStep(false) }
                        SmallChip("− Remove") { vm.removeLastStep() }
                        SmallChip("Clear")    { vm.clearCustomSeq() }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = vm::sendCustom, enabled = connected,
                    modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gray500, disabledContainerColor = Gray200)
                ) {
                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text("Once", fontSize = 14.sp)
                }
                Button(onClick = vm::sendCustomContinuous, enabled = connected,
                    modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal500, disabledContainerColor = Gray200)
                ) {
                    Icon(Icons.Outlined.Vibration, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text("Loop", fontSize = 14.sp)
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(0.5.dp, Gray200), color = Color.White) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Save this pattern")
                    OutlinedTextField(value = state.customName, onValueChange = vm::setCustomName,
                        placeholder = { Text("Pattern name", fontSize = 14.sp) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(10.dp))
                    OutlinedButton(onClick = vm::saveCurrentCustom, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Outlined.Save, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                        Text("Save pattern", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

// ── SAVED PATTERNS ────────────────────────────────────────────
@Composable
fun PatternsScreen(state: UiState, vm: MainViewModel) {
    val connected = state.bleState is BleManager.State.Connected
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp)
    ) {
        item { ScreenTitle("Saved patterns", Icons.Outlined.FavoriteBorder) }
        if (state.savedPatterns.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.FavoriteBorder, null, tint = Gray200, modifier = Modifier.size(48.dp))
                        Text("No saved patterns yet", color = Gray500, fontSize = 14.sp)
                        Text("Build one in the Custom tab", color = Gray500, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(state.savedPatterns, key = { it.id }) { pattern ->
                SavedPatternCard(pattern, connected,
                    onSendOnce = { vm.sendSavedPattern(it) },
                    onSendLoop = { vm.sendSavedPatternContinuous(it) },
                    onDelete   = { vm.deletePattern(it.id) })
            }
        }
    }
}

@Composable
fun SavedPatternCard(pattern: SavedPattern, connected: Boolean,
                     onSendOnce: (SavedPattern) -> Unit,
                     onSendLoop: (SavedPattern) -> Unit,
                     onDelete: (SavedPattern) -> Unit) {
    var showDelete by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(0.5.dp, Gray200), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(pattern.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("${pattern.steps.size} steps · ${pattern.stepMs}ms · ${pattern.intensity}%", fontSize = 12.sp, color = Gray500)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(14.dp)) {
                        pattern.steps.take(16).forEach { on ->
                            Box(modifier = Modifier.width(4.dp).fillMaxHeight(if (on) 1f else 0.3f)
                                .clip(RoundedCornerShape(1.dp)).background(if (on) Teal500 else Gray200))
                        }
                    }
                }
                IconButton(onClick = { showDelete = true }) {
                    Icon(Icons.Outlined.Delete, null, tint = Gray500, modifier = Modifier.size(18.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSendOnce(pattern) }, enabled = connected,
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp)); Text("Once", fontSize = 13.sp)
                }
                Button(onClick = { onSendLoop(pattern) }, enabled = connected,
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Teal500, disabledContainerColor = Gray200)) {
                    Icon(Icons.Outlined.Vibration, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp)); Text("Loop", fontSize = 13.sp)
                }
            }
        }
    }
    if (showDelete) {
        AlertDialog(onDismissRequest = { showDelete = false },
            title = { Text("Delete pattern?") },
            text  = { Text("\"${pattern.name}\" will be removed.") },
            confirmButton = { TextButton(onClick = { onDelete(pattern); showDelete = false }) { Text("Delete", color = Red400) } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } })
    }
}

// ── TOGGLE SCREEN ─────────────────────────────────────────────
@Composable
fun ToggleScreen(state: UiState, vm: MainViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    var editingToggle by remember { mutableStateOf<GpioToggle?>(null) }
    val connected = state.bleState is BleManager.State.Connected

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp)
    ) {
        item { ScreenTitle("GPIO Toggles", Icons.Outlined.ToggleOn) }
        item {
            Surface(shape = RoundedCornerShape(12.dp), color = Blue50, border = BorderStroke(0.5.dp, Blue500.copy(0.3f))) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Info, null, tint = Blue500, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                    Text("Turn any GPIO pin ON or OFF and keep it that way. Great for LEDs, relays, and other devices.", fontSize = 12.sp, color = Color(0xFF1565C0))
                }
            }
        }
        item {
            Button(onClick = { showAdd = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Teal500)
            ) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp)); Text("Add switch", fontSize = 14.sp)
            }
        }
        if (state.gpioToggles.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 30.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.PowerSettingsNew, null, tint = Gray200, modifier = Modifier.size(48.dp))
                        Text("No switches yet", color = Gray500, fontSize = 14.sp)
                        Text("Tap \"Add switch\" to create one", color = Gray500, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(state.gpioToggles, key = { it.id }) { toggle ->
                GpioToggleCard(
                    toggle    = toggle,
                    connected = connected,
                    onToggle  = { on -> vm.setGpioToggle(toggle.id, on) },
                    onEdit    = { editingToggle = toggle },
                    onDelete  = { vm.removeGpioToggle(toggle.id) }
                )
            }
        }
    }

    if (showAdd) {
        AddToggleDialog(
            usedPins  = state.gpioToggles.map { it.gpio },
            onConfirm = { name, gpio -> vm.addGpioToggle(name, gpio); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }

    editingToggle?.let { t ->
        RenameToggleDialog(
            current   = t.name,
            onConfirm = { name -> vm.renameGpioToggle(t.id, name); editingToggle = null },
            onDismiss = { editingToggle = null }
        )
    }
}

@Composable
fun GpioToggleCard(toggle: GpioToggle, connected: Boolean, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val bg by animateColorAsState(targetValue = if (toggle.isOn) Teal50 else Color.White, animationSpec = tween(200), label = "bg")
    val borderColor by animateColorAsState(targetValue = if (toggle.isOn) Teal500 else Gray200, animationSpec = tween(200), label = "border")

    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(if (toggle.isOn) 1.5.dp else 0.5.dp, borderColor),
        color = bg, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Status circle
            Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))
                .background(if (toggle.isOn) Teal500 else Gray200),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.PowerSettingsNew, null,
                    tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(toggle.name, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    color = if (toggle.isOn) Teal600 else MaterialTheme.colorScheme.onSurface)
                Text("GPIO ${toggle.gpio}  ·  ${if (toggle.isOn) "ON" else "OFF"}",
                    fontSize = 12.sp, color = if (toggle.isOn) Teal500 else Gray500)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, null, tint = Gray500, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, null, tint = Gray500, modifier = Modifier.size(18.dp))
            }
            Switch(
                checked  = toggle.isOn,
                onCheckedChange = { if (connected) onToggle(it) },
                enabled  = connected,
                colors   = SwitchDefaults.colors(
                    checkedThumbColor  = Color.White,
                    checkedTrackColor  = Teal500,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Gray200
                )
            )
        }
    }
}

@Composable
fun AddToggleDialog(usedPins: List<Int>, onConfirm: (String, Int) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var selectedGpio by remember { mutableStateOf(AVAILABLE_PINS.first { it.gpio !in usedPins }.gpio) }

    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Add switch", fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Switch name") }, placeholder = { Text("e.g. LED Light") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(10.dp))
                Text("GPIO Pin", fontSize = 12.sp, color = Gray500)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AVAILABLE_PINS.forEach { pin ->
                        val used = pin.gpio in usedPins
                        Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (selectedGpio == pin.gpio) Teal50 else Color.Transparent)
                            .clickable(enabled = !used) { if (!used) selectedGpio = pin.gpio }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RadioButton(selected = selectedGpio == pin.gpio, onClick = { if (!used) selectedGpio = pin.gpio },
                                enabled = !used, colors = RadioButtonDefaults.colors(selectedColor = Teal500))
                            Text(pin.label, fontSize = 14.sp, color = if (used) Gray200 else MaterialTheme.colorScheme.onSurface)
                            if (used) Text("(in use)", fontSize = 11.sp, color = Gray200)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.ifBlank { "GPIO $selectedGpio" }, selectedGpio) },
                colors = ButtonDefaults.buttonColors(containerColor = Teal500)) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun RenameToggleDialog(current: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Rename switch") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it },
                label = { Text("Name") }, modifier = Modifier.fillMaxWidth(),
                singleLine = true, shape = RoundedCornerShape(10.dp))
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.ifBlank { current }) },
                colors = ButtonDefaults.buttonColors(containerColor = Teal500)) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

// ── SETTINGS SCREEN (Motors + Schedule) ───────────────────────
@Composable
fun SettingsScreen(state: UiState, vm: MainViewModel) {
    var showAddMotor by remember { mutableStateOf(false) }
    var editingMotorIndex by remember { mutableStateOf<Int?>(null) }
    var showAddSchedule by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 16.dp)
    ) {
        item { ScreenTitle("Settings", Icons.Outlined.Settings) }

        // Motors section
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Text("MOTORS", fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.08.sp, color = Gray500, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.DeviceHub, null, tint = Gray500, modifier = Modifier.size(14.dp))
            }
        }
        item {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFFFF8E1), border = BorderStroke(0.5.dp, Color(0xFFFFE082))) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Info, null, tint = Amber400, modifier = Modifier.size(16.dp))
                    Text("Pin changes are sent to ESP32 automatically.", fontSize = 12.sp, color = Color(0xFF5D4037))
                }
            }
        }
        items(state.motorPins.indices.toList()) { index ->
            MotorPinCard(index = index, gpio = state.motorPins[index], canDelete = state.motorPins.size > 1,
                onEdit = { editingMotorIndex = index }, onDelete = { vm.removeMotor(index) })
        }
        if (state.motorPins.size < 4) {
            item {
                OutlinedButton(onClick = { showAddMotor = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                    Text("Add motor", fontSize = 14.sp)
                }
            }
        }

        // Schedule section
        item { Spacer(Modifier.height(6.dp)) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("SCHEDULE", fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.08.sp, color = Gray500, modifier = Modifier.weight(1f))
                Icon(Icons.Outlined.Schedule, null, tint = Gray500, modifier = Modifier.size(14.dp))
            }
        }
        item {
            Button(onClick = { showAddSchedule = true }, modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp), enabled = state.savedPatterns.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Teal500, disabledContainerColor = Gray200)
            ) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text("Add schedule", fontSize = 14.sp)
            }
            if (state.savedPatterns.isEmpty()) {
                Text("Save a pattern first in the Custom tab", fontSize = 12.sp, color = Gray500, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (state.schedules.isEmpty()) {
            item { Text("No schedules yet", color = Gray500, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        } else {
            items(state.schedules, key = { it.id }) { schedule ->
                ScheduleCard(schedule, onToggle = { vm.toggleSchedule(it) }, onDelete = { vm.deleteSchedule(it) })
            }
        }
    }

    if (showAddMotor) {
        PinPickerDialog("Add motor", null, state.motorPins,
            onConfirm = { gpio -> vm.addMotor(gpio); showAddMotor = false },
            onDismiss = { showAddMotor = false })
    }
    editingMotorIndex?.let { idx ->
        PinPickerDialog("Change pin for Motor ${idx+1}", state.motorPins[idx],
            state.motorPins.filterIndexed { i, _ -> i != idx },
            onConfirm = { gpio -> vm.updateMotorPin(idx, gpio); editingMotorIndex = null },
            onDismiss = { editingMotorIndex = null })
    }
    if (showAddSchedule) {
        AddScheduleDialog(state.savedPatterns,
            onConfirm = { pid, name, h, m -> vm.addSchedule(pid, name, h, m); showAddSchedule = false },
            onDismiss = { showAddSchedule = false })
    }
}

// ── Shared components ──────────────────────────────────────────
@Composable
fun MotorPinCard(index: Int, gpio: Int, canDelete: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(0.5.dp, Gray200), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Teal50), contentAlignment = Alignment.Center) {
                Text("M${index+1}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Teal600)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Motor ${index+1}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("GPIO $gpio", fontSize = 12.sp, color = Gray500)
            }
            TextButton(onClick = onEdit) { Text("Change", fontSize = 13.sp, color = Teal500) }
            if (canDelete) { IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, null, tint = Red400, modifier = Modifier.size(18.dp)) } }
        }
    }
}

@Composable
fun PinPickerDialog(title: String, currentGpio: Int?, usedPins: List<Int>, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf(currentGpio ?: AVAILABLE_PINS.first { it.gpio !in usedPins }.gpio) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title, fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AVAILABLE_PINS.forEach { pin ->
                    val used = pin.gpio in usedPins && pin.gpio != currentGpio
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .background(if (selected == pin.gpio) Teal50 else Color.Transparent)
                        .clickable(enabled = !used) { if (!used) selected = pin.gpio }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RadioButton(selected = selected == pin.gpio, onClick = { if (!used) selected = pin.gpio }, enabled = !used,
                            colors = RadioButtonDefaults.colors(selectedColor = Teal500))
                        Text(pin.label, fontSize = 14.sp, color = if (used) Gray200 else MaterialTheme.colorScheme.onSurface)
                        if (used) Text("(in use)", fontSize = 11.sp, color = Gray200)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(selected) }, colors = ButtonDefaults.buttonColors(containerColor = Teal500)) { Text("Confirm") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun ScheduleCard(schedule: Schedule, onToggle: (String) -> Unit, onDelete: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(0.5.dp, Gray200), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${schedule.hour.toString().padStart(2,'0')}:${schedule.minute.toString().padStart(2,'0')}",
                    fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = if (schedule.enabled) Teal600 else Gray500)
                Text(schedule.patternName, fontSize = 13.sp, color = Gray500)
                Text("Daily", fontSize = 11.sp, color = Gray500)
            }
            Switch(checked = schedule.enabled, onCheckedChange = { onToggle(schedule.id) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Teal500))
            IconButton(onClick = { onDelete(schedule.id) }) { Icon(Icons.Outlined.Delete, null, tint = Red400, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
fun AddScheduleDialog(patterns: List<SavedPattern>, onConfirm: (String, String, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var selectedPattern by remember { mutableStateOf(patterns.first()) }
    var hour   by remember { mutableStateOf(8) }
    var minute by remember { mutableStateOf(0) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add schedule", fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pattern", fontSize = 12.sp, color = Gray500)
                    patterns.forEach { p ->
                        Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (selectedPattern.id == p.id) Teal50 else Color.Transparent)
                            .clickable { selectedPattern = p }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RadioButton(selected = selectedPattern.id == p.id, onClick = { selectedPattern = p },
                                colors = RadioButtonDefaults.colors(selectedColor = Teal500))
                            Text(p.name, fontSize = 14.sp)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Time", fontSize = 12.sp, color = Gray500)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Hour", fontSize = 11.sp, color = Gray500)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { hour = (hour - 1 + 24) % 24 }) { Icon(Icons.Outlined.Remove, null, modifier = Modifier.size(18.dp)) }
                                Text(hour.toString().padStart(2,'0'), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp), textAlign = TextAlign.Center)
                                IconButton(onClick = { hour = (hour + 1) % 24 }) { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp)) }
                            }
                        }
                        Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Minute", fontSize = 11.sp, color = Gray500)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { minute = (minute - 5 + 60) % 60 }) { Icon(Icons.Outlined.Remove, null, modifier = Modifier.size(18.dp)) }
                                Text(minute.toString().padStart(2,'0'), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(40.dp), textAlign = TextAlign.Center)
                                IconButton(onClick = { minute = (minute + 5) % 60 }) { Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedPattern.id, selectedPattern.name, hour, minute) },
                colors = ButtonDefaults.buttonColors(containerColor = Teal500)) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable fun ScreenTitle(title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Teal50), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Teal500, modifier = Modifier.size(18.dp))
        }
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable fun StatusCard(state: BleManager.State, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    val dotColor = when (state) { is BleManager.State.Connected -> Teal500; is BleManager.State.Scanning -> Amber400; else -> Gray500 }
    val statusText = when (state) { is BleManager.State.Connected -> "Connected to ${state.deviceName}"; is BleManager.State.Scanning -> "Scanning..."; else -> "Not connected" }
    val btnText = when (state) { is BleManager.State.Connected -> "Disconnect"; is BleManager.State.Scanning -> "Cancel"; else -> "Connect" }
    val btnAction: () -> Unit = when (state) { is BleManager.State.Connected -> onDisconnect; else -> if (state is BleManager.State.Scanning) onDisconnect else onConnect }
    Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(0.5.dp, Gray200), color = Gray50) {
        Row(modifier = Modifier.padding(12.dp, 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
            Text(statusText, modifier = Modifier.weight(1f), fontSize = 13.sp)
            OutlinedButton(onClick = btnAction, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, if (state is BleManager.State.Connected) Red400.copy(alpha = 0.6f) else Gray200),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (state is BleManager.State.Connected) Red400 else MaterialTheme.colorScheme.onSurface)
            ) { Text(btnText, fontSize = 13.sp) }
        }
    }
}

@Composable fun PatternGrid(patterns: List<PresetPattern>, selectedId: String, onSelect: (String) -> Unit) {
    val icons = mapOf("single" to Icons.Outlined.RadioButtonUnchecked, "double" to Icons.Outlined.DensitySmall,
        "sos" to Icons.Outlined.Campaign, "heartbeat" to Icons.Outlined.MonitorHeart,
        "escalate" to Icons.Outlined.TrendingUp, "continuous" to Icons.Outlined.LinearScale)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        patterns.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p ->
                    val sel = p.id == selectedId
                    Surface(modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onSelect(p.id) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(if (sel) 1.5.dp else 0.5.dp, if (sel) Teal500 else Gray200),
                        color = if (sel) Teal50 else Color.White) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Icon(icons[p.id] ?: Icons.Outlined.Circle, null, tint = if (sel) Teal500 else Gray500, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(p.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (sel) Teal600 else MaterialTheme.colorScheme.onSurface)
                            Text(p.desc, fontSize = 11.sp, color = if (sel) Teal500 else Gray500)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.height(16.dp)) {
                                p.vizHeights.forEach { h -> Box(modifier = Modifier.width(5.dp).height((3 + h * 1.6f).dp).clip(RoundedCornerShape(2.dp)).background(if (sel) Teal500 else Gray200)) }
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable fun IntensityRow(intensity: Int, onChanged: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Slider(value = intensity.toFloat(), onValueChange = { onChanged(it.toInt()) }, valueRange = 1f..100f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(thumbColor = Teal500, activeTrackColor = Teal500, inactiveTrackColor = Gray200))
        Text("$intensity%", fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(40.dp))
    }
}

@Composable fun LogCard(logs: List<LogEntry>) {
    Surface(shape = RoundedCornerShape(12.dp), color = Gray50, border = BorderStroke(0.5.dp, Gray200)) {
        if (logs.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) { Text("No activity yet", fontSize = 12.sp, color = Gray500, fontFamily = FontFamily.Monospace) }
        } else {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp).padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                logs.forEach { entry ->
                    val color = when (entry.level) { BleManager.LogLevel.OK -> Teal600; BleManager.LogLevel.ERROR -> Red400; else -> MaterialTheme.colorScheme.onSurface }
                    Text("${entry.time}  ${entry.message}", fontSize = 11.sp, color = color, fontFamily = FontFamily.Monospace, lineHeight = 16.sp)
                }
            }
        }
    }
}

@Composable fun SectionLabel(text: String) {
    Text(text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.08.sp, color = Gray500)
}

@Composable fun SmallChip(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        shape = RoundedCornerShape(8.dp), border = BorderStroke(0.5.dp, Gray200)) {
        Text(label, fontSize = 12.sp)
    }
}

// ── Battery Indicator ─────────────────────────────────────────
@Composable
fun BatteryIndicator(percent: Int, voltageMv: Int, onRefresh: () -> Unit) {
    val battColor = when {
        percent >= 60 -> Teal500
        percent >= 30 -> Amber400
        else          -> Red400
    }
    val battIcon = when {
        percent >= 90 -> Icons.Outlined.BatteryFull
        percent >= 60 -> Icons.Outlined.Battery5Bar
        percent >= 40 -> Icons.Outlined.Battery3Bar
        percent >= 20 -> Icons.Outlined.Battery2Bar
        else          -> Icons.Outlined.Battery0Bar
    }
    Surface(
        shape  = RoundedCornerShape(10.dp),
        color  = battColor.copy(alpha = 0.1f),
        border = BorderStroke(0.5.dp, battColor.copy(alpha = 0.4f)),
        modifier = Modifier.clickable { onRefresh() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(battIcon, contentDescription = "Battery", tint = battColor, modifier = Modifier.size(18.dp))
            Column {
                Text("$percent%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = battColor, lineHeight = 14.sp)
                Text("${voltageMv / 1000f.toInt()}.${(voltageMv % 1000) / 10}V", fontSize = 10.sp, color = battColor.copy(alpha = 0.8f), lineHeight = 12.sp)
            }
        }
    }
}
