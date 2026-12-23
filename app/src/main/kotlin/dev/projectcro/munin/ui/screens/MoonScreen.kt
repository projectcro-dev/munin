package dev.projectcro.munin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.astro.apsisName
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.ui.components.Fmt
import dev.projectcro.munin.ui.components.Hint
import dev.projectcro.munin.ui.components.InfoRow
import dev.projectcro.munin.ui.components.LearnText
import dev.projectcro.munin.ui.components.LocalLearn
import dev.projectcro.munin.ui.components.MetricGrid
import dev.projectcro.munin.ui.components.MetricItem
import dev.projectcro.munin.ui.components.MiniMoon
import dev.projectcro.munin.ui.components.MoonDisc
import dev.projectcro.munin.ui.components.SectionCard
import dev.projectcro.munin.ui.components.glossaryKey
import dev.projectcro.munin.ui.components.label
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MurderOnBackground
import dev.projectcro.munin.ui.theme.Muted

/** Name + degree of a position in the selected frame, e.g. "Gemini 103°16′" or "♋ Cancer 13°26′". */
fun placeOf(pos: dev.projectcro.munin.astro.FramePos, frame: Frame): Pair<String, String> = when (frame) {
    Frame.IAU -> pos.constellation to Fmt.deg(pos.star)
    else -> {
        val lon = pos.lon(frame)
        val i = Lunar.signOf(lon)
        "${Lunar.SIGN_GLYPHS[i]} ${Lunar.SIGNS[i]}" to Fmt.deg(lon % 30)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoonHero(r: Report, frame: Frame, mirror: Boolean, moonSize: androidx.compose.ui.unit.Dp) {
    val n = r.now
    val (pname, pdeg) = placeOf(n.pos, frame)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        MoonDisc(n.phase, n.fraction, moonSize, mirror, crow = true)
        LearnText(Lunar.phaseName(n.phase), "phase", color = MurderOnBackground, size = 22, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(top = 4.dp)) {
            LearnText("${Fmt.num(n.fraction * 100, 1)}% lit", "illumination", "${Fmt.num(n.fraction * 100, 1)}%")
            Text(" · ", color = Muted, fontSize = 13.sp)
            LearnText("day ${r.moonAgeDays.toInt() + 1}", "lunar-day", "day ${r.moonAgeDays.toInt() + 1}")
            Text(" of ", color = Muted, fontSize = 13.sp)
            LearnText("lunation ${r.lunation}", "lunation", "${r.lunation}")
            Text(" · ", color = Muted, fontSize = 13.sp)
            LearnText("$pname $pdeg", frame.glossaryKey, "$pname $pdeg")
        }
    }
}

@Composable
fun LunarAgeLine(r: Report, big: Int = 30) {
    val learn = LocalLearn.current
    val a = r.lunarAge
    Text(buildAnnotatedString {
        fun part(n: Int, unit: String) {
            withStyle(SpanStyle(color = MurderOnBackground, fontSize = big.sp, fontWeight = FontWeight.SemiBold)) { append("$n") }
            withStyle(SpanStyle(color = Muted, fontSize = (big / 2.1).sp)) { append(" $unit") }
        }
        part(a.years, "lunar yrs"); append("  ·  "); part(a.moon, "moon"); append("  ·  "); part(a.day, "day")
    }, color = MurderOnBackground, modifier = Modifier.clickable { learn("lunar-age", "${a.years} lunar years · moon ${a.moon} · day ${a.day}") })
}

@Composable
fun MoonScreen(r: Report, frame: Frame, mirror: Boolean) {
    val n = r.now
    val t = n.time
    val (pname, pdeg) = placeOf(n.pos, frame)
    BoxWithConstraints {
        val moonSize = min(210.dp, maxWidth * 0.55f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            MoonHero(r, frame, mirror, moonSize)

            SectionCard("Your lunar age", "lunar-age") {
                LunarAgeLine(r)
                Column(Modifier.padding(top = 10.dp)) {
                    MetricGrid(listOf(
                        MetricItem("Synodic months", Fmt.num(r.counts.synodic, 4), "synodic"),
                        MetricItem("Sidereal months", Fmt.num(r.counts.sidereal, 4), "sidereal"),
                        MetricItem("Days lived", Fmt.num(r.elapsedDays, 2), "days-lived"),
                        MetricItem("Solar years", Fmt.num(r.solarYears, 3), "solar-years"),
                    ))
                }
                InfoRow("◆  Next lunar birthday", "in ${Fmt.until(r.nextPhaseReturn, t)}\n${Fmt.whenOf(r.nextPhaseReturn)}", "lunar-birthday")
                InfoRow("✦  Next moon return", "in ${Fmt.until(r.nextSiderealReturn, t)}\n${Fmt.whenOf(r.nextSiderealReturn)}", "moon-return", showDivider = false)
            }

            SectionCard("Moon now") {
                MetricGrid(listOf(
                    MetricItem("Distance", Fmt.num(n.distanceKm, 0), "distance", "km"),
                    MetricItem("Apparent size", "${Fmt.num(n.diameterDeg * 60, 2)}′", "apparent-size"),
                    MetricItem(frame.label, "$pname $pdeg", frame.glossaryKey),
                    MetricItem("Ecliptic lat", "${Fmt.num(n.pos.tropLat, 2)}°", "ecliptic-lat"),
                    MetricItem("RA / Dec (J2000)", "${Fmt.num(n.pos.ra, 2)}h / ${Fmt.num(n.pos.dec, 1)}°", "ra-dec"),
                    MetricItem("Libration lon / lat", "${Fmt.num(n.libLon, 1)}° / ${Fmt.num(n.libLat, 1)}°", "libration"),
                    MetricItem("Phase angle", "${Fmt.num(n.phase, 1)}°", "phase-angle"),
                    MetricItem("Magnitude", Fmt.num(n.magnitude, 2), "magnitude"),
                ))
            }

            SectionCard("Your sky") {
                val sky = r.sky
                if (sky == null) Hint("Enter your location under Birth → Current location for moonrise/set and altitude.")
                else {
                    InfoRow("Altitude / azimuth", "${Fmt.num(sky.altitude, 1)}° / ${Fmt.num(sky.azimuth, 0)}°${if (sky.altitude > 0) "  · up" else ""}", "alt-az")
                    InfoRow("Next moonrise", sky.nextRise?.let { Fmt.whenOf(it) } ?: "—", "moonrise")
                    InfoRow("Next moonset", sky.nextSet?.let { Fmt.whenOf(it) } ?: "—", "moonrise", showDivider = false)
                }
            }

            SectionCard("Coming up") {
                r.quarters.forEach { q ->
                    InfoRow(Lunar.QUARTER_NAMES[q.quarter], "${Fmt.whenOf(q.time)}\nin ${Fmt.until(q.time, t)}", "quarters",
                        leading = { MiniMoon(Lunar.QUARTER_PHASE[q.quarter], 20.dp, mirror) })
                }
                InfoRow("${apsisName(r.nextApsis)}  ${Fmt.num(r.nextApsis.distanceKm, 0)} km", Fmt.whenOf(r.nextApsis.time), "apsis")
                InfoRow(if (r.nextNode.kind == io.github.cosinekitty.astronomy.NodeEventKind.Ascending) "Ascending node" else "Descending node",
                    Fmt.whenOf(r.nextNode.time), "node", showDivider = false)
            }
        }
    }
}

/**
 * Compact glance for small windows such as the Galaxy Z Flip cover screen:
 * the crow moon, phase, lunar age and next lunar birthday. Unfolding continues to the full app.
 */
@Composable
fun CoverScreen(r: Report, frame: Frame, mirror: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val moonSize = min(maxWidth * 0.5f, maxHeight * 0.36f)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("MUNIN", color = MurderOnBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            MoonHero(r, frame, mirror, moonSize)
            Column(Modifier.padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LunarAgeLine(r, big = 20)
                LearnText("◆ lunar birthday in ${Fmt.until(r.nextPhaseReturn, r.now.time)}", "lunar-birthday",
                    Fmt.whenOf(r.nextPhaseReturn), color = Gold, size = 13, modifier = Modifier.padding(top = 8.dp))
                Text("Unfold for the full Munin", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}
