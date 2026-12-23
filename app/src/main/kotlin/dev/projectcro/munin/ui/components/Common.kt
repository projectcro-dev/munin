package dev.projectcro.munin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.ui.theme.Divider
import dev.projectcro.munin.ui.theme.DottedLine
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MurderOnBackground
import dev.projectcro.munin.ui.theme.MurderOnSurface
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.MurderPrimaryDark
import dev.projectcro.munin.ui.theme.MurderSurface
import dev.projectcro.munin.ui.theme.Muted
import io.github.cosinekitty.astronomy.Time
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

// ---------------------------------------------------------------- formatting

object Fmt {
    private val whenFmt = DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a", Locale.getDefault())
    private val dayFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault())
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

    fun zoned(t: Time): ZonedDateTime = Instant.ofEpochMilli(t.toMillisecondsSince1970()).atZone(ZoneId.systemDefault())
    fun whenOf(t: Time): String = zoned(t).format(whenFmt)
    fun day(t: Time): String = zoned(t).format(dayFmt)
    fun time(t: Time): String = zoned(t).format(timeFmt)

    fun num(x: Double, digits: Int): String = String.format(Locale.getDefault(), "%,.${digits}f", x)

    fun deg(x: Double): String {
        val d = floor(x).toInt()
        val m = floor((x - d) * 60).toInt()
        return "$d°${m.toString().padStart(2, '0')}′"
    }

    fun span(days: Double): String {
        val neg = days < 0
        val a = abs(days)
        val d = floor(a).toInt()
        val h = floor((a - d) * 24).toInt()
        val m = ((((a - d) * 24) - h) * 60).toInt()
        val s = when {
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${m}m"
            else -> "${m}m"
        }
        return if (neg) "−$s" else s
    }

    fun until(t: Time, from: Time) = span(t.ut - from.ut)
}

// ---------------------------------------------------------------- frames

val Frame.label: String get() = when (this) {
    Frame.IAU -> "IAU constellation"
    Frame.SIDEREAL -> "Sidereal sign (Lahiri)"
    Frame.TROPICAL -> "Tropical sign"
}
val Frame.short: String get() = when (this) { Frame.IAU -> "IAU"; Frame.SIDEREAL -> "Sidereal"; Frame.TROPICAL -> "Tropical" }
val Frame.glossaryKey: String get() = when (this) {
    Frame.IAU -> "iau"
    Frame.SIDEREAL -> "sidereal-zodiac"
    Frame.TROPICAL -> "tropical-zodiac"
}

// ---------------------------------------------------------------- tap-to-learn

/** Opens a glossary definition: (key, tapped value). Provided by MuninApp. */
val LocalLearn = compositionLocalOf<(String, String) -> Unit> { { _, _ -> } }

/** Dotted underline drawn just below the text baseline area. */
fun Modifier.dotted(color: Color = DottedLine): Modifier = drawBehind {
    val y = size.height - 1.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx())))
}

/** Text that opens a definition when tapped. */
@Composable
fun LearnText(
    text: String,
    key: String,
    value: String = "",
    modifier: Modifier = Modifier,
    color: Color = Muted,
    size: Int = 13,
    weight: FontWeight = FontWeight.Normal,
    style: TextStyle = TextStyle.Default,
) {
    val learn = LocalLearn.current
    Text(
        text, color = color, fontSize = size.sp, fontWeight = weight, style = style,
        modifier = modifier.clickable { learn(key, value) }.dotted().padding(bottom = 2.dp),
    )
}

// ---------------------------------------------------------------- layout pieces

@Composable
fun SectionCard(title: String? = null, titleKey: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MurderSurface)
            .padding(14.dp)
    ) {
        if (title != null) {
            val learn = LocalLearn.current
            Text(
                title.uppercase(), color = MurderPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp,
                modifier = Modifier.padding(bottom = 10.dp).let { if (titleKey != null) it.clickable { learn(titleKey, "") }.dotted() else it },
            )
        }
        content()
    }
}

data class MetricItem(val label: String, val value: String, val key: String, val unit: String = "")

@Composable
fun Metric(item: MetricItem, modifier: Modifier = Modifier) {
    val learn = LocalLearn.current
    Column(modifier.clickable { learn(item.key, "${item.value}${if (item.unit.isNotEmpty()) " " + item.unit else ""}") }.padding(vertical = 4.dp)) {
        Text(item.label, color = Muted, fontSize = 11.sp, modifier = Modifier.dotted().padding(bottom = 2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(item.value, color = MurderOnBackground, fontSize = 16.sp)
            if (item.unit.isNotEmpty()) Text(" ${item.unit}", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 2.dp))
        }
    }
}

@Composable
fun MetricGrid(items: List<MetricItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                pair.forEach { Metric(it, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Label/value row that opens a definition when tapped. */
@Composable
fun InfoRow(
    label: String,
    value: String,
    key: String?,
    leading: (@Composable () -> Unit)? = null,
    showDivider: Boolean = true,
    labelColor: Color = MurderOnSurface,
) {
    val learn = LocalLearn.current
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .let { if (key != null) it.clickable { learn(key, value.replace("\n", " · ")) } else it }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
            Box(Modifier.weight(1f)) {
                Text(label, color = labelColor, fontSize = 14.sp, modifier = if (key != null) Modifier.dotted().padding(bottom = 2.dp) else Modifier)
            }
            Spacer(Modifier.width(10.dp))
            Text(value, color = Muted, fontSize = 12.sp, textAlign = TextAlign.End)
        }
        if (showDivider) Box(Modifier.fillMaxWidth().height(1.dp).background(Divider))
    }
}

@Composable
fun ProgressBar(fraction: Float, gold: Boolean = false) {
    Box(
        Modifier.padding(top = 4.dp, bottom = 10.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF2A2730))
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).background(
                if (gold) Brush.horizontalGradient(listOf(Color(0xFF6B5A1E), Gold))
                else Brush.horizontalGradient(listOf(MurderPrimaryDark, MurderPrimary))
            )
        )
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Text(text, color = Muted, fontSize = 12.sp, modifier = modifier)

@Composable
fun Chip(text: String, modifier: Modifier = Modifier) {
    Text(text, color = MurderOnBackground, fontSize = 10.sp,
        modifier = modifier.clip(RoundedCornerShape(50)).background(MurderPrimaryDark).padding(horizontal = 7.dp, vertical = 2.dp))
}

