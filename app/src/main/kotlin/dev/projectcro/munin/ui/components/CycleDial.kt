package dev.projectcro.munin.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MoonLight
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.Muted
import dev.projectcro.munin.ui.theme.SunOrange
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** A labelled arc of the ecliptic in the current frame (degrees). */
data class Segment(val a1: Double, val a2: Double, val label: String, val name: String)

fun frameSegments(frame: Frame): List<Segment> = when (frame) {
    Frame.IAU -> Lunar.eclipticConstellations.map { Segment(it.start, it.end, it.symbol, it.name) }
    else -> Lunar.SIGNS.mapIndexed { i, s -> Segment(i * 30.0, i * 30.0 + 30, Lunar.SIGN_GLYPHS[i], s) }
}

/** Angle 0 at top, clockwise, in dial units (viewBox -185..185). */
private fun polar(c: Offset, u: Float, rad: Float, deg: Double): Offset {
    val a = deg * PI / 180
    return Offset(c.x + rad * u * sin(a).toFloat(), c.y - rad * u * cos(a).toFloat())
}

private fun DrawScope.label(tm: TextMeasurer, text: String, at: Offset, size: TextUnit, color: Color, weight: FontWeight = FontWeight.Normal) {
    val layout = tm.measure(text, TextStyle(fontSize = size, color = color, fontWeight = weight))
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}

/**
 * Two-ring dial. Outer ring: synodic month (phase, new moon at top) with now (purple) and birth (gold) markers.
 * Inner ring: ecliptic in the selected frame with Moon (white), birth Moon (gold) and Sun (orange).
 * Tapping a ring or the centre counts opens its definition.
 */
@Composable
fun CycleDial(r: Report, frame: Frame, mirror: Boolean, onLearn: (String, String) -> Unit) {
    val tm = rememberTextMeasurer()
    val segments = frameSegments(frame)
    Canvas(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(r.counts.synodic) {
                detectTapGestures { p ->
                    val u = size.width / 370f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val d = hypot(p.x - c.x, p.y - c.y) / u
                    when {
                        d >= 124 -> onLearn("synodic-ring", "")
                        d >= 86 -> onLearn("frame-ring", "")
                        d < 70 && p.y < c.y + 8 * u -> onLearn("synodic", Fmt.num(r.counts.synodic, 4))
                        d < 70 -> onLearn("sidereal", Fmt.num(r.counts.sidereal, 4))
                    }
                }
            }
    ) {
        val u = size.width / 370f
        val c = center
        fun sp(units: Float) = (units * u).toSp()

        // synodic ring: 30 lunar-day segments shaded by illumination
        for (i in 0 until 30) {
            val a1 = i * 12.0
            val lit = (1 - cos((a1 + 6) * PI / 180)) / 2
            val k = (28 + lit * 120).roundToInt()
            drawArc(
                Color(k, (k * .86).roundToInt(), (k * 1.08).roundToInt().coerceAtMost(255)),
                startAngle = (a1 - 90 + .4).toFloat(), sweepAngle = 11.2f, useCenter = false,
                topLeft = Offset(c.x - 141 * u, c.y - 141 * u), size = androidx.compose.ui.geometry.Size(282 * u, 282 * u),
                style = Stroke(width = 22 * u),
            )
        }
        for (q in 0 until 8) drawMiniMoon(q * 45.0, polar(c, u, 168f, q * 45.0), 9 * u, mirror)

        // frame ring
        segments.forEachIndexed { i, s ->
            drawArc(
                if (i % 2 == 1) Color(0xFF1F1D26) else Color(0xFF2A2633),
                startAngle = (s.a1 - 90).toFloat(), sweepAngle = (s.a2 - s.a1).toFloat(), useCenter = false,
                topLeft = Offset(c.x - 103 * u, c.y - 103 * u), size = androidx.compose.ui.geometry.Size(206 * u, 206 * u),
                style = Stroke(width = 26 * u),
            )
            if (s.a2 - s.a1 > 9) label(tm, s.label, polar(c, u, 103f, (s.a1 + s.a2) / 2), sp(if (frame == Frame.IAU) 9f else 12f), Color(0xFFA49CB0))
        }

        // markers
        fun tick(deg: Double, col: Color) = drawLine(col, polar(c, u, 126f, deg), polar(c, u, 156f, deg), strokeWidth = 2 * u)
        fun dot(rad: Float, deg: Double, fill: Color, r0: Float, stroke: Color = Color.Black) {
            val p = polar(c, u, rad, deg)
            drawCircle(fill, r0 * u, p)
            drawCircle(stroke, r0 * u, p, style = Stroke(1.5f * u))
        }
        tick(r.birth.phase, Gold); dot(141f, r.birth.phase, Gold, 5f)
        tick(r.now.phase, Color.White); dot(141f, r.now.phase, MurderPrimary, 7f, Color.White)
        dot(123f, r.sun.lon(frame), SunOrange, 5f)
        dot(123f, r.birth.pos.lon(frame), Gold, 5f)
        dot(123f, r.now.pos.lon(frame), MoonLight, 6f, MurderPrimary)

        // centre
        label(tm, "SYNODIC", Offset(c.x, c.y - 30 * u), sp(10f), Muted)
        label(tm, Fmt.num(r.counts.synodic, 3), Offset(c.x, c.y - 10 * u), sp(24f), Color.White, FontWeight.SemiBold)
        label(tm, "SIDEREAL", Offset(c.x, c.y + 18 * u), sp(10f), Muted)
        label(tm, Fmt.num(r.counts.sidereal, 3), Offset(c.x, c.y + 36 * u), sp(18f), MoonLight)
    }
}
