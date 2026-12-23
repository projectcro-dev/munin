/*
 * Munin lunar engine (prototype).
 * Pure functions on top of Astronomy Engine. No network, no state.
 * This file is the reference spec for the Kotlin port (LunarEngine.kt).
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory(require('astronomy-engine'));
  else root.Lunar = factory(root.Astronomy);
})(typeof self !== 'undefined' ? self : this, function (A) {
  'use strict';

  // Mean month lengths in days (Meeus / IERS values).
  const SYNODIC = 29.530588853;     // new moon -> new moon
  const SIDEREAL = 27.321661547;    // return to same position vs. fixed stars
  const TROPICAL = 27.321582241;    // return to same ecliptic longitude of date (vs. equinox)
  const ANOMALISTIC = 27.554549878; // perigee -> perigee
  const DRACONIC = 27.212220817;    // ascending node -> ascending node
  const SOLAR_YEAR = 365.24219;
  const LUNAR_YEAR = 12 * SYNODIC;  // 354.367 d

  const mod = (a, n) => ((a % n) + n) % n;
  const wrap180 = a => mod(a + 180, 360) - 180;

  const SIGNS = ['Aries', 'Taurus', 'Gemini', 'Cancer', 'Leo', 'Virgo',
    'Libra', 'Scorpio', 'Sagittarius', 'Capricorn', 'Aquarius', 'Pisces'];
  // U+FE0E forces text (not emoji) presentation
  const SIGN_GLYPHS = ['♈', '♉', '♊', '♋', '♌', '♍', '♎', '♏', '♐', '♑', '♒', '♓'].map(g => g + '︎');

  // Lahiri (Chitrapaksha) ayanamsa, linear approximation: ~23.857 deg at J2000,
  // precessing ~50.29"/yr. Good to ~0.01 deg over a human lifetime.
  function ayanamsa(t) {
    return 23.857 + (t.tt / 365.25) * (50.2875 / 3600);
  }

  // Star-fixed (J2000 mean ecliptic) longitude of a geocentric EQJ vector.
  function starLon(vecEqj) {
    const s = A.SphereFromVector(A.RotateVector(A.Rotation_EQJ_ECL(), vecEqj));
    return { lon: mod(s.lon, 360), lat: s.lat };
  }

  // Longitude of a body in each supported frame.
  //   iau:      J2000 ecliptic (star-fixed); label comes from real IAU constellation lookup
  //   tropical: true ecliptic of date (0 = vernal equinox)
  //   sidereal: tropical minus Lahiri ayanamsa
  function frames(vecEqj, t) {
    const star = starLon(vecEqj);
    const trop = A.Ecliptic(vecEqj);
    const eq = A.EquatorFromVector(vecEqj);
    const con = A.Constellation(eq.ra, eq.dec);
    const tropLon = mod(trop.elon, 360);
    const sidLon = mod(tropLon - ayanamsa(t), 360);
    return {
      star: star.lon, starLat: star.lat,
      tropical: tropLon, tropLat: trop.elat,
      sidereal: sidLon,
      ra: eq.ra, dec: eq.dec,
      constellation: con.name, conSymbol: con.symbol,
      tropicalSign: Math.floor(tropLon / 30),
      siderealSign: Math.floor(sidLon / 30),
    };
  }

  function moonState(date) {
    const t = A.MakeTime(date);
    const geo = A.GeoMoon(t);
    const illum = A.Illumination(A.Body.Moon, t);
    const lib = A.Libration(t);
    return {
      time: t,
      phase: A.MoonPhase(t),                 // 0 new, 90 first qtr, 180 full, 270 last qtr
      fraction: illum.phase_fraction,        // 0..1 illuminated
      magnitude: illum.mag,
      distanceKm: lib.dist_km,
      diameterDeg: lib.diam_deg,
      libLat: lib.elat, libLon: lib.elon,
      ...frames(geo, t),
    };
  }

  function sunState(date) {
    const t = A.MakeTime(date);
    return frames(A.GeoVector(A.Body.Sun, t, true), t);
  }

  function phaseName(phase) {
    const names = ['New Moon', 'Waxing Crescent', 'First Quarter', 'Waxing Gibbous',
      'Full Moon', 'Waning Gibbous', 'Last Quarter', 'Waning Crescent'];
    return names[Math.floor(mod(phase + 22.5, 360) / 45)];
  }

  // Count of elapsed cycles, exact at both ends: the fractional part comes from the
  // real angle difference, the integer part from the mean period (safe because the
  // true month never drifts more than ~0.6 d from the mean, well under half a cycle).
  function cycleCount(days, deltaDeg, period) {
    const f = mod(deltaDeg, 360) / 360;
    return Math.round(days / period - f) + f;
  }

  const lonGetter = {
    star: t => starLon(A.GeoMoon(t)).lon,
    tropical: t => mod(A.EclipticGeoMoon(t).lon, 360),
  };

  // Next time after `start` the Moon's longitude (in `frame`) equals `target`.
  function nextLonReturn(frame, target, start, period) {
    const get = lonGetter[frame];
    let est = mod(target - get(start), 360) / 360 * period;
    if (est < 1e-3) est += period;
    const t1 = start.AddDays(Math.max(1e-4, est - 3));
    const t2 = start.AddDays(est + 3);
    return A.Search(t => wrap180(get(t) - target), t1, t2, { dt_tolerance_seconds: 1 });
  }

  function riseSet(date, obs) {
    const t = A.MakeTime(date);
    const eq = A.Equator(A.Body.Moon, t, obs, true, true);
    const hor = A.Horizon(t, obs, eq.ra, eq.dec, 'normal');
    return {
      altitude: hor.altitude,
      azimuth: hor.azimuth,
      nextRise: A.SearchRiseSet(A.Body.Moon, obs, +1, t, 1.5),
      nextSet: A.SearchRiseSet(A.Body.Moon, obs, -1, t, 1.5),
    };
  }

  function upcomingQuarters(date, n) {
    const out = [];
    let mq = A.SearchMoonQuarter(date);
    for (let i = 0; i < n; i++) { out.push(mq); mq = A.NextMoonQuarter(mq); }
    return out;
  }

  // Meeus lunation number: LN 0 = new moon of 2000-01-06 18:14 UTC. Brown LN = Meeus + 953.
  function lunationNumber(newMoonTime) {
    return Math.round((newMoonTime.ut - 5.2597) / SYNODIC);
  }

  /*
   * Full report for `now` relative to `birth`.
   * birth: { date: Date (UTC instant), observer?: Observer }
   * opts:  { observer?: Observer }  current location (manual), optional
   */
  function report(birthDate, nowDate, opts = {}) {
    const b = moonState(birthDate);
    const n = moonState(nowDate);
    const sun = sunState(nowDate);
    const days = (n.time.ut - b.time.ut);

    const synodic = cycleCount(days, n.phase - b.phase, SYNODIC);
    const sidereal = cycleCount(days, n.star - b.star, SIDEREAL);
    const tropical = cycleCount(days, n.tropical - b.tropical, TROPICAL);

    const lastNew = A.SearchMoonPhase(0, n.time, -31);
    const nextNew = A.SearchMoonPhase(0, n.time, 31);
    const moonAge = n.time.ut - lastNew.ut;

    // Lunar "birthday" = Moon returns to the birth phase angle (synodic)
    const nextPhaseReturn = A.SearchMoonPhase(b.phase, n.time, 31);
    // Lunar year = 12 phase returns. Find the next multiple of 12.
    const toNextYear = 12 * Math.floor(synodic / 12 + 1) - synodic;
    const estYear = toNextYear * SYNODIC;
    const nextLunarYear = A.SearchMoonPhase(b.phase, n.time.AddDays(Math.max(0, estYear - 4)), 8);

    const lunarYears = Math.floor(synodic / 12);
    const moonOfYear = Math.floor(mod(synodic, 12)) + 1;
    const dayOfMoon = Math.floor((synodic % 1) * SYNODIC) + 1;

    const out = {
      birth: b, now: n, sun,
      elapsedDays: days,
      solarYears: days / SOLAR_YEAR,
      counts: {
        synodic, sidereal, tropical,
        anomalistic: days / ANOMALISTIC,   // mean-period estimate
        draconic: days / DRACONIC,         // mean-period estimate
        lunarYears: synodic / 12,
      },
      lunarAge: { years: lunarYears, moon: moonOfYear, day: dayOfMoon },
      moonAgeDays: moonAge,
      lastNew, nextNew,
      lunation: lunationNumber(lastNew),
      nextPhaseReturn,
      nextLunarYear,
      nextSiderealReturn: nextLonReturn('star', b.star, n.time, SIDEREAL),
      nextTropicalReturn: nextLonReturn('tropical', b.tropical, n.time, TROPICAL),
      quarters: upcomingQuarters(n.time, 4),
      nextApsis: A.SearchLunarApsis(n.time),
      nextNode: A.SearchMoonNode(n.time),
      ayanamsa: ayanamsa(n.time),
    };
    if (opts.observer) out.sky = riseSet(n.time, opts.observer);
    if (opts.birthObserver) out.birthSky = riseSet(b.time, opts.birthObserver);
    return out;
  }

  // Lit region of the moon disc as a list of [x,y] points (unit radius, y down).
  // Waxing lit on the right (northern-hemisphere view); `mirror` flips for south.
  function litPolygon(phase, steps = 48, mirror = false) {
    const c = Math.cos(phase * Math.PI / 180);
    const waxing = mod(phase, 360) < 180;
    const right = [], left = [];
    for (let i = 0; i <= steps; i++) {
      const s = Math.PI * i / steps;
      const y = -Math.cos(s), w = Math.sin(s);
      const l = waxing ? w * c : -w;
      const r = waxing ? w : -w * c;
      right.push([mirror ? -r : r, y]);
      left.push([mirror ? -l : l, y]);
    }
    return right.concat(left.reverse());
  }

  // Ecliptic band (J2000, star-fixed) split into runs by actual IAU constellation.
  let _band = null;
  function eclipticConstellations(stepDeg = 0.5) {
    if (_band) return _band;
    const t = A.MakeTime(new Date(Date.UTC(2000, 0, 1, 12)));
    const rot = A.Rotation_ECL_EQJ();
    const runs = [];
    for (let lon = 0; lon < 360; lon += stepDeg) {
      const v = A.RotateVector(rot, A.VectorFromSphere(new A.Spherical(0, lon, 1), t));
      const eq = A.EquatorFromVector(v);
      const c = A.Constellation(eq.ra, eq.dec);
      const last = runs[runs.length - 1];
      if (last && last.symbol === c.symbol) last.end = lon + stepDeg;
      else runs.push({ symbol: c.symbol, name: c.name, start: lon, end: lon + stepDeg });
    }
    // merge wrap-around run (Pisces spans 0 deg)
    if (runs.length > 1 && runs[0].symbol === runs[runs.length - 1].symbol) {
      const tail = runs.pop();
      runs[0].start = tail.start - 360;
    }
    _band = runs;
    return runs;
  }

  // First time at/after `start` the Moon is inside IAU constellation `symbol` (e.g. 'Crv'),
  // scanning hourly up to `maxDays`. Returns AstroTime or null.
  function nextInConstellation(symbol, start, maxDays, stepHours = 1) {
    const inside = t => { const eq = A.EquatorFromVector(A.GeoMoon(t)); return A.Constellation(eq.ra, eq.dec).symbol === symbol; };
    if (inside(start)) return start;
    const step = stepHours / 24;
    let prev = start;
    for (let d = step; d <= maxDays; d += step) {
      const t = start.AddDays(d);
      if (inside(t)) {
        // bisect the entry to ~1 minute
        let lo = prev, hi = t;
        while (hi.ut - lo.ut > 1 / 1440) { const mid = lo.AddDays((hi.ut - lo.ut) / 2); if (inside(mid)) hi = mid; else lo = mid; }
        return hi;
      }
      prev = t;
    }
    return null;
  }

  // Positions of Sun, Moon and naked-eye planets for the sky strip.
  function skyBodies(date) {
    const t = A.MakeTime(date);
    const list = [['Sun', A.Body.Sun, '☉'], ['Moon', A.Body.Moon, '☾'], ['Mercury', A.Body.Mercury, '☿'],
      ['Venus', A.Body.Venus, '♀'], ['Mars', A.Body.Mars, '♂'], ['Jupiter', A.Body.Jupiter, '♃'],
      ['Saturn', A.Body.Saturn, '♄']];
    return list.map(([name, body, glyph]) => ({ name, glyph, ...frames(A.GeoVector(body, t, true), t) }));
  }

  return {
    SYNODIC, SIDEREAL, TROPICAL, ANOMALISTIC, DRACONIC, LUNAR_YEAR, SOLAR_YEAR, SIGNS, SIGN_GLYPHS,
    mod, wrap180, ayanamsa, moonState, sunState, phaseName, cycleCount, nextLonReturn,
    report, litPolygon, eclipticConstellations, skyBodies, riseSet, lunationNumber, nextInConstellation,
  };
});
