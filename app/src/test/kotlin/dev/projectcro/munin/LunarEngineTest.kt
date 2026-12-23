package dev.projectcro.munin

import dev.projectcro.munin.astro.Lunar
import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.moonPhase
import io.github.cosinekitty.astronomy.nextMoonQuarter
import io.github.cosinekitty.astronomy.searchMoonPhase
import io.github.cosinekitty.astronomy.searchMoonQuarter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Port of prototype/test/validate.js: checks against USNO data and internal consistency. */
class LunarEngineTest {

    private fun t(iso: String) = Time.fromMillisecondsSince1970(Instant.parse(iso).toEpochMilli())

    @Test
    fun quartersMatchUsno() {
        val usno = listOf(
            "2026-10-03T13:25:00Z", "2026-10-10T15:50:00Z", "2026-10-18T16:12:00Z",
            "2026-10-26T04:12:00Z", "2026-11-01T20:28:00Z", "2026-11-09T07:02:00Z",
        )
        var mq = searchMoonQuarter(t("2026-10-01T00:00:00Z"))
        for (iso in usno) {
            val diffMin = abs(mq.time.ut - t(iso).ut) * 1440
            assertTrue("$iso off by $diffMin min", diffMin < 2.0)
            mq = nextMoonQuarter(mq)
        }
    }

    @Test
    fun lunationNumbers() {
        val nm2000 = searchMoonPhase(0.0, t("2000-01-05T00:00:00Z"), 5.0)!!
        assertEquals(0, Lunar.lunationNumber(nm2000))
        val nmOct26 = searchMoonPhase(0.0, t("2026-10-09T00:00:00Z"), 5.0)!!
        assertEquals(331, Lunar.lunationNumber(nmOct26))
    }

    @Test
    fun twelveNewMoonsIsTwelveSynodicMonths() {
        val nm2000 = searchMoonPhase(0.0, t("2000-01-05T00:00:00Z"), 5.0)!!
        val nm12 = searchMoonPhase(0.0, nm2000.addDays(12 * 29.53 - 3), 6.0)!!
        val r = Lunar.report(nm2000, nm12)
        assertEquals(12.0, r.counts.synodic, 1e-4)
    }

    @Test
    fun returnsAndCountsAreConsistent() {
        val birth = t("1990-06-15T14:30:00Z")
        for (now in listOf("2026-10-30T20:00:00Z", "2001-02-03T04:05:00Z")) {
            val r = Lunar.report(birth, t(now))

            val ret = r.nextSiderealReturn
            assertEquals(0.0, Lunar.wrap180(Lunar.moonState(ret).pos.star - r.birth.pos.star), 0.01)
            val atRet = Lunar.report(birth, ret).counts.sidereal
            assertEquals(atRet.roundToInt().toDouble(), atRet, 1e-4)

            val atPhase = Lunar.report(birth, r.nextPhaseReturn).counts.synodic
            assertEquals(atPhase.roundToInt().toDouble(), atPhase, 1e-4)

            val atYear = Lunar.report(birth, r.nextLunarYear).counts.synodic / 12
            assertEquals(atYear.roundToInt().toDouble(), atYear, 1e-5)

            // integer part of the formula == brute-force count of phase returns
            var k = 0
            var p = searchMoonPhase(r.birth.phase, r.birth.time.addDays(0.01), 31.0)!!
            while (p.ut <= r.now.time.ut) { k++; p = searchMoonPhase(r.birth.phase, p.addDays(1.0), 31.0)!! }
            assertEquals(k, floor(r.counts.synodic).toInt())
        }
    }

    @Test
    fun fullMoonAndEclipticBand() {
        val s = Lunar.moonState(t("2026-10-26T04:12:00Z"))
        assertTrue(s.fraction > 0.99)
        assertEquals("Full Moon", Lunar.phaseName(s.phase))
        assertEquals("Aries", s.pos.constellation)
        assertEquals(13, Lunar.eclipticConstellations.size)
        assertTrue(Lunar.eclipticConstellations.any { it.symbol == "Oph" })
    }

    @Test
    fun corvusWatch() {
        val hit = Lunar.nextInConstellation("Crv", t("2026-10-30T20:00:00Z"), 5 * 365.25)!!
        val expected = t("2029-01-07T13:49:41Z")
        assertTrue("Corvus entry ${hit.ut} vs ${expected.ut}", abs(hit.ut - expected.ut) * 1440 < 5)
    }

    @Test
    fun litPolygonShape() {
        // full moon: right edge at +1, left edge at -1 along the equator
        val full = Lunar.litPolygon(180.0, 48)
        val mid = 24
        assertEquals(1.0, full[mid * 2].toDouble(), 1e-6)
        // new moon: degenerate (both edges equal)
        val nm = Lunar.litPolygon(0.0, 48)
        assertEquals(nm[mid * 2].toDouble(), nm[nm.size - 2 - mid * 2].toDouble(), 1e-6)
        assertTrue(moonPhase(t("2026-10-26T04:12:00Z")) in 179.9..180.1)
    }
}
