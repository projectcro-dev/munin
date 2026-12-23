package dev.projectcro.munin.astro

import io.github.cosinekitty.astronomy.Aberration
import io.github.cosinekitty.astronomy.ApsisInfo
import io.github.cosinekitty.astronomy.ApsisKind
import io.github.cosinekitty.astronomy.Body
import io.github.cosinekitty.astronomy.Direction
import io.github.cosinekitty.astronomy.EquatorEpoch
import io.github.cosinekitty.astronomy.MoonQuarterInfo
import io.github.cosinekitty.astronomy.NodeEventInfo
import io.github.cosinekitty.astronomy.NodeEventKind
import io.github.cosinekitty.astronomy.Observer
import io.github.cosinekitty.astronomy.Refraction
import io.github.cosinekitty.astronomy.Spherical
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.Vector
import io.github.cosinekitty.astronomy.constellation
import io.github.cosinekitty.astronomy.eclipticGeoMoon
import io.github.cosinekitty.astronomy.equator
import io.github.cosinekitty.astronomy.equatorialToEcliptic
import io.github.cosinekitty.astronomy.geoMoon
import io.github.cosinekitty.astronomy.geoVector
import io.github.cosinekitty.astronomy.horizon
import io.github.cosinekitty.astronomy.illumination
import io.github.cosinekitty.astronomy.libration
import io.github.cosinekitty.astronomy.moonPhase
import io.github.cosinekitty.astronomy.nextLunarApsis
import io.github.cosinekitty.astronomy.nextMoonNode
import io.github.cosinekitty.astronomy.nextMoonQuarter
import io.github.cosinekitty.astronomy.rotationEclEqj
import io.github.cosinekitty.astronomy.rotationEqjEcl
import io.github.cosinekitty.astronomy.search
import io.github.cosinekitty.astronomy.searchLunarApsis
import io.github.cosinekitty.astronomy.searchMoonNode
import io.github.cosinekitty.astronomy.searchMoonPhase
import io.github.cosinekitty.astronomy.searchMoonQuarter
import io.github.cosinekitty.astronomy.searchRiseSet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Munin lunar engine. Kotlin port of prototype/lunar.js (the reference spec).
 * Pure functions on top of Astronomy Engine. No network, no state.
 */

enum class Frame { IAU, SIDEREAL, TROPICAL }

/** Position of a body in every supported frame. */
data class FramePos(
    val star: Double,          // J2000 mean ecliptic longitude (star-fixed)
    val starLat: Double,
    val tropical: Double,      // true ecliptic of date (0 = March equinox)
    val tropLat: Double,
    val sidereal: Double,      // tropical minus Lahiri ayanamsa
    val ra: Double,            // J2000, hours
    val dec: Double,           // J2000, degrees
    val constellation: String,
    val conSymbol: String,
) {
    fun lon(frame: Frame) = when (frame) {
        Frame.IAU -> star
        Frame.TROPICAL -> tropical
        Frame.SIDEREAL -> sidereal
    }
}

data class MoonState(
    val time: Time,
    val phase: Double,         // 0 new, 90 first qtr, 180 full, 270 last qtr
    val fraction: Double,      // 0..1 illuminated
    val magnitude: Double,
    val distanceKm: Double,
    val diameterDeg: Double,
    val libLat: Double,
    val libLon: Double,
    val pos: FramePos,
)

data class SkyInfo(val altitude: Double, val azimuth: Double, val nextRise: Time?, val nextSet: Time?)

data class Counts(
    val synodic: Double,
    val sidereal: Double,
    val tropical: Double,
    val anomalistic: Double,   // mean-period estimate
    val draconic: Double,      // mean-period estimate
    val lunarYears: Double,
)

data class LunarAge(val years: Int, val moon: Int, val day: Int)

