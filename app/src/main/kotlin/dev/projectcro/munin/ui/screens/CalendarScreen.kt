package dev.projectcro.munin.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.projectcro.munin.astro.EventKind
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.LunarEvent
import dev.projectcro.munin.astro.MoonState
import dev.projectcro.munin.ui.components.Fmt
import dev.projectcro.munin.ui.components.Hint
import dev.projectcro.munin.ui.components.InfoRow
import dev.projectcro.munin.ui.components.LearnText
import dev.projectcro.munin.ui.components.MiniMoon
import dev.projectcro.munin.ui.components.SectionCard
import dev.projectcro.munin.ui.components.glossaryKey
import dev.projectcro.munin.ui.components.label
import dev.projectcro.munin.ui.theme.Gold
import dev.projectcro.munin.ui.theme.MurderOnBackground
import dev.projectcro.munin.ui.theme.MurderPrimary
import dev.projectcro.munin.ui.theme.MurderPrimaryDark
import dev.projectcro.munin.ui.theme.MurderSurface
import dev.projectcro.munin.ui.theme.MurderSurface2
import dev.projectcro.munin.ui.theme.Muted
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.moonPhase
import io.github.cosinekitty.astronomy.searchMoonPhase
import io.github.cosinekitty.astronomy.searchRiseSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

val EVENT_KEY = mapOf(
    EventKind.QUARTER to "quarters", EventKind.PHASE_RETURN to "lunar-birthday", EventKind.LUNAR_YEAR to "lunar-year",
    EventKind.SIDEREAL_RETURN to "moon-return", EventKind.TROPICAL_RETURN to "tropical-return", EventKind.APSIS to "apsis", EventKind.NODE to "node",
)
private val MARK = mapOf(EventKind.PHASE_RETURN to "◆", EventKind.LUNAR_YEAR to "❂", EventKind.SIDEREAL_RETURN to "✦", EventKind.TROPICAL_RETURN to "✧")

internal data class Cell(val date: LocalDate, val phase: Double, val lunarDay: Int)
internal data class MonthData(val month: YearMonth, val cells: List<Cell>, val events: List<LunarEvent>, val byDay: Map<LocalDate, List<LunarEvent>>)

private fun timeAt(d: LocalDate, h: Int, zone: ZoneId) = Time.fromMillisecondsSince1970(d.atTime(LocalTime.of(h, 0)).atZone(zone).toInstant().toEpochMilli())
private fun dateOf(t: Time, zone: ZoneId) = Instant.ofEpochMilli(t.toMillisecondsSince1970()).atZone(zone).toLocalDate()

