package dev.projectcro.munin.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.projectcro.munin.astro.BodyPos
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MoonLight
import dev.projectcro.munin.ui.theme.SunOrange

private const val PX_PER_DEG = 3f

/**
 * Horizontally scrolling 360° strip of the ecliptic in the selected frame. IAU frame shows the real
 * constellation band; zodiac frames show 30° signs above the constellations actually behind them.
 * Bodies are nudged up/down by ecliptic latitude (3 dp per degree).
 */
@Composable
fun EclipticStrip(r: Report, bodies: List<BodyPos>, frame: Frame) {
    val tm = rememberTextMeasurer()
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val heightDp = if (frame == Frame.IAU) 128 else 144
    val t = r.now.time
    // offset to place J2000 constellation boundaries in the selected frame
    val prec = (t.tt / 365.25) * 50.29 / 3600
    val off = when (frame) { Frame.IAU -> 0.0; Frame.TROPICAL -> prec; Frame.SIDEREAL -> prec - r.ayanamsa }

    LaunchedEffect(frame) {
        with(density) { scroll.scrollTo(((Lunar.mod(r.now.pos.lon(frame), 360.0) * PX_PER_DEG).dp.toPx() - 150.dp.toPx()).toInt().coerceAtLeast(0)) }
    }

    Box(Modifier.horizontalScroll(scroll)) {
        Canvas(Modifier.width((360 * PX_PER_DEG).dp).height(heightDp.dp)) {
            val k = PX_PER_DEG.dp.toPx()
            val mid = 58.dp.toPx()
            fun x(lon: Double) = (Lunar.mod(lon, 360.0) * k).toFloat()
            fun band(y: Float, h: Float, segs: List<Segment>, a: Color, b: Color, labelCol: Color) {
                segs.forEachIndexed { i, g ->
                    for (shift in listOf(0.0, -360.0, 360.0)) {
                        val x1 = ((g.a1 + shift) * k).toFloat()
                        val x2 = ((g.a2 + shift) * k).toFloat()
                        if (x2 < 0 || x1 > size.width) continue
                        drawRect(if (i % 2 == 1) a else b, Offset(x1, y), Size(x2 - x1, h))
                        if (x2 - x1 > 30.dp.toPx()) {
                            val lay = tm.measure(g.name, TextStyle(fontSize = 11.dp.toSp(), color = labelCol))
                            drawText(lay, topLeft = Offset((x1 + x2) / 2 - lay.size.width / 2, y + h / 2 - lay.size.height / 2))
                        }
                    }
                }
            }
            val iau = Lunar.eclipticConstellations.map { Segment(it.start + off, it.end + off, it.symbol, it.name) }
            if (frame == Frame.IAU) band(98.dp.toPx(), 26.dp.toPx(), iau, Color(0xFF1F1D26), Color(0xFF2A2633), Color(0xFFB8AFC6))
            else {
                band(98.dp.toPx(), 22.dp.toPx(), Lunar.SIGNS.mapIndexed { i, n -> Segment(i * 30.0, i * 30.0 + 30, "", "${Lunar.SIGN_GLYPHS[i]} $n") },
                    Color(0xFF2A1F33), Color(0xFF35263F), Color(0xFFD6C4E4))
                band(122.dp.toPx(), 18.dp.toPx(), iau, Color(0xFF1A1A1F), Color(0xFF222228), Color(0xFF7E788A))
            }

            drawLine(Color(0xFF333333), Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            for (d in 0 until 360 step 30) {
                val lay = tm.measure("$d°", TextStyle(fontSize = 9.dp.toSp(), color = Color(0xFF666666)))
                drawText(lay, topLeft = Offset(d * k + 2.dp.toPx(), 2.dp.toPx()))
                drawLine(Color(0xFF222222), Offset(d * k, 16.dp.toPx()), Offset(d * k, 96.dp.toPx()), 1.dp.toPx())
            }

            // birth moon
            val nb = r.birth.pos
            val bp = Offset(x(nb.lon(frame)), mid - (nb.tropLat * 3).toFloat().dp.toPx())
            drawCircle(Gold, 7.dp.toPx(), bp, style = Stroke(1.5f.dp.toPx()))
            tm.measure("birth ☾", TextStyle(fontSize = 9.dp.toSp(), color = Gold)).let { drawText(it, topLeft = Offset(bp.x - it.size.width / 2, bp.y - 22.dp.toPx())) }

            bodies.forEachIndexed { i, bd ->
                val col = when (bd.name) { "Sun" -> SunOrange; "Moon" -> MoonLight; else -> Color(0xFFB79CD0) }
                val big = bd.name == "Sun" || bd.name == "Moon"
                val p = Offset(x(bd.pos.lon(frame)), mid - (bd.pos.tropLat * 3).toFloat().dp.toPx())
                val g = tm.measure(bd.glyph, TextStyle(fontSize = (if (big) 17 else 13).dp.toSp(), color = col))
                drawText(g, topLeft = Offset(p.x - g.size.width / 2, p.y - g.size.height / 2))
                val n = tm.measure(bd.name, TextStyle(fontSize = 8.dp.toSp(), color = Color(0xFF777777)))
                val dy = when { bd.name == "Moon" -> 14.dp.toPx(); i % 2 == 1 -> 16.dp.toPx(); else -> -(n.size.height + 10.dp.toPx()) }
                drawText(n, topLeft = Offset(p.x - n.size.width / 2, p.y + dy))
            }
        }
    }
}