data class Report(
    val birth: MoonState,
    val now: MoonState,
    val sun: FramePos,
    val elapsedDays: Double,
    val solarYears: Double,
    val counts: Counts,
    val lunarAge: LunarAge,
    val moonAgeDays: Double,
    val lastNew: Time,
    val nextNew: Time,
    val lunation: Int,
    val nextPhaseReturn: Time,
    val nextLunarYear: Time,
    val nextSiderealReturn: Time,
    val nextTropicalReturn: Time,
    val quarters: List<MoonQuarterInfo>,
    val nextApsis: ApsisInfo,
    val nextNode: NodeEventInfo,
    val ayanamsa: Double,
    val sky: SkyInfo?,
    val birthSky: SkyInfo?,
)

data class Band(val symbol: String, val name: String, val start: Double, val end: Double)

data class BodyPos(val name: String, val glyph: String, val pos: FramePos)

enum class EventKind { QUARTER, PHASE_RETURN, LUNAR_YEAR, SIDEREAL_RETURN, TROPICAL_RETURN, APSIS, NODE }

data class LunarEvent(val time: Time, val kind: EventKind, val label: String, val quarter: Int = -1)

object Lunar {
    // Mean month lengths in days (Meeus / IERS values).
    const val SYNODIC = 29.530588853
    const val SIDEREAL = 27.321661547
    const val TROPICAL = 27.321582241
    const val ANOMALISTIC = 27.554549878
    const val DRACONIC = 27.212220817
    const val SOLAR_YEAR = 365.24219
    const val LUNAR_YEAR = 12 * SYNODIC

    val SIGNS = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
    // U+FE0E forces text (not emoji) presentation
    val SIGN_GLYPHS = listOf("♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓").map { it + "︎" }
    val QUARTER_NAMES = listOf("New Moon", "First Quarter", "Full Moon", "Last Quarter")
    val QUARTER_PHASE = listOf(0.0, 90.0, 180.0, 270.0)

    fun mod(a: Double, n: Double) = ((a % n) + n) % n
    fun wrap180(a: Double) = mod(a + 180.0, 360.0) - 180.0

    // Lahiri (Chitrapaksha) ayanamsa, linear approximation: ~23.857 deg at J2000,
    // precessing ~50.29"/yr. Good to ~0.01 deg over a human lifetime.
    fun ayanamsa(t: Time) = 23.857 + (t.tt / 365.25) * (50.2875 / 3600.0)

    private val rotEqjEcl by lazy { rotationEqjEcl() }
    private val rotEclEqj by lazy { rotationEclEqj() }

    // Star-fixed (J2000 mean ecliptic) longitude of a geocentric EQJ vector.
    private fun starSphere(vecEqj: Vector): Spherical = rotEqjEcl.rotate(vecEqj).toSpherical()

    fun frames(vecEqj: Vector, t: Time): FramePos {
        val star = starSphere(vecEqj)
        val trop = equatorialToEcliptic(vecEqj)
        val eq = vecEqj.toEquatorial()
        val con = constellation(eq.ra, eq.dec)
        val tropLon = mod(trop.elon, 360.0)
        return FramePos(
            star = mod(star.lon, 360.0), starLat = star.lat,
            tropical = tropLon, tropLat = trop.elat,
            sidereal = mod(tropLon - ayanamsa(t), 360.0),
            ra = eq.ra, dec = eq.dec,
            constellation = con.name, conSymbol = con.symbol,
        )
    }

    fun moonState(t: Time): MoonState {
        val illum = illumination(Body.Moon, t)
        val lib = libration(t)
        return MoonState(
            time = t,
            phase = moonPhase(t),
            fraction = illum.phaseFraction,
            magnitude = illum.mag,
            distanceKm = lib.distanceKm,
            diameterDeg = lib.diamDeg,
            libLat = lib.elat, libLon = lib.elon,
            pos = frames(geoMoon(t), t),
        )
    }

    fun sunState(t: Time) = frames(geoVector(Body.Sun, t, Aberration.Corrected), t)

    fun phaseName(phase: Double): String {
        val names = listOf("New Moon", "Waxing Crescent", "First Quarter", "Waxing Gibbous",
            "Full Moon", "Waning Gibbous", "Last Quarter", "Waning Crescent")
        return names[floor(mod(phase + 22.5, 360.0) / 45.0).toInt() % 8]
    }