internal fun computeMonth(month: YearMonth, birth: MoonState, zone: ZoneId): MonthData {
    val first = month.atDay(1)
    val gridStart = first.minusDays((first.dayOfWeek.value % 7).toLong())  // Sunday-first
    val cells = (0 until 42).map { i ->
        val d = gridStart.plusDays(i.toLong())
        val noon = timeAt(d, 12, zone)
        val lastNew = searchMoonPhase(0.0, noon, -31.0)!!
        Cell(d, moonPhase(noon), (noon.ut - lastNew.ut).toInt() + 1)
    }
    val events = Lunar.events(birth, timeAt(first, 0, zone), timeAt(month.plusMonths(1).atDay(1), 0, zone))
    return MonthData(month, cells, events, events.groupBy { dateOf(it.time, zone) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarScreen(birth: MoonState, frame: Frame, mirror: Boolean, now: Time, observer: Observer?, preloadedData: MonthData? = null) {
    val zone = ZoneId.systemDefault()
    val today = dateOf(now, zone)
    var month by remember(today.year, today.monthValue) { mutableStateOf(YearMonth.from(today)) }
    var selected by remember(today) { mutableStateOf(today) }
    val data by produceState<MonthData?>(preloadedData, month, birth.time.ut) {
        value = preloadedData ?: withContext(Dispatchers.Default) { computeMonth(month, birth, zone) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            NavButton("‹") { month = month.minusMonths(1) }
            Text("${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}", color = MurderOnBackground, fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            NavButton("›") { month = month.plusMonths(1) }
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { Text(it, color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        val md = data
        if (md == null || md.month != month) {
            Hint("Calculating…", Modifier.padding(24.dp))
        } else {
            md.cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    week.forEach { cell ->
                        DayCell(cell, md.byDay[cell.date].orEmpty(), cell.date.month == month.month, cell.date == today, cell.date == selected,
                            birthDay = Instant.ofEpochMilli(birth.time.toMillisecondsSince1970()).atZone(zone).toLocalDate().let { it.month == cell.date.month && it.dayOfMonth == cell.date.dayOfMonth },
                            mirror = mirror, modifier = Modifier.weight(1f)) { selected = cell.date }
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 10.dp)) {
            Row { Hint("number under moon = "); LearnText("lunar day", "lunar-day", size = 11) }
            LearnText("◆ lunar birthday", "lunar-birthday", color = Gold, size = 11)
            LearnText("✦ sidereal return", "moon-return", color = Gold, size = 11)
            LearnText("✧ tropical return", "tropical-return", color = Gold, size = 11)
            LearnText("❂ lunar year", "lunar-year", color = Gold, size = 11)
            LearnText("☉ solar birthday", "solar-years", color = Gold, size = 11)
            LearnText("purple date = principal phase", "quarters", color = MurderPrimary, size = 11)
        }

        // selected day
        val st = remember(selected) { Lunar.moonState(timeAt(selected, 12, zone)) }
        val (pname, pdeg) = placeOf(st.pos, frame)
        SectionCard(Fmt.day(timeAt(selected, 12, zone))) {
            InfoRow(Lunar.phaseName(st.phase), "${Fmt.num(st.fraction * 100, 0)}% lit at noon", "phase", leading = { MiniMoon(st.phase, 22.dp, mirror) })
            InfoRow(frame.label, "$pname $pdeg", frame.glossaryKey)
            if (observer != null) {
                val (rise, set) = remember(selected, observer) {
                    val start = timeAt(selected, 0, zone)
                    searchRiseSet(Body.Moon, observer, Direction.Rise, start, 1.0) to searchRiseSet(Body.Moon, observer, Direction.Set, start, 1.0)
                }
                InfoRow("Moonrise / moonset", "${rise?.let { Fmt.time(it) } ?: "—"} / ${set?.let { Fmt.time(it) } ?: "—"}", "moonrise")
            }
            md?.byDay?.get(selected)?.forEach { e -> InfoRow("${MARK[e.kind] ?: "·"}  ${e.label}", Fmt.time(e.time), EVENT_KEY[e.kind]) }
        }

        SectionCard("All events this month") {
            md?.events?.forEach { e -> InfoRow(e.label, Fmt.whenOf(e.time), EVENT_KEY[e.kind]) } ?: Hint("Calculating…")
        }
    }
}

@Composable
private fun NavButton(text: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, border = BorderStroke(0.dp, MurderSurface2),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MurderSurface2, contentColor = MurderOnBackground),
        shape = RoundedCornerShape(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)) { Text(text, fontSize = 16.sp) }
}

@Composable
private fun DayCell(
    cell: Cell, events: List<LunarEvent>, inMonth: Boolean, isToday: Boolean, isSelected: Boolean, birthDay: Boolean,
    mirror: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    val marks = events.mapNotNull { MARK[it.kind] }.joinToString("") + if (birthDay) "☉" else ""
    val quarter = events.any { it.kind == EventKind.QUARTER }
    Box(
        modifier
            .alpha(if (inMonth) 1f else .3f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) MurderPrimaryDark else MurderSurface)
            .border(1.dp, if (isToday) MurderPrimary else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(vertical = 4.dp),
    ) {
        if (marks.isNotEmpty()) Text(marks, color = Gold, fontSize = 8.sp, modifier = Modifier.align(Alignment.TopEnd).padding(end = 3.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${cell.date.dayOfMonth}", color = if (quarter) MurderPrimary else MurderOnBackground, fontSize = 11.sp,
                fontWeight = if (quarter) FontWeight.Bold else FontWeight.Normal)
            MiniMoon(cell.phase, 24.dp, mirror, Modifier.padding(vertical = 2.dp))
            Text("${cell.lunarDay}", color = Muted, fontSize = 9.sp)
        }
    }
}

