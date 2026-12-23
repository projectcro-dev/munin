package dev.projectcro.munin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.data.Settings
import dev.projectcro.munin.ui.components.Fmt
import dev.projectcro.munin.ui.components.Hint
import dev.projectcro.munin.ui.components.InfoRow
import dev.projectcro.munin.ui.components.LearnText
import dev.projectcro.munin.ui.components.MoonDisc
import dev.projectcro.munin.ui.components.SectionCard
import dev.projectcro.munin.ui.components.glossaryKey
import dev.projectcro.munin.ui.components.short
import dev.projectcro.munin.ui.theme.MurderOnBackground
import dev.projectcro.munin.ui.theme.MurderOnSurface
import dev.projectcro.munin.ui.theme.MurderOutline
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.MurderSurface2
import dev.projectcro.munin.ui.theme.Muted
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ALL_ZONES: List<String> by lazy { ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc") && !it.startsWith("SystemV") }.sorted() }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BirthScreen(s: Settings, r: Report?, onSave: (Settings) -> Unit, onReset: () -> Unit) {
    var date by remember(s) { mutableStateOf(s.birthDate) }
    var time by remember(s) { mutableStateOf(s.birthTime) }
    var zone by remember(s) { mutableStateOf(s.birthZone) }
    var bLat by remember(s) { mutableStateOf(s.birthLat) }
    var bLon by remember(s) { mutableStateOf(s.birthLon) }
    var lat by remember(s) { mutableStateOf(s.lat) }
    var lon by remember(s) { mutableStateOf(s.lon) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var zoneFocus by remember { mutableStateOf(false) }

    val draft = s.copy(birthDate = date, birthTime = time, birthZone = zone, birthLat = bLat, birthLon = bLon, lat = lat, lon = lon)
    val instant = draft.birthInstant()
    val zoneOk = runCatching { ZoneId.of(zone) }.isSuccess

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        SectionCard("Birth moment") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerButton("Date", runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())) }.getOrDefault(date), Modifier.weight(1.2f)) { showDate = true }
                PickerButton("Time", runCatching { LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())) }.getOrDefault(time), Modifier.weight(1f)) { showTime = true }
            }
            Row(Modifier.padding(top = 10.dp)) { LearnText("Birth time zone", "utc-offset", size = 11) }
            Field(zone, { zone = it; zoneFocus = true }, "e.g. America/New_York", isError = !zoneOk)
            if (zoneFocus && zone.length >= 2) {
                val q = zone.lowercase()
                val matches = ALL_ZONES.filter { q in it.lowercase() && it != zone }.take(5)
                matches.forEach { z ->
                    Text(z.replace('_', ' '), color = MurderOnSurface, fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().clickable { zone = z; zoneFocus = false }.padding(vertical = 8.dp, horizontal = 4.dp))
                }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    LearnText("Birth latitude", "birth-coords", size = 11)
                    Field(bLat, { bLat = it }, "optional, e.g. 40.71", numeric = true)
                }
                Column(Modifier.weight(1f)) {
                    LearnText("Birth longitude", "birth-coords", size = 11)
                    Field(bLon, { bLon = it }, "e.g. -74.01", numeric = true)
                }
            }
            Hint(
                if (instant != null) "Instant: ${instant.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))} UTC (DST applied automatically)"
                else "Check the time zone name.",
                Modifier.padding(top = 8.dp),
            )
        }

        SectionCard("Current location (manual, never transmitted)", "alt-az") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) { Hint("Latitude"); Field(lat, { lat = it }, "e.g. 40.71", numeric = true) }
                Column(Modifier.weight(1f)) { Hint("Longitude"); Field(lon, { lon = it }, "e.g. -74.01", numeric = true) }
            }
            Hint("North and east are positive; south and west negative.", Modifier.padding(top = 6.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { if (instant != null) onSave(draft) }, enabled = instant != null,
                    colors = ButtonDefaults.buttonColors(containerColor = MurderPrimary, contentColor = MurderOnBackground)) { Text("Save") }
                OutlinedButton(onClick = onReset) { Text("Reset", color = MurderOnSurface) }
            }
        }

        if (r != null) {
            val b = r.birth
            SectionCard("Moon at your birth") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MoonDisc(b.phase, b.fraction, 84.dp, s.south)
                    Column(Modifier.padding(start = 14.dp)) {
                        LearnText(Lunar.phaseName(b.phase), "phase", color = MurderOnBackground, size = 17)
                        FlowRow {
                            LearnText("${Fmt.num(b.fraction * 100, 1)}% lit", "illumination", size = 12)
                            Hint(" · ")
                            LearnText("phase ${Fmt.num(b.phase, 1)}°", "phase-angle", size = 12)
                        }
                        LearnText("${Fmt.num(b.distanceKm, 0)} km away", "distance", size = 12)
                    }
                }
                Frame.values().forEach { f ->
                    val (n, d) = placeOf(b.pos, f)
                    InfoRow(f.short, "$n $d", f.glossaryKey)
                }
                r.birthSky?.let { bs ->
                    InfoRow("Above your birthplace", "${if (bs.altitude > 0) "up" else "below horizon"} · alt ${Fmt.num(bs.altitude, 1)}°, az ${Fmt.num(bs.azimuth, 0)}°", "alt-az", showDivider = false)
                } ?: Hint("Add birth coordinates to see whether the Moon was up when you were born.", Modifier.padding(top = 6.dp))
            }
        }

        SectionCard("Offline") {
            LearnText("Counts and positions are geocentric", "geocentric", size = 12)
            Hint("Computed on-device with Astronomy Engine (accurate to about 1 arcminute). Munin has no network or location permission.", Modifier.padding(top = 4.dp))
        }
    }

    if (showDate) {
        val init = runCatching { LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = init)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (showTime) {
        val lt = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.NOON)
        val state = rememberTimePickerState(lt.hour, lt.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = { TextButton(onClick = { time = "%02d:%02d".format(state.hour, state.minute); showTime = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel") } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
private fun PickerButton(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier) {
        Hint(label)
        OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = MurderSurface2, contentColor = MurderOnBackground),
            border = androidx.compose.foundation.BorderStroke(1.dp, MurderOutline),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)) { Text(value, fontSize = 14.sp) }
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String, numeric: Boolean = false, isError: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, isError = isError,
        placeholder = { Text(placeholder, color = Muted, fontSize = 13.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Ascii else KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MurderSurface2, unfocusedContainerColor = MurderSurface2,
            focusedBorderColor = MurderPrimary, unfocusedBorderColor = MurderOutline,
            focusedTextColor = MurderOnBackground, unfocusedTextColor = MurderOnBackground,
        ),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}