    fun signOf(lon: Double): Int = floor(mod(lon, 360.0) / 30.0).toInt() % 12

    // Count of elapsed cycles, exact at both ends: the fractional part comes from the
    // real angle difference, the integer part from the mean period (safe because the
    // true month never drifts more than ~0.6 d from the mean, well under half a cycle).
    fun cycleCount(days: Double, deltaDeg: Double, period: Double): Double {
        val f = mod(deltaDeg, 360.0) / 360.0
        return (days / period - f).roundToInt() + f
    }

    enum class LonFrame { STAR, TROPICAL }

    private fun moonLon(frame: LonFrame, t: Time) = when (frame) {
        LonFrame.STAR -> mod(starSphere(geoMoon(t)).lon, 360.0)
        LonFrame.TROPICAL -> mod(eclipticGeoMoon(t).lon, 360.0)
    }

    /** Next time after [start] the Moon's longitude (in [frame]) equals [target]. */
    fun nextLonReturn(frame: LonFrame, target: Double, start: Time, period: Double): Time? {
        var est = mod(target - moonLon(frame, start), 360.0) / 360.0 * period
        if (est < 1e-3) est += period
        val t1 = start.addDays(max(1e-4, est - 3))
        val t2 = start.addDays(est + 3)
        return search(t1, t2, 1.0) { t -> wrap180(moonLon(frame, t) - target) }
    }

    fun riseSet(t: Time, obs: Observer): SkyInfo {
        val eq = equator(Body.Moon, t, obs, EquatorEpoch.OfDate, Aberration.Corrected)
        val hor = horizon(t, obs, eq.ra, eq.dec, Refraction.Normal)
        return SkyInfo(
            altitude = hor.altitude,
            azimuth = hor.azimuth,
            nextRise = searchRiseSet(Body.Moon, obs, Direction.Rise, t, 1.5),
            nextSet = searchRiseSet(Body.Moon, obs, Direction.Set, t, 1.5),
        )
    }

    fun upcomingQuarters(t: Time, n: Int): List<MoonQuarterInfo> {
        val out = ArrayList<MoonQuarterInfo>(n)
        var mq = searchMoonQuarter(t)
        repeat(n) { out += mq; mq = nextMoonQuarter(mq) }
        return out
    }

    // Meeus lunation number: LN 0 = new moon of 2000-01-06 18:14 UTC. Brown LN = Meeus + 953.
    fun lunationNumber(newMoon: Time) = ((newMoon.ut - 5.2597) / SYNODIC).roundToInt()

    /** Full report for [nowT] relative to [birthT]. Observers are optional (manual location). */
    fun report(birthT: Time, nowT: Time, observer: Observer? = null, birthObserver: Observer? = null): Report {
        val b = moonState(birthT)
        val n = moonState(nowT)
        val days = n.time.ut - b.time.ut

        val synodic = cycleCount(days, n.phase - b.phase, SYNODIC)
        val sidereal = cycleCount(days, n.pos.star - b.pos.star, SIDEREAL)
        val tropical = cycleCount(days, n.pos.tropical - b.pos.tropical, TROPICAL)

        val lastNew = searchMoonPhase(0.0, n.time, -31.0)!!
        val nextNew = searchMoonPhase(0.0, n.time, 31.0)!!

        // Lunar "birthday" = Moon returns to the birth phase angle (synodic)
        val nextPhaseReturn = searchMoonPhase(b.phase, n.time, 31.0)!!
        // Lunar year = 12 phase returns. Find the next multiple of 12.
        val toNextYear = 12 * floor(synodic / 12 + 1) - synodic
        val estYear = toNextYear * SYNODIC
        val nextLunarYear = searchMoonPhase(b.phase, n.time.addDays(max(0.0, estYear - 4)), 8.0)!!

        val lunarYears = floor(synodic / 12).toInt()
        val moonOfYear = floor(mod(synodic, 12.0)).toInt() + 1
        val dayOfMoon = floor((synodic % 1) * SYNODIC).toInt() + 1

        return Report(
            birth = b, now = n, sun = sunState(n.time),
            elapsedDays = days,
            solarYears = days / SOLAR_YEAR,
            counts = Counts(synodic, sidereal, tropical, days / ANOMALISTIC, days / DRACONIC, synodic / 12),
            lunarAge = LunarAge(lunarYears, moonOfYear, dayOfMoon),
            moonAgeDays = n.time.ut - lastNew.ut,
            lastNew = lastNew, nextNew = nextNew,
            lunation = lunationNumber(lastNew),
            nextPhaseReturn = nextPhaseReturn,
            nextLunarYear = nextLunarYear,
            nextSiderealReturn = nextLonReturn(LonFrame.STAR, b.pos.star, n.time, SIDEREAL)!!,
            nextTropicalReturn = nextLonReturn(LonFrame.TROPICAL, b.pos.tropical, n.time, TROPICAL)!!,
            quarters = upcomingQuarters(n.time, 4),
            nextApsis = searchLunarApsis(n.time),
            nextNode = searchMoonNode(n.time),
            ayanamsa = ayanamsa(n.time),
            sky = observer?.let { riseSet(n.time, it) },
            birthSky = birthObserver?.let { riseSet(b.time, it) },
        )
    }

