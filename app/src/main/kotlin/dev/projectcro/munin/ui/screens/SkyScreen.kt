package dev.projectcro.munin.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.astro.BodyPos
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.ui.components.EclipticStrip
import dev.projectcro.munin.ui.components.Fmt
import dev.projectcro.munin.ui.components.Hint
import dev.projectcro.munin.ui.components.InfoRow
import dev.projectcro.munin.ui.components.LearnText
import dev.projectcro.munin.ui.components.SectionCard
import dev.projectcro.munin.ui.components.glossaryKey
import dev.projectcro.munin.ui.components.label
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MurderOnSurface
import dev.projectcro.munin.ui.theme.Muted
import io.github.cosinekitty.astronomy.Time
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkyScreen(r: Report, frame: Frame, corvusNext: (Time) -> Time?) {
    val t = r.now.time
    val bodies = Lunar.skyBodies(t)
    val corvus by produceState<Time?>(null, t.ut.toLong()) { value = withContext(Dispatchers.Default) { corvusNext(t) } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        SectionCard("Ecliptic · ${frame.label}", "ecliptic") {
            EclipticStrip(r, bodies, frame)
            FlowRow(Modifier.padding(top = 6.dp)) {
                if (frame == Frame.IAU) {
                    Hint("Real ")
                    LearnText("IAU constellation", "iau", size = 12)
                    Hint(" boundaries along the ecliptic (13, incl. ")
                    LearnText("Ophiuchus", "ophiuchus", size = 12)
                    Hint(").")
                } else {
                    Hint("Upper band: 30° signs. Lower band: the actual constellations behind them. The offset is ")
                    LearnText("precession", "precession", size = 12)
                    if (frame == Frame.SIDEREAL) { Hint(" net of the Lahiri "); LearnText("ayanamsa", "ayanamsa", size = 12) }
                    Hint(".")
                }
            }
        }

        SectionCard("Positions") {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Text("", Modifier.weight(1f))
                Box(Modifier.weight(1.3f)) { LearnText(if (frame == Frame.IAU) "Ecliptic longitude" else "Sign", if (frame == Frame.IAU) "ecliptic" else frame.glossaryKey, size = 11) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { LearnText("Constellation", "iau", size = 11) }
            }
            bodies.forEach { PositionRow("${it.glyph} ${it.name}", it, frame, false) }
            PositionRow("☾ Birth moon", BodyPos("Birth moon", "☾", r.birth.pos), frame, true)
            Row(Modifier.padding(top = 8.dp)) {
                Hint("Right column: actual IAU constellation the body sits in. ")
            }
            FlowRow {
                LearnText("Ayanamsa", "ayanamsa", "${Fmt.deg(r.ayanamsa)}", size = 12)
                Hint(" now ${Fmt.deg(r.ayanamsa)}.")
            }
        }

        SectionCard("Corvus watch") {
            InfoRow("Next Moon in Corvus, the Crow",
                corvus?.let { "${Fmt.day(it)}\nin ${Fmt.until(it, t)}" } ?: "searching…", "corvus", showDivider = false)
        }

        SectionCard("Coming later") {
            Hint("Full star map: bundled bright-star catalog plus constellation lines, an alt/az sky dome for your location, and the Moon's path across the night. Everything still offline.")
        }
    }
}

@Composable
private fun PositionRow(name: String, b: BodyPos, frame: Frame, gold: Boolean) {
    val (pname, pdeg) = placeOf(b.pos, frame)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(name, color = if (gold) Gold else MurderOnSurface, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(if (frame == Frame.IAU) "λ $pdeg" else "$pname $pdeg", color = MurderOnSurface, fontSize = 13.sp, modifier = Modifier.weight(1.3f))
        Text(b.pos.constellation, color = Muted, fontSize = 12.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}
