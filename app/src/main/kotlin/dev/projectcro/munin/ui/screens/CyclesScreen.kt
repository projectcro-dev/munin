package dev.projectcro.munin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.ui.components.CycleDial
import dev.projectcro.munin.ui.components.Fmt
import dev.projectcro.munin.ui.components.InfoRow
import dev.projectcro.munin.ui.components.LearnText
import dev.projectcro.munin.ui.components.LocalLearn
import dev.projectcro.munin.ui.components.ProgressBar
import dev.projectcro.munin.ui.components.SectionCard
import dev.projectcro.munin.ui.components.label
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MoonLight
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.SunOrange
import kotlin.math.floor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CyclesScreen(r: Report, frame: Frame, mirror: Boolean) {
    val c = r.counts
    val t = r.now.time
    val learn = LocalLearn.current
    fun pct(x: Double) = (x % 1) * 100
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        SectionCard {
            CycleDial(r, frame, mirror, learn)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                LearnText("● phase now", "synodic-ring", color = MurderPrimary, size = 11)
                LearnText("● birth phase / birth moon", "lunar-birthday", color = Gold, size = 11)
                LearnText("● moon position", "frame-ring", color = MoonLight, size = 11)
                LearnText("● sun", "ecliptic", color = SunOrange, size = 11)
            }
            LearnText("Outer ring: synodic month (phase, new moon at top)", "synodic-ring", size = 12, modifier = Modifier.padding(top = 8.dp))
            LearnText("Inner ring: ${frame.label} along the ecliptic", "frame-ring", size = 12, modifier = Modifier.padding(top = 4.dp))
        }

        SectionCard("Current cycles since birth") {
            InfoRow("Synodic · lunation ${floor(c.synodic).toInt() + 1}", "${Fmt.num(pct(c.synodic), 1)}%", "synodic", showDivider = false)
            ProgressBar((pct(c.synodic) / 100).toFloat())
            InfoRow("Sidereal · orbit ${floor(c.sidereal).toInt() + 1}", "${Fmt.num(pct(c.sidereal), 1)}%", "sidereal", showDivider = false)
            ProgressBar((pct(c.sidereal) / 100).toFloat())
            InfoRow("Lunar year ${floor(c.lunarYears).toInt() + 1} · moon ${r.lunarAge.moon} of 12", "${Fmt.num(pct(c.lunarYears), 1)}%", "lunar-year", showDivider = false)
            ProgressBar((pct(c.lunarYears) / 100).toFloat(), gold = true)
        }

        SectionCard("Month types") {
            InfoRow("Synodic · phase → phase", "${Fmt.num(c.synodic, 4)}\n${Fmt.num(Lunar.SYNODIC, 3)} d", "synodic")
            InfoRow("Sidereal · star → star", "${Fmt.num(c.sidereal, 4)}\n${Fmt.num(Lunar.SIDEREAL, 3)} d", "sidereal")
            InfoRow("Tropical · equinox frame", "${Fmt.num(c.tropical, 4)}\n${Fmt.num(Lunar.TROPICAL, 3)} d", "tropical-month")
            InfoRow("Anomalistic · perigee, mean", "≈${Fmt.num(c.anomalistic, 2)}\n${Fmt.num(Lunar.ANOMALISTIC, 3)} d", "anomalistic")
            InfoRow("Draconic · node, mean", "≈${Fmt.num(c.draconic, 2)}\n${Fmt.num(Lunar.DRACONIC, 3)} d", "draconic", showDivider = false)
        }

        SectionCard("Returns") {
            InfoRow("◆  Lunar birthday (synodic ${floor(c.synodic).toInt() + 1})", "${Fmt.whenOf(r.nextPhaseReturn)}\nin ${Fmt.until(r.nextPhaseReturn, t)}", "lunar-birthday")
            InfoRow("✦  Moon return (sidereal ${floor(c.sidereal).toInt() + 1})", "${Fmt.whenOf(r.nextSiderealReturn)}\nin ${Fmt.until(r.nextSiderealReturn, t)}", "moon-return")
            InfoRow("✧  Tropical return", "${Fmt.whenOf(r.nextTropicalReturn)}\nin ${Fmt.until(r.nextTropicalReturn, t)}", "tropical-return")
            InfoRow("❂  Lunar year ${floor(c.lunarYears).toInt() + 1}", "${Fmt.whenOf(r.nextLunarYear)}\nin ${Fmt.until(r.nextLunarYear, t)}", "lunar-year", showDivider = false)
        }
    }
}
