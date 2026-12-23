package dev.projectcro.munin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.astro.Report
import dev.projectcro.munin.data.Glossary
import dev.projectcro.munin.data.Settings
import dev.projectcro.munin.data.SettingsStore
import dev.projectcro.munin.data.Term
import io.github.cosinekitty.astronomy.Time
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Tab(val label: String, val glyph: String) {
    MOON("Moon", "☾"), CYCLES("Cycles", "◎"), CALENDAR("Calendar", "▦"), SKY("Sky", "✦"), BIRTH("Birth", "⚲")
}

/** What the bottom sheet is showing. Def keeps a back stack of (key, value). */
sealed interface Sheet {
    data object None : Sheet
    data object Welcome : Sheet
    data class Learn(val stack: List<Pair<String?, String>>) : Sheet  // key == null -> index page
}

sealed interface ReportState {
    data object Loading : ReportState
    data class Ready(val report: Report) : ReportState
    data class Error(val message: String) : ReportState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MuninViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    val glossary: Map<String, Term> by lazy { Glossary.load(app) }

    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val tab = MutableStateFlow(Tab.MOON)
    /** Time-travel offset in hours (slider: ±30 days). */
    val shiftHours = MutableStateFlow(0f)
    val sheet = MutableStateFlow<Sheet>(Sheet.None)

    private val minuteTick = flow { while (true) { emit(System.currentTimeMillis()); delay(60_000) } }

    fun nowMillis(): Long = System.currentTimeMillis() + (shiftHours.value * 3_600_000L).toLong()
    fun nowTime(): Time = Time.fromMillisecondsSince1970(nowMillis())

    val report: StateFlow<ReportState> = combine(settings.filterNotNull(), shiftHours, minuteTick) { s, shift, _ -> s to shift }
        .mapLatest { (s, _) ->
            val birth = s.birthTime() ?: return@mapLatest ReportState.Error("Check the birth date, time and time zone.")
            runCatching { ReportState.Ready(Lunar.report(birth, nowTime(), s.observer, s.birthObserver)) }
                .getOrElse { ReportState.Error(it.message ?: "Calculation failed") }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReportState.Loading)

    init {
        viewModelScope.launch {
            if (!store.settings.first().welcomeSeen) sheet.value = Sheet.Welcome
        }
    }

    // ---- corvus watch: hourly scan cached until the found entry passes ----
    private var corvusFrom = Double.NaN
    private var corvusHit: Time? = null
    fun corvusNext(t: Time): Time? {
        val valid = !corvusFrom.isNaN() && corvusFrom <= t.ut &&
            (corvusHit?.let { it.ut > t.ut } ?: (t.ut - corvusFrom < 1))
        if (!valid) {
            corvusFrom = t.ut
            corvusHit = Lunar.nextInConstellation("Crv", t, 5 * 365.25)
        }
        return corvusHit
    }

    // ---- actions ----
    fun setFrame(f: Frame) = viewModelScope.launch { store.update { it.copy(frame = f) } }
    fun saveSettings(transform: (Settings) -> Settings) = viewModelScope.launch { store.update(transform) }
    fun resetSettings() = viewModelScope.launch { store.reset() }

    fun learn(key: String, value: String = "") {
        if (key !in glossary) return
        val cur = sheet.value
        sheet.value = Sheet.Learn(if (cur is Sheet.Learn) cur.stack + (key to value) else listOf(key to value))
    }
    fun openIndex() { sheet.value = Sheet.Learn(listOf(null to "")) }
    fun openWelcome() { sheet.value = Sheet.Welcome }
    fun back() {
        val cur = sheet.value as? Sheet.Learn ?: return
        sheet.value = if (cur.stack.size > 1) Sheet.Learn(cur.stack.dropLast(1)) else Sheet.None
    }
    fun closeSheet() { sheet.value = Sheet.None }
    fun dismissWelcome() {
        sheet.value = Sheet.None
        viewModelScope.launch { store.update { it.copy(welcomeSeen = true) } }
    }
}