    /**
     * Lit region of the moon disc as x,y pairs (unit radius, y down).
     * Waxing lit on the right (northern-hemisphere view); [mirror] flips for south.
     */
    fun litPolygon(phase: Double, steps: Int = 48, mirror: Boolean = false): FloatArray {
        val c = cos(phase * PI / 180)
        val waxing = mod(phase, 360.0) < 180
        val right = FloatArray((steps + 1) * 2)
        val left = FloatArray((steps + 1) * 2)
        for (i in 0..steps) {
            val s = PI * i / steps
            val y = -cos(s)
            val w = sin(s)
            val l = if (waxing) w * c else -w
            val r = if (waxing) w else -w * c
            right[i * 2] = (if (mirror) -r else r).toFloat(); right[i * 2 + 1] = y.toFloat()
            left[i * 2] = (if (mirror) -l else l).toFloat(); left[i * 2 + 1] = y.toFloat()
        }
        // right edge top->bottom, then left edge bottom->top
        val out = FloatArray(right.size * 2)
        right.copyInto(out)
        for (i in 0..steps) {
            val j = steps - i
            out[right.size + i * 2] = left[j * 2]
            out[right.size + i * 2 + 1] = left[j * 2 + 1]
        }
        return out
    }

    /** Ecliptic band (J2000, star-fixed) split into runs by actual IAU constellation. */
    val eclipticConstellations: List<Band> by lazy {
        val t = Time(2000, 1, 1, 12, 0, 0.0)
        val runs = ArrayList<Band>()
        val step = 0.5
        var lon = 0.0
        while (lon < 360.0) {
            val v = rotEclEqj.rotate(Spherical(0.0, lon, 1.0).toVector(t))
            val eq = v.toEquatorial()
            val c = constellation(eq.ra, eq.dec)
            val last = runs.lastOrNull()
            if (last != null && last.symbol == c.symbol) runs[runs.size - 1] = last.copy(end = lon + step)
            else runs += Band(c.symbol, c.name, lon, lon + step)
            lon += step
        }
        // merge wrap-around run (Pisces spans 0 deg)
        if (runs.size > 1 && runs.first().symbol == runs.last().symbol) {
            val tail = runs.removeAt(runs.size - 1)
            runs[0] = runs[0].copy(start = tail.start - 360.0)
        }
        runs
    }

    /** Positions of Sun, Moon and naked-eye planets for the sky strip. */
    fun skyBodies(t: Time): List<BodyPos> = listOf(
        Triple("Sun", Body.Sun, "☉"), Triple("Moon", Body.Moon, "☾"), Triple("Mercury", Body.Mercury, "☿"),
        Triple("Venus", Body.Venus, "♀"), Triple("Mars", Body.Mars, "♂"), Triple("Jupiter", Body.Jupiter, "♃"),
        Triple("Saturn", Body.Saturn, "♄"),
    ).map { (name, body, glyph) -> BodyPos(name, glyph + "︎", frames(geoVector(body, t, Aberration.Corrected), t)) }

