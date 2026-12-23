package dev.projectcro.munin

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.data.SettingsStore
import kotlinx.coroutines.runBlocking
import dev.projectcro.munin.ui.components.Fmt
import dev.projectcro.munin.ui.components.Hint
import dev.projectcro.munin.ui.components.LearnText
import dev.projectcro.munin.ui.components.LocalLearn
import dev.projectcro.munin.ui.components.MuninSheet
import dev.projectcro.munin.ui.components.short
import dev.projectcro.munin.ui.screens.BirthScreen
import dev.projectcro.munin.ui.screens.CalendarScreen
import dev.projectcro.munin.ui.screens.CoverScreen
import dev.projectcro.munin.ui.screens.CyclesScreen
import dev.projectcro.munin.ui.screens.MoonScreen
import dev.projectcro.munin.ui.screens.SkyScreen
import dev.projectcro.munin.ui.theme.MurderBackground
import dev.projectcro.munin.ui.theme.MurderOnBackground
import dev.projectcro.munin.ui.theme.MurderOutline
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.MurderPrimaryDark
import dev.projectcro.munin.ui.theme.MurderSurface
import dev.projectcro.munin.ui.theme.MurderSurface2
import dev.projectcro.munin.ui.theme.MuninTheme
import dev.projectcro.munin.ui.theme.Muted

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyDemoExtras()
        setContent { MuninTheme { MuninApp() } }
    }

    /**
     * Debug builds only: preload settings for scripted demo recordings, e.g.
     * adb shell am start -n dev.projectcro.munin/.MainActivity --es demo_date 1990-06-15 --es demo_time 10:30
     *   --es demo_zone America/New_York --es demo_blat 40.71 --es demo_blon -74.01 --ez demo_welcome true
     */
    private fun applyDemoExtras() {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val x = intent?.extras ?: return
        if (x.keySet().none { it.startsWith("demo_") }) return
        runBlocking {
            SettingsStore(applicationContext).update { s ->
                s.copy(
                    birthDate = x.getString("demo_date") ?: s.birthDate,
                    birthTime = x.getString("demo_time") ?: s.birthTime,
                    birthZone = x.getString("demo_zone") ?: s.birthZone,
                    birthLat = x.getString("demo_blat") ?: s.birthLat,
                    birthLon = x.getString("demo_blon") ?: s.birthLon,
                    lat = x.getString("demo_lat") ?: s.lat,
                    lon = x.getString("demo_lon") ?: s.lon,
                    frame = x.getString("demo_frame")?.let { runCatching { Frame.valueOf(it) }.getOrNull() } ?: s.frame,
                    welcomeSeen = if (x.getBoolean("demo_welcome", false)) false else s.welcomeSeen,
                )
            }
        }
    }
}

/**
 * Small, near-square windows (e.g. Galaxy Z Flip cover screen, ~360x400 dp) get the compact glance.
 * Landscape phones are short but wide, so they keep the full layout.
 */
@Composable
private fun isCoverWindow(): Boolean {
    val cfg = LocalConfiguration.current
    return cfg.screenWidthDp < 600 && cfg.screenHeightDp < 560
}

