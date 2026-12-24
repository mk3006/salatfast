package com.example.salatfast.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.salatfast.data.AsrMethod
import com.example.salatfast.data.CalculationMethod
import com.example.salatfast.data.PrayerEvent
import com.example.salatfast.data.ReminderMode
import com.example.salatfast.prayer.OfflinePrayerCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalatApp(viewModel: SalatViewModel, onExactAlarmSettings: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var page by remember { mutableStateOf("Today") }
    Scaffold(topBar = { TopAppBar(title = { Text("Salat & Fast") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Today", "Alarms", "Fasting").forEach { label ->
                    TextButton(onClick = { page = label }) { Text(label) }
                }
            }
            when (page) {
                "Alarms" -> AlarmSettingsScreen(state, viewModel, onExactAlarmSettings)
                "Fasting" -> FastingScreen(state, viewModel)
                else -> HomeScreen(state, viewModel)
            }
        }
    }
}

@Composable
private fun HomeScreen(state: ScreenState, viewModel: SalatViewModel) {
    val zone = runCatching { ZoneId.of(state.settings.timeZone) }.getOrDefault(ZoneId.systemDefault())
    val now = state.nowMillis
    val prayerNext = state.prayers.firstOrNull { it.name != "Sunrise" && it.epochMillis > now }
        ?: OfflinePrayerCalculator.calculate(
            LocalDate.now(zone).plusDays(1),
            state.settings
        ).firstOrNull { it.name == "Fajr" }
    val suhoorAt = state.prayers.firstOrNull { it.name == "Fajr" }?.epochMillis?.minus(state.settings.suhoorLeadMinutes * 60_000L)
    val preSuhoor = if (state.settings.fastingToday) suhoorAt?.takeIf { it > now } else null
    val next: Pair<String, Long>? = listOfNotNull(
        prayerNext?.let { it.name to it.epochMillis },
        preSuhoor?.let { "Pre-Suhoor" to it }
    ).minByOrNull { it.second }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (state.settings.fastingToday && preSuhoor != null && next?.first == "Pre-Suhoor") "Pre-Suhoor" else "Next event: ${next?.first ?: "Fajr"}", style = MaterialTheme.typography.titleMedium)
                    Text(next?.let { countdown(it.second - now) } ?: "Tomorrow", style = MaterialTheme.typography.headlineLarge)
                    Text(next?.let { formatTime(it.second, zone) } ?: "--:--")
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = state.settings.fastingToday, onCheckedChange = viewModel::setFasting)
                Text("Fasting today")
            }
        }
        items(state.prayers) { prayer ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(prayer.name, style = MaterialTheme.typography.titleMedium)
                    Text(formatTime(prayer.epochMillis, zone), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (prayer.name == "Fajr") {
                val alarm = prayer.epochMillis - state.settings.suhoorLeadMinutes * 60_000L
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pre-Suhoor alarm")
                        Text("${formatTime(alarm, zone)}  (${state.settings.suhoorLeadMinutes} min before Fajr)")
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmSettingsScreen(state: ScreenState, viewModel: SalatViewModel, onExactAlarmSettings: () -> Unit) {
    var methodMenu by remember { mutableStateOf(false) }
    var asrMenu by remember { mutableStateOf(false) }
    var latText by remember(state.settings.latitude) { mutableStateOf(state.settings.latitude.toString()) }
    var lonText by remember(state.settings.longitude) { mutableStateOf(state.settings.longitude.toString()) }
    var tzText by remember(state.settings.timeZone) { mutableStateOf(state.settings.timeZone) }
    val cities = listOf(
        "London" to Triple(51.5072, -0.1276, "Europe/London"),
        "New York" to Triple(40.7128, -74.0060, "America/New_York"),
        "Cairo" to Triple(30.0444, 31.2357, "Africa/Cairo"),
        "Makkah" to Triple(21.3891, 39.8579, "Asia/Riyadh"),
        "Casablanca" to Triple(33.5731, -7.5898, "Africa/Casablanca"),
        "Kuala Lumpur" to Triple(3.1390, 101.6869, "Asia/Kuala_Lumpur")
    )
    var cityMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Prayer reminders", style = MaterialTheme.typography.titleLarge)
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { prayer ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = state.settings.prayerEnabled[prayer] != false,
                            onCheckedChange = { viewModel.setPrayerEnabled(prayer, it) }
                        )
                        Text("$prayer reminder", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReminderMode.values().forEach { mode ->
                            val selected = (state.settings.prayerReminders[prayer] ?: ReminderMode.NOTIFICATION) == mode
                            if (selected) Button(onClick = { viewModel.setReminder(prayer, mode) }) { Text(mode.label()) }
                            else OutlinedButton(onClick = { viewModel.setReminder(prayer, mode) }) { Text(mode.label()) }
                        }
                    }
                    NumberEditor("Lead minutes", state.settings.prayerLeads[prayer] ?: 0) { viewModel.setLead(prayer, it) }
                    NumberEditor("Manual time offset (min)", state.settings.offsets[prayer] ?: 0) { viewModel.setOffset(prayer, it) }
                }
            }
        }
        Text("Fasting alarms", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Suhoor lead: ${state.settings.suhoorLeadMinutes} min")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(30, 60, 90, 120, 180).forEach { minutes ->
                OutlinedButton(onClick = { viewModel.setSuhoorLead(minutes) }) { Text("$minutes") }
            }
        }
        NumberEditor("Custom Suhoor lead (min)", state.settings.suhoorLeadMinutes) { viewModel.setSuhoorLead(it.coerceIn(1, 720)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(state.settings.suhoorSound, { viewModel.setAlarmOptions(it, state.settings.vibration) })
            Text("Suhoor alarm sound")
            Checkbox(state.settings.vibration, { viewModel.setAlarmOptions(state.settings.suhoorSound, it) })
            Text("Vibrate")
        }
        Text("Location & calculation", style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = { cityMenu = true }) { Text("Choose offline city") }
        DropdownMenu(expanded = cityMenu, onDismissRequest = { cityMenu = false }) {
            cities.forEach { (name, loc) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    latText = loc.first.toString(); lonText = loc.second.toString(); tzText = loc.third
                    viewModel.setLocation(loc.first, loc.second, loc.third)
                    cityMenu = false
                })
            }
        }
        OutlinedTextField(latText, { latText = it }, label = { Text("Latitude") })
        OutlinedTextField(lonText, { lonText = it }, label = { Text("Longitude") })
        OutlinedTextField(tzText, { tzText = it }, label = { Text("Timezone (e.g. Europe/London)") })
        Button(onClick = {
            val lat = latText.toDoubleOrNull()
            val lon = lonText.toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0 && runCatching { ZoneId.of(tzText) }.isSuccess) {
                viewModel.setLocation(lat, lon, tzText)
            }
        }) { Text("Save coordinates") }
        OutlinedButton(onClick = { methodMenu = true }) { Text("Method: ${state.settings.method.name.replace('_', ' ')}") }
        DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
            CalculationMethod.values().forEach { method -> DropdownMenuItem(text = { Text(method.name.replace('_', ' ')) }, onClick = { viewModel.setMethod(method); methodMenu = false }) }
        }
        OutlinedButton(onClick = { asrMenu = true }) { Text("Asr: ${state.settings.asrMethod.name}") }
        DropdownMenu(expanded = asrMenu, onDismissRequest = { asrMenu = false }) {
            AsrMethod.values().forEach { method -> DropdownMenuItem(text = { Text(method.name) }, onClick = { viewModel.setAsr(method); asrMenu = false }) }
        }
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach { name ->
            NumberEditor("$name offset (min)", state.settings.offsets[name] ?: 0) { viewModel.setOffset(name, it) }
        }
        Button(onClick = viewModel::testAlarm) { Text("Test Notification (5s)") }
        TextButton(onClick = onExactAlarmSettings) { Text("Exact alarm permission settings") }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun FastingScreen(state: ScreenState, viewModel: SalatViewModel) {
    val today = LocalDate.now(runCatching { ZoneId.of(state.settings.timeZone) }.getOrDefault(ZoneId.systemDefault())).toString()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Fasting log", style = MaterialTheme.typography.titleLarge)
        Text(today, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Completed", "Missed", "Excused").forEach { status ->
                OutlinedButton(onClick = { viewModel.recordFast(today, status) }) { Text(status) }
            }
        }
        Text("Past entries")
        if (state.fastLog.isEmpty()) Text("No fasts recorded yet.")
        state.fastLog.toSortedMap(compareByDescending { it }).forEach { (date, status) ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(date)
                    Text(status)
                }
            }
        }
    }
}

@Composable
private fun NumberEditor(label: String, initial: Int, onSave: (Int) -> Unit) {
    var value by remember(label) { mutableStateOf(initial.toString()) }
    OutlinedTextField(
        value = value,
        onValueChange = { input -> if (input.isEmpty() || input.toIntOrNull() != null) { value = input; input.toIntOrNull()?.let(onSave) } },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth()
    )
}

private fun ReminderMode.label(): String = when (this) {
    ReminderMode.SILENT -> "Silent"
    ReminderMode.NOTIFICATION -> "Notification"
    ReminderMode.ADHAN -> "Adhan"
}

private fun formatTime(millis: Long, zone: ZoneId): String =
    DateTimeFormatter.ofPattern("HH:mm").withZone(zone).format(Instant.ofEpochMilli(millis))

private fun countdown(millis: Long): String {
    val mins = TimeUnit.MILLISECONDS.toMinutes(millis.coerceAtLeast(0))
    return "%02d:%02d:%02d".format(mins / 60, mins % 60, TimeUnit.MILLISECONDS.toSeconds(millis.coerceAtLeast(0)) % 60)
}