    /**
     * First time at/after [start] the Moon is inside IAU constellation [symbol] (e.g. "Crv"),
     * scanning every [stepHours] up to [maxDays]. Entry is refined to ~1 minute.
     */
    fun nextInConstellation(symbol: String, start: Time, maxDays: Double, stepHours: Double = 1.0): Time? {
        fun inside(t: Time): Boolean { val eq = geoMoon(t).toEquatorial(); return constellation(eq.ra, eq.dec).symbol == symbol }
        if (inside(start)) return start
        val step = stepHours / 24.0
        var prev = start
        var d = step
        while (d <= maxDays) {
            val t = start.addDays(d)
            if (inside(t)) {
                var lo = prev
                var hi = t
                while (hi.ut - lo.ut > 1.0 / 1440) {
                    val mid = lo.addDays((hi.ut - lo.ut) / 2)
                    if (inside(mid)) hi = mid else lo = mid
                }
                return hi
            }
            prev = t
            d += step
        }
        return null
    }

    /** All lunar events between [start] and [end] (UT day values), relative to [birth]. */
    fun events(birth: MoonState, start: Time, end: Time): List<LunarEvent> {
        val ev = ArrayList<LunarEvent>()
        var q = searchMoonQuarter(start)
        while (q.time.ut < end.ut) { ev += LunarEvent(q.time, EventKind.QUARTER, QUARTER_NAMES[q.quarter], q.quarter); q = nextMoonQuarter(q) }

        var p = searchMoonPhase(birth.phase, start, 31.0)
        while (p != null && p.ut < end.ut) {
            val k = cycleCount(p.ut - birth.time.ut, moonPhase(p) - birth.phase, SYNODIC).roundToInt()
            if (k > 0) ev += if (k % 12 == 0) LunarEvent(p, EventKind.LUNAR_YEAR, "Lunar year ${k / 12 + 1} begins")
                             else LunarEvent(p, EventKind.PHASE_RETURN, "Lunar birthday · synodic $k")
            p = searchMoonPhase(birth.phase, p.addDays(1.0), 31.0)
        }

        var s = nextLonReturn(LonFrame.STAR, birth.pos.star, start, SIDEREAL)
        while (s != null && s.ut < end.ut) {
            if (s.ut > birth.time.ut) ev += LunarEvent(s, EventKind.SIDEREAL_RETURN, "Moon return (sidereal)")
            s = nextLonReturn(LonFrame.STAR, birth.pos.star, s.addDays(0.5), SIDEREAL)
        }
        var tr = nextLonReturn(LonFrame.TROPICAL, birth.pos.tropical, start, TROPICAL)
        while (tr != null && tr.ut < end.ut) {
            if (tr.ut > birth.time.ut) ev += LunarEvent(tr, EventKind.TROPICAL_RETURN, "Moon return (tropical)")
            tr = nextLonReturn(LonFrame.TROPICAL, birth.pos.tropical, tr.addDays(0.5), TROPICAL)
        }

        var a = searchLunarApsis(start)
        while (a.time.ut < end.ut) {
            val name = if (a.kind == ApsisKind.Pericenter) "Perigee" else "Apogee"
            ev += LunarEvent(a.time, EventKind.APSIS, "$name · ${"%,.0f".format(a.distanceKm)} km")
            a = nextLunarApsis(a)
        }
        var nd = searchMoonNode(start)
        while (nd.time.ut < end.ut) {
            ev += LunarEvent(nd.time, EventKind.NODE, if (nd.kind == NodeEventKind.Ascending) "Ascending node" else "Descending node")
            nd = nextMoonNode(nd)
        }
        return ev.sortedBy { it.time.ut }
    }
}

fun apsisName(a: ApsisInfo) = if (a.kind == ApsisKind.Pericenter) "Perigee" else "Apogee"
