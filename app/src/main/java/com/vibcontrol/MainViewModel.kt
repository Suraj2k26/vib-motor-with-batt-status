package com.vibcontrol

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class UiState(
    val screen: Screen = Screen.HOME,
    val bleState: BleManager.State = BleManager.State.Disconnected,
    // Home
    val selectedPresetId: String = "single",
    val intensity: Int = 80,
    val selectedMotorIndex: Int = 0,
    val isPlaying: Boolean = false,
    // Custom
    val customSeq: List<Boolean> = listOf(true, false, true, false),
    val customStepMs: Int = 60,
    val customName: String = "",
    // Motors
    val motorPins: List<Int> = listOf(2),
    // Saved patterns
    val savedPatterns: List<SavedPattern> = emptyList(),
    // Schedules
    val schedules: List<Schedule> = emptyList(),
    // GPIO Toggles
    val gpioToggles: List<GpioToggle> = emptyList(),
    // Log
    val batteryPercent: Int = -1,
    val batteryVoltageMv: Int = 0,
    val logs: List<LogEntry> = emptyList()
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val bleManager = BleManager(app)
    private val storage = StorageManager(app)

    private val _state = MutableStateFlow(
        UiState(
            motorPins     = storage.loadMotorPins(),
            savedPatterns = storage.loadPatterns(),
            schedules     = storage.loadSchedules(),
            gpioToggles   = storage.loadGpioToggles()
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val alarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val patternId = intent.getStringExtra("patternId") ?: return
            val pattern = _state.value.savedPatterns.find { it.id == patternId } ?: return
            sendSavedPattern(pattern)
            addLog("Schedule fired: ${pattern.name}", BleManager.LogLevel.OK)
        }
    }

    init {
        bleManager.onState = { s ->
            // Auto-stop when disconnected
            if (s is BleManager.State.Disconnected && _state.value.isPlaying) {
                _state.value = _state.value.copy(bleState = s, isPlaying = false)
            } else {
                _state.value = _state.value.copy(bleState = s)
            }
        }
        bleManager.onLog = { msg, lvl -> addLog(msg, lvl) }
        bleManager.onBattery = { soc, mv ->
            _state.value = _state.value.copy(batteryPercent = soc, batteryVoltageMv = mv)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.registerReceiver(alarmReceiver, IntentFilter("com.vibcontrol.SCHEDULE"), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            app.registerReceiver(alarmReceiver, IntentFilter("com.vibcontrol.SCHEDULE"))
        }
    }

    override fun onCleared() {
        super.onCleared()
        try { getApplication<Application>().unregisterReceiver(alarmReceiver) } catch (_: Exception) {}
    }

    private fun addLog(msg: String, level: BleManager.LogLevel) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val entry = LogEntry(time, msg, level)
        _state.value = _state.value.copy(logs = listOf(entry) + _state.value.logs.take(49))
    }

    fun navigate(screen: Screen) { _state.value = _state.value.copy(screen = screen) }

    // ── Home / continuous play ────────────────────────────────
    fun selectPreset(id: String) {
        // If playing a different pattern, switch to new one immediately
        if (_state.value.isPlaying) {
            _state.value = _state.value.copy(selectedPresetId = id)
            sendPlayCommand(id)
        } else {
            _state.value = _state.value.copy(selectedPresetId = id)
        }
    }

    fun setIntensity(v: Int) { _state.value = _state.value.copy(intensity = v) }
    fun selectMotor(index: Int) { _state.value = _state.value.copy(selectedMotorIndex = index) }

    fun togglePlay() {
        if (_state.value.isPlaying) {
            stopPlay()
        } else {
            startPlay()
        }
    }

    fun startPlay() {
        sendPlayCommand(_state.value.selectedPresetId)
        _state.value = _state.value.copy(isPlaying = true)
    }

    fun stopPlay() {
        // 0xA1 = stop continuous
        bleManager.sendBytes(byteArrayOf(0xA1.toByte()))
        _state.value = _state.value.copy(isPlaying = false)
        addLog("Stopped", BleManager.LogLevel.INFO)
    }

    private fun sendPlayCommand(patternId: String) {
        val p = PRESET_PATTERNS.find { it.id == patternId } ?: return
        val motorPin = _state.value.motorPins.getOrElse(_state.value.selectedMotorIndex) { 2 }
        val intensity = _state.value.intensity.toByte()
        // 0xA0 = start continuous: [0xA0, PATTERN_CMD, INTENSITY, MOTOR_PIN]
        bleManager.sendBytes(byteArrayOf(0xA0.toByte(), p.cmdByte, intensity, motorPin.toByte()))
        addLog("Playing: ${p.name} continuously", BleManager.LogLevel.OK)
    }

    // ── Custom builder ────────────────────────────────────────
    fun toggleCustomStep(i: Int) {
        val seq = _state.value.customSeq.toMutableList()
        seq[i] = !seq[i]
        _state.value = _state.value.copy(customSeq = seq)
    }
    fun addCustomStep(on: Boolean) {
        if (_state.value.customSeq.size < 32)
            _state.value = _state.value.copy(customSeq = _state.value.customSeq + on)
    }
    fun removeLastStep() {
        if (_state.value.customSeq.size > 1)
            _state.value = _state.value.copy(customSeq = _state.value.customSeq.dropLast(1))
    }
    fun clearCustomSeq() { _state.value = _state.value.copy(customSeq = listOf(true, false, true, false)) }
    fun setCustomStepMs(ms: Int) { _state.value = _state.value.copy(customStepMs = ms) }
    fun setCustomName(name: String) { _state.value = _state.value.copy(customName = name) }

    fun sendCustom() {
        val seq = _state.value.customSeq
        val maskBytes = ByteArray((seq.size + 7) / 8)
        seq.forEachIndexed { i, on -> if (on) maskBytes[i / 8] = (maskBytes[i / 8].toInt() or (1 shl (i % 8))).toByte() }
        val motorPin = _state.value.motorPins.getOrElse(_state.value.selectedMotorIndex) { 2 }
        val payload = byteArrayOf(0xF0.toByte(), seq.size.toByte(), _state.value.customStepMs.toByte()) +
                maskBytes + byteArrayOf(_state.value.intensity.toByte(), motorPin.toByte())
        bleManager.sendBytes(payload)
    }

    fun sendCustomContinuous() {
        val seq = _state.value.customSeq
        val maskBytes = ByteArray((seq.size + 7) / 8)
        seq.forEachIndexed { i, on -> if (on) maskBytes[i / 8] = (maskBytes[i / 8].toInt() or (1 shl (i % 8))).toByte() }
        val motorPin = _state.value.motorPins.getOrElse(_state.value.selectedMotorIndex) { 2 }
        // 0xF1 = continuous custom: same structure as 0xF0 but repeats
        val payload = byteArrayOf(0xF1.toByte(), seq.size.toByte(), _state.value.customStepMs.toByte()) +
                maskBytes + byteArrayOf(_state.value.intensity.toByte(), motorPin.toByte())
        bleManager.sendBytes(payload)
        _state.value = _state.value.copy(isPlaying = true)
        addLog("Playing custom pattern continuously", BleManager.LogLevel.OK)
    }

    fun saveCurrentCustom() {
        val name = _state.value.customName.ifBlank { "Pattern ${_state.value.savedPatterns.size + 1}" }
        val pattern = SavedPattern(
            name = name,
            steps = _state.value.customSeq,
            stepMs = _state.value.customStepMs,
            intensity = _state.value.intensity,
            motorIndex = _state.value.selectedMotorIndex
        )
        val updated = _state.value.savedPatterns + pattern
        _state.value = _state.value.copy(savedPatterns = updated, customName = "")
        storage.savePatterns(updated)
        addLog("Saved: $name", BleManager.LogLevel.OK)
    }

    // ── Saved patterns ────────────────────────────────────────
    fun sendSavedPattern(pattern: SavedPattern) {
        val seq = pattern.steps
        val maskBytes = ByteArray((seq.size + 7) / 8)
        seq.forEachIndexed { i, on -> if (on) maskBytes[i / 8] = (maskBytes[i / 8].toInt() or (1 shl (i % 8))).toByte() }
        val motorPin = _state.value.motorPins.getOrElse(pattern.motorIndex) { 2 }
        val payload = byteArrayOf(0xF0.toByte(), seq.size.toByte(), pattern.stepMs.toByte()) +
                maskBytes + byteArrayOf(pattern.intensity.toByte(), motorPin.toByte())
        bleManager.sendBytes(payload)
        addLog("Sent: ${pattern.name}", BleManager.LogLevel.OK)
    }

    fun sendSavedPatternContinuous(pattern: SavedPattern) {
        val seq = pattern.steps
        val maskBytes = ByteArray((seq.size + 7) / 8)
        seq.forEachIndexed { i, on -> if (on) maskBytes[i / 8] = (maskBytes[i / 8].toInt() or (1 shl (i % 8))).toByte() }
        val motorPin = _state.value.motorPins.getOrElse(pattern.motorIndex) { 2 }
        val payload = byteArrayOf(0xF1.toByte(), seq.size.toByte(), pattern.stepMs.toByte()) +
                maskBytes + byteArrayOf(pattern.intensity.toByte(), motorPin.toByte())
        bleManager.sendBytes(payload)
        _state.value = _state.value.copy(isPlaying = true)
        addLog("Playing: ${pattern.name} continuously", BleManager.LogLevel.OK)
    }

    fun deletePattern(id: String) {
        val updated = _state.value.savedPatterns.filter { it.id != id }
        _state.value = _state.value.copy(savedPatterns = updated)
        storage.savePatterns(updated)
    }

    // ── GPIO Toggles ──────────────────────────────────────────
    fun addGpioToggle(name: String, gpio: Int) {
        val toggle = GpioToggle(name = name, gpio = gpio, isOn = false)
        val updated = _state.value.gpioToggles + toggle
        _state.value = _state.value.copy(gpioToggles = updated)
        storage.saveGpioToggles(updated)
        addLog("Added switch: $name (GPIO$gpio)", BleManager.LogLevel.OK)
    }

    fun removeGpioToggle(id: String) {
        // Turn off before removing
        val toggle = _state.value.gpioToggles.find { it.id == id }
        toggle?.let { if (it.isOn) sendGpioCommand(it.gpio, false) }
        val updated = _state.value.gpioToggles.filter { it.id != id }
        _state.value = _state.value.copy(gpioToggles = updated)
        storage.saveGpioToggles(updated)
    }

    fun setGpioToggle(id: String, on: Boolean) {
        val updated = _state.value.gpioToggles.map { t ->
            if (t.id == id) {
                sendGpioCommand(t.gpio, on)
                t.copy(isOn = on)
            } else t
        }
        _state.value = _state.value.copy(gpioToggles = updated)
        storage.saveGpioToggles(updated)
    }

    fun renameGpioToggle(id: String, name: String) {
        val updated = _state.value.gpioToggles.map { if (it.id == id) it.copy(name = name) else it }
        _state.value = _state.value.copy(gpioToggles = updated)
        storage.saveGpioToggles(updated)
    }

    private fun sendGpioCommand(gpio: Int, on: Boolean) {
        // 0xFC = [0xFC, GPIO_PIN, STATE(1=HIGH/0=LOW)]
        bleManager.sendBytes(byteArrayOf(0xFC.toByte(), gpio.toByte(), if (on) 1 else 0))
        addLog("GPIO$gpio → ${if (on) "ON" else "OFF"}", BleManager.LogLevel.OK)
    }

    // ── Motor pins ────────────────────────────────────────────
    fun addMotor(gpio: Int) {
        if (_state.value.motorPins.size >= 4) return
        val updated = _state.value.motorPins + gpio
        _state.value = _state.value.copy(motorPins = updated)
        storage.saveMotorPins(updated)
        sendMotorConfig(updated)
    }

    fun removeMotor(index: Int) {
        if (_state.value.motorPins.size <= 1) return
        val updated = _state.value.motorPins.toMutableList().also { it.removeAt(index) }
        _state.value = _state.value.copy(motorPins = updated, selectedMotorIndex = 0)
        storage.saveMotorPins(updated)
        sendMotorConfig(updated)
    }

    fun updateMotorPin(index: Int, gpio: Int) {
        val updated = _state.value.motorPins.toMutableList().also { it[index] = gpio }
        _state.value = _state.value.copy(motorPins = updated)
        storage.saveMotorPins(updated)
        sendMotorConfig(updated)
    }

    private fun sendMotorConfig(pins: List<Int>) {
        val payload = byteArrayOf(0xFE.toByte(), pins.size.toByte()) + pins.map { it.toByte() }.toByteArray()
        bleManager.sendBytes(payload)
    }

    // ── Schedules ─────────────────────────────────────────────
    fun addSchedule(patternId: String, patternName: String, hour: Int, minute: Int) {
        val schedule = Schedule(patternId = patternId, patternName = patternName, hour = hour, minute = minute)
        val updated = _state.value.schedules + schedule
        _state.value = _state.value.copy(schedules = updated)
        storage.saveSchedules(updated)
        scheduleAlarm(schedule)
        addLog("Scheduled $patternName at ${hour.toString().padStart(2,'0')}:${minute.toString().padStart(2,'0')}", BleManager.LogLevel.OK)
    }

    fun deleteSchedule(id: String) {
        val schedule = _state.value.schedules.find { it.id == id }
        schedule?.let { cancelAlarm(it) }
        val updated = _state.value.schedules.filter { it.id != id }
        _state.value = _state.value.copy(schedules = updated)
        storage.saveSchedules(updated)
    }

    fun toggleSchedule(id: String) {
        val updated = _state.value.schedules.map { s ->
            if (s.id == id) {
                val toggled = s.copy(enabled = !s.enabled)
                if (toggled.enabled) scheduleAlarm(toggled) else cancelAlarm(toggled)
                toggled
            } else s
        }
        _state.value = _state.value.copy(schedules = updated)
        storage.saveSchedules(updated)
    }

    private fun scheduleAlarm(schedule: Schedule) {
        val app = getApplication<Application>()
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent("com.vibcontrol.SCHEDULE").apply { putExtra("patternId", schedule.patternId) }
        val pi = PendingIntent.getBroadcast(app, schedule.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, schedule.hour)
            set(Calendar.MINUTE, schedule.minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    private fun cancelAlarm(schedule: Schedule) {
        val app = getApplication<Application>()
        val alarmManager = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent("com.vibcontrol.SCHEDULE")
        val pi = PendingIntent.getBroadcast(app, schedule.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.cancel(pi)
    }
}

// Extension added at end of file — battery request
// (requestBattery is exposed directly via bleManager.requestBattery())
