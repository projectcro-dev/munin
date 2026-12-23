package dev.projectcro.munin.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.ui.theme.MurderPrimary

/*
 * Moon disc renderer. Port of prototype/moon-svg.js. Geometry is in "units" of a
 * 132-wide viewBox centred on the moon (radius 48), scaled to the canvas width.
 */

// Crow silhouette from Media/CrowIcon.svg (bbox x 28.15–156.70, y 43.78–233.80; eye is an even-odd cutout).
const val CROW_PATH = "m 154.33111,229.70079 c -1.10153,-2.25589 -3.13317,-6.43113 -4.51478,-9.27832 -1.3816,-2.84719 -2.53895,-5.17591 -2.57188,-5.17494 -0.0329,10e-4 -2.21397,3.35439 -4.84675,7.45205 -7.51142,11.69079 -7.03527,10.98773 -7.15436,10.56392 -0.0555,-0.1976 -0.98662,-5.66095 -2.06913,-12.14079 -1.08251,-6.47984 -1.98364,-11.79524 -2.0025,-11.81204 -0.0189,-0.0168 -3.53714,2.1678 -7.81838,4.85462 -4.28124,2.68683 -7.8199,4.8497 -7.86369,4.80637 -0.0438,-0.0433 1.58671,-8.10834 3.62332,-17.92226 2.03661,-9.81392 3.68913,-17.90726 3.67226,-17.98518 -0.0225,-0.10423 -51.95798,-40.33953 -53.303259,-41.29499 -0.208317,-0.14795 0.149504,-1.13375 6.179033,-17.02314 3.520087,-9.27635 6.360836,-16.88194 6.312781,-16.90131 -0.08338,-0.0336 -53.309247,10.22347 -53.612274,10.33155 -0.08022,0.0286 -0.174746,0.005 -0.210055,-0.0519 -0.0353,-0.0571 10.431047,-8.41626 23.258572,-18.575854 12.827529,-10.15958 23.363674,-18.50699 23.413661,-18.54979 0.04998,-0.0428 0.998827,-4.61614 2.108541,-10.16297 1.109709,-5.54684 2.038828,-10.103544 2.064704,-10.126016 0.140452,-0.121974 42.879046,-16.978989 42.926796,-16.931245 0.0314,0.03135 1.72797,14.089767 3.77026,31.240921 2.04229,17.15115 3.73682,31.291694 3.76562,31.423424 0.0288,0.13173 6.17082,10.06659 13.64893,22.07747 l 13.59656,21.83796 v 41.72201 c 0,37.60435 -0.0183,41.72202 -0.18562,41.72202 -0.12506,0 -0.83904,-1.33821 -2.18836,-4.10161 z M 98.313059,94.037296 c 2.115281,-0.41114 4.100361,-2.3542 4.699051,-4.59957 0.21338,-0.80027 0.2046,-2.36278 -0.0181,-3.21769 -0.4025,-1.54534 -1.18652,-2.67295 -2.49701,-3.59136 -1.408834,-0.98732 -2.894614,-1.35505 -4.565767,-1.13001 -1.97047,0.26534 -3.923166,1.64608 -4.76798,3.37141 -1.216713,2.48486 -0.839556,5.32213 0.967243,7.27635 1.609693,1.74103 3.686138,2.37609 6.182545,1.89087 z"

private val MARIA = listOf(
    floatArrayOf(-14f, -18f, 13f, 10f), floatArrayOf(6f, -22f, 9f, 8f), floatArrayOf(12f, -6f, 10f, 13f),
    floatArrayOf(-22f, 4f, 11f, 15f), floatArrayOf(-4f, 10f, 8f, 6f), floatArrayOf(18f, 18f, 7f, 6f), floatArrayOf(-10f, 26f, 6f, 5f),
)
private val LitColor = Color(0xFFE9E4D8)
private val MiniDark = Color(0xFF2A2731)

/** Lit region of the disc as a Path centred at [c] with radius [r] (pixels). */
fun litPath(phase: Double, c: Offset, r: Float, steps: Int, mirror: Boolean): Path {
    val pts = Lunar.litPolygon(phase, steps, mirror)
    return Path().apply {
        moveTo(c.x + pts[0] * r, c.y + pts[1] * r)
        var i = 2
        while (i < pts.size) { lineTo(c.x + pts[i] * r, c.y + pts[i + 1] * r); i += 2 }
        close()
    }
}

/** Flat mini moon for lists, calendar cells and the dial. */
fun DrawScope.drawMiniMoon(phase: Double, c: Offset, r: Float, mirror: Boolean) {
    drawCircle(MiniDark, r, c)
    drawPath(litPath(phase, c, r, 24, mirror), LitColor)
}

@Composable
fun MiniMoon(phase: Double, size: Dp, mirror: Boolean = false, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawMiniMoon(phase, center, this.size.minDimension / 2 * 0.96f, mirror) }
}

/**
 * Shaded moon with halo and maria. With [crow], the Munin crow is drawn in front, placed as in icon C2
 * (moon r=26 at (53,48), crow at (52,60) scale .34) rescaled to moon radius 48. Its neck runs below the disc,
 * so the canvas is taller (152 units instead of 132).
 */
@Composable
fun MoonDisc(phase: Double, fraction: Double, size: Dp, mirror: Boolean = false, crow: Boolean = false, modifier: Modifier = Modifier) {
    val crowPath = remember { PathParser().parsePathString(CROW_PATH).toPath().apply { fillType = PathFillType.EvenOdd } }
    val vh = if (crow) 152f else 132f
    Canvas(modifier.size(size, size * (vh / 132f))) {
        val u = this.size.width / 132f
        val c = Offset(66f * u, 66f * u)
        val r = 48f * u

        // halo
        drawCircle(
            Brush.radialGradient(0.72f to MurderPrimary.copy(alpha = .55f), 1f to MurderPrimary.copy(alpha = 0f), center = c, radius = 64f * u),
            radius = 64f * u, center = c, alpha = (0.12f + 0.6f * fraction.toFloat()).coerceIn(0f, 1f),
        )
        // dark side
        drawCircle(Brush.radialGradient(listOf(Color(0xFF2A2733), Color(0xFF141318)), center = c, radius = r * 1.2f), r, c)
        // lit side
        drawPath(
            litPath(phase, c, r, 72, mirror),
            Brush.radialGradient(
                0f to Color(0xFFFBF8EF), 0.65f to Color(0xFFE3DDCF), 1f to Color(0xFFB9B2A2),
                center = Offset(c.x - 0.24f * r, c.y - 0.30f * r), radius = 1.5f * r,
            ),
        )
        // maria
        MARIA.forEach { (x, y, rx, ry) ->
            drawOval(Color(0xFF5C5566), Offset(c.x + (x - rx) * u, c.y + (y - ry) * u), Size(2 * rx * u, 2 * ry * u), alpha = .11f)
        }
        drawCircle(Color.Black.copy(alpha = .25f), r, c, style = Stroke(width = u))

        if (crow) {
            withTransform({
                translate(c.x - 1.85f * u, c.y + 22.15f * u)
                scale(0.6277f * u, 0.6277f * u, pivot = Offset.Zero)
            }) {
                translate(-92.4f, -138.8f) {
                    drawPath(crowPath, Color(0xFF050505))
                    drawPath(crowPath, MurderPrimary.copy(alpha = .35f), style = Stroke(width = 2f, join = StrokeJoin.Round))
                }
            }
        }
    }
}