@Composable
fun MuninApp(vm: MuninViewModel = viewModel()) {
    val settings by vm.settings.collectAsState()
    val reportState by vm.report.collectAsState()
    val tab by vm.tab.collectAsState()
    val shift by vm.shiftHours.collectAsState()
    val sheet by vm.sheet.collectAsState()
    val s = settings
    val cover = isCoverWindow()

    CompositionLocalProvider(LocalLearn provides { key, value -> vm.learn(key, value) }) {
        Column(Modifier.fillMaxSize().background(MurderBackground)) {
            if (!cover) TopBar(s?.frame ?: Frame.IAU, onFrame = vm::setFrame, onIndex = vm::openIndex, onBrand = vm::openWelcome)

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val rs = reportState) {
                    ReportState.Loading -> Hint("Reading the sky…", Modifier.align(Alignment.Center))
                    is ReportState.Error -> if (tab != Tab.BIRTH && !cover) Hint(rs.message, Modifier.align(Alignment.Center).padding(24.dp))
                    is ReportState.Ready -> if (s != null) {
                        val r = rs.report
                        val mirror = s.south
                        if (cover) CoverScreen(r, s.frame, mirror)
                        else when (tab) {
                            Tab.MOON -> MoonScreen(r, s.frame, mirror)
                            Tab.CYCLES -> CyclesScreen(r, s.frame, mirror)
                            Tab.CALENDAR -> CalendarScreen(r.birth, s.frame, mirror, r.now.time, s.observer)
                            Tab.SKY -> SkyScreen(r, s.frame, vm::corvusNext)
                            Tab.BIRTH -> {}
                        }
                    }
                }
                if (tab == Tab.BIRTH && !cover && s != null) {
                    BirthScreen(s, (reportState as? ReportState.Ready)?.report,
                        onSave = { new -> vm.saveSettings { new } }, onReset = { vm.resetSettings() })
                }
            }

            if (!cover) {
                if (tab != Tab.BIRTH) Scrubber(shift, onShift = { vm.shiftHours.value = it }, nowLabel = if (shift == 0f) "live" else Fmt.whenOf(vm.nowTime()))
                BottomNav(tab) { vm.tab.value = it }
            }
        }

        MuninSheet(
            sheet = sheet, glossary = vm.glossary,
            onLearn = { vm.learn(it) }, onIndex = vm::openIndex, onWelcome = vm::openWelcome,
            onBack = vm::back, onClose = vm::closeSheet, onWelcomeDone = vm::dismissWelcome,
        )
    }
}

@Composable
private fun TopBar(frame: Frame, onFrame: (Frame) -> Unit, onIndex: () -> Unit, onBrand: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("MUNIN", color = MurderOnBackground, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.5.sp,
            modifier = Modifier.clickable(onClick = onBrand).padding(vertical = 6.dp))
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(28.dp).clip(CircleShape).border(1.dp, MurderOutline, CircleShape).clickable(onClick = onIndex),
            contentAlignment = Alignment.Center,
        ) { Text("?", color = Muted, fontSize = 13.sp) }
        Spacer(Modifier.width(8.dp))
        Row(Modifier.clip(RoundedCornerShape(50)).background(MurderSurface).padding(3.dp)) {
            Frame.values().forEach { f ->
                Text(
                    f.short, fontSize = 11.sp,
                    color = if (f == frame) MurderOnBackground else Muted,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (f == frame) MurderPrimaryDark else Color.Transparent)
                        .clickable { onFrame(f) }.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun Scrubber(shift: Float, onShift: (Float) -> Unit, nowLabel: String) {
    Row(Modifier.fillMaxWidth().background(Color(0xFF101010)).padding(horizontal = 12.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            onClick = { onShift(0f) }, border = BorderStroke(0.dp, MurderSurface2),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = MurderSurface2, contentColor = MurderOnBackground),
            shape = RoundedCornerShape(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
        ) { Text("Now", fontSize = 12.sp) }
        Slider(
            value = shift, onValueChange = { onShift(Math.round(it).toFloat()) }, valueRange = -720f..720f,
            colors = SliderDefaults.colors(thumbColor = MurderPrimary, activeTrackColor = MurderPrimary, inactiveTrackColor = Color(0xFF3A3540)),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        Box(Modifier.width(92.dp), contentAlignment = Alignment.CenterEnd) { LearnText(nowLabel, "time-travel", size = 11, style = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.End)) }
    }
}

@Composable
private fun BottomNav(tab: Tab, onTab: (Tab) -> Unit) {
    NavigationBar(containerColor = Color(0xFF121212), tonalElevation = 0.dp) {
        Tab.values().forEach { t ->
            NavigationBarItem(
                selected = t == tab, onClick = { onTab(t) },
                icon = { Text(t.glyph, fontSize = 18.sp) },
                label = { Text(t.label, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MurderOnBackground, selectedTextColor = MurderOnBackground,
                    unselectedIconColor = Muted, unselectedTextColor = Muted, indicatorColor = MurderPrimaryDark,
                ),
            )
        }
    }
}

