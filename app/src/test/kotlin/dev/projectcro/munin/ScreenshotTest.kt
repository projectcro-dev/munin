package dev.projectcro.munin

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams
import dev.projectcro.munin.astro.Frame
import dev.projectcro.munin.astro.Lunar
import dev.projectcro.munin.data.Settings
import dev.projectcro.munin.ui.screens.BirthScreen
import dev.projectcro.munin.ui.screens.CalendarScreen
import dev.projectcro.munin.ui.screens.CyclesScreen
import dev.projectcro.munin.ui.screens.MoonScreen
import dev.projectcro.munin.ui.screens.SkyScreen
import dev.projectcro.munin.ui.screens.computeMonth
import dev.projectcro.munin.ui.theme.MuninTheme
import dev.projectcro.munin.ui.theme.MurderBackground
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import io.github.cosinekitty.astronomy.Time
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

/**
 * JVM screenshot tests for all five Munin screens using Paparazzi (no emulator needed).
 * Fixed time: 2026-12-23 12:00 UTC. Birthday: 1990-06-15 10:30 America/New_York (placeholder).
 * Run via `./gradlew recordPaparazziDebug`; output lands in app/src/test/snapshots/images/.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
        theme = "android:Theme.Material3.DayNight.NoActionBar",
        renderingMode = SessionParams.RenderingMode.NORMAL,
    )

    private val birthTime: Time = Time.fromMillisecondsSince1970(
        LocalDateTime.of(1990, 6, 15, 10, 30, 0)
            .atZone(ZoneId.of("America/New_York")).toInstant().toEpochMilli()
    )

    private val nowTime: Time = Time.fromMillisecondsSince1970(
        LocalDateTime.of(2026, 12, 23, 12, 0, 0)
            .atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
    )

    private val report by lazy { Lunar.report(birthTime, nowTime) }

    private val settings = Settings(
        birthDate = "1990-06-15",
        birthTime = "10:30",
        birthZone = "America/New_York",
        welcomeSeen = true,
    )

    @Test fun moonScreen() = paparazzi.snapshot {
        MuninTheme {
            Column(Modifier.fillMaxSize().background(MurderBackground)) {
                MoonScreen(report, Frame.IAU, false)
            }
        }
    }

    @Test fun cyclesScreen() = paparazzi.snapshot {
        MuninTheme {
            Column(Modifier.fillMaxSize().background(MurderBackground)) {
                CyclesScreen(report, Frame.IAU, false)
            }
        }
    }

    @Test fun calendarScreen() {
        val month = YearMonth.of(2026, 12)
        val data = computeMonth(month, report.birth, ZoneId.of("UTC"))
        paparazzi.snapshot {
            MuninTheme {
                Column(Modifier.fillMaxSize().background(MurderBackground)) {
                    CalendarScreen(report.birth, Frame.IAU, false, nowTime, null, preloadedData = data)
                }
            }
        }
    }

    @Test fun skyScreen() {
        val corvus = Lunar.nextInConstellation("Crv", nowTime, 5 * 365.25)
        println("Corvus next (2026-12-23 12:00 UTC, window 5 years): $corvus")
        paparazzi.snapshot {
            MuninTheme {
                Column(Modifier.fillMaxSize().background(MurderBackground)) {
                    SkyScreen(
                        report, Frame.IAU,
                        corvusNext = { t -> Lunar.nextInConstellation("Crv", t, 5 * 365.25) },
                        preloadedCorvus = corvus,
                    )
                }
            }
        }
    }

    @Test fun birthScreen() = paparazzi.snapshot {
        MuninTheme {
            Column(Modifier.fillMaxSize().background(MurderBackground)) {
                BirthScreen(settings, report, {}, {})
            }
        }
    }
}
