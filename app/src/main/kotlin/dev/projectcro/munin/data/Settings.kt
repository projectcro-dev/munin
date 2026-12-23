package dev.projectcro.munin.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.projectcro.munin.astro.Frame
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Time
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Birth data and preferences. Coordinates are kept as typed text; blank means "not set". */
data class Settings(
    val birthDate: String = "1990-06-15",
    val birthTime: String = "10:30",
    val birthZone: String = "America/New_York",
    val birthLat: String = "",
    val birthLon: String = "",
    val lat: String = "",
    val lon: String = "",
    val frame: Frame = Frame.IAU,
    val welcomeSeen: Boolean = false,
) {
    /** Birth instant, resolving the zone's historical DST rules for that date. */
    fun birthInstant(): Instant? = runCatching {
        LocalDateTime.of(LocalDate.parse(birthDate), LocalTime.parse(birthTime)).atZone(ZoneId.of(birthZone)).toInstant()
    }.getOrNull()

    fun birthTime(): Time? = birthInstant()?.let { Time.fromMillisecondsSince1970(it.toEpochMilli()) }

    val observer: Observer? get() = observerOf(lat, lon)
    val birthObserver: Observer? get() = observerOf(birthLat, birthLon)
    val south: Boolean get() = (lat.toDoubleOrNull() ?: 0.0) < 0

    private fun observerOf(la: String, lo: String): Observer? {
        val a = la.trim().toDoubleOrNull() ?: return null
        val o = lo.trim().toDoubleOrNull() ?: return null
        if (a !in -90.0..90.0 || o !in -180.0..180.0) return null
        return Observer(a, o, 0.0)
    }
}

private val Context.dataStore by preferencesDataStore(name = "munin")

class SettingsStore(private val context: Context) {
    private object K {
        val birthDate = stringPreferencesKey("birthDate")
        val birthTime = stringPreferencesKey("birthTime")
        val birthZone = stringPreferencesKey("birthZone")
        val birthLat = stringPreferencesKey("birthLat")
        val birthLon = stringPreferencesKey("birthLon")
        val lat = stringPreferencesKey("lat")
        val lon = stringPreferencesKey("lon")
        val frame = stringPreferencesKey("frame")
        val welcomeSeen = booleanPreferencesKey("welcomeSeen")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val d = Settings()
        Settings(
            birthDate = p[K.birthDate] ?: d.birthDate,
            birthTime = p[K.birthTime] ?: d.birthTime,
            birthZone = p[K.birthZone] ?: d.birthZone,
            birthLat = p[K.birthLat] ?: d.birthLat,
            birthLon = p[K.birthLon] ?: d.birthLon,
            lat = p[K.lat] ?: d.lat,
            lon = p[K.lon] ?: d.lon,
            frame = p[K.frame]?.let { runCatching { Frame.valueOf(it) }.getOrNull() } ?: d.frame,
            welcomeSeen = p[K.welcomeSeen] ?: d.welcomeSeen,
        )
    }

    suspend fun update(transform: (Settings) -> Settings) {
        val s = transform(settings.first())
        context.dataStore.edit { p ->
            p[K.birthDate] = s.birthDate
            p[K.birthTime] = s.birthTime
            p[K.birthZone] = s.birthZone
            p[K.birthLat] = s.birthLat
            p[K.birthLon] = s.birthLon
            p[K.lat] = s.lat
            p[K.lon] = s.lon
            p[K.frame] = s.frame.name
            p[K.welcomeSeen] = s.welcomeSeen
        }
    }

    /** Restore defaults but keep the welcome flag. */
    suspend fun reset() = update { Settings(welcomeSeen = it.welcomeSeen, frame = it.frame) }
}
