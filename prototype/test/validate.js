// Validates lunar.js against USNO reference data. Run: NODE_PATH=<dir containing astronomy-engine> node validate.js
const L = require('../lunar.js');
const A = require('astronomy-engine');
let fail = 0;
const check = (name, ok, detail) => { console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}  ${detail}`); if (!ok) fail++; };

// 1. Quarter times vs USNO (UTC, minute precision)
const usno = [['Last Quarter', '2026-10-03T13:25Z'], ['New Moon', '2026-10-10T15:50Z'], ['First Quarter', '2026-10-18T16:12Z'],
  ['Full Moon', '2026-10-26T04:12Z'], ['Last Quarter', '2026-11-01T20:28Z'], ['New Moon', '2026-11-09T07:02Z']];
let mq = A.SearchMoonQuarter(new Date('2026-10-01T00:00Z'));
for (const [name, iso] of usno) {
  const diffMin = Math.abs(mq.time.date - new Date(iso)) / 60000;
  check(`USNO ${name} ${iso}`, diffMin < 2, `engine=${mq.time.date.toISOString()} diff=${diffMin.toFixed(2)} min`);
  mq = A.NextMoonQuarter(mq);
}

// 2. Lunation number anchor: Meeus LN 0 = 2000-01-06 new moon
const nm2000 = A.SearchMoonPhase(0, new Date('2000-01-05T00:00Z'), 5);
check('Meeus LN 0', L.lunationNumber(nm2000) === 0, `t=${nm2000.date.toISOString()}`);
const nmOct26 = A.SearchMoonPhase(0, new Date('2026-10-09T00:00Z'), 5);
check('Meeus LN Oct-2026 = 331', L.lunationNumber(nmOct26) === 331, `LN=${L.lunationNumber(nmOct26)} (Brown ${L.lunationNumber(nmOct26) + 953})`);

// 3. Birth exactly at a new moon -> 12 new moons later synodic count = 12.000
const nm12 = A.SearchMoonPhase(0, nm2000.AddDays(12 * 29.53 - 3), 6);
const r12 = L.report(nm2000.date, nm12.date);
check('synodic count after 12 new moons', Math.abs(r12.counts.synodic - 12) < 1e-4, `count=${r12.counts.synodic.toFixed(6)}`);

// 4. Sidereal return found by search really matches birth star-longitude, and counts integer there
const birth = new Date('1990-06-15T14:30Z');
for (const now of ['2026-10-30T20:00Z', '2001-02-03T04:05Z']) {
  const r = L.report(birth, new Date(now));
  const ret = r.nextSiderealReturn;
  const lonAt = L.moonState(ret.date).star;
  check(`sidereal return lon (${now})`, Math.abs(L.wrap180(lonAt - r.birth.star)) < 0.01, `return=${ret.date.toISOString()} dLon=${L.wrap180(lonAt - r.birth.star).toExponential(2)}`);
  const rAt = L.report(birth, ret.date);
  const fracS = Math.abs(rAt.counts.sidereal - Math.round(rAt.counts.sidereal));
  check(`sidereal count integral at return`, fracS < 1e-4, `count=${rAt.counts.sidereal.toFixed(6)}`);
  const pr = r.nextPhaseReturn;
  const rP = L.report(birth, pr.date);
  check(`synodic count integral at phase return`, Math.abs(rP.counts.synodic - Math.round(rP.counts.synodic)) < 1e-4, `count=${rP.counts.synodic.toFixed(6)}`);
  const rY = L.report(birth, r.nextLunarYear.date);
  check(`next lunar year multiple of 12`, Math.abs(rY.counts.synodic / 12 - Math.round(rY.counts.synodic / 12)) < 1e-5, `syn=${rY.counts.synodic.toFixed(5)} at ${r.nextLunarYear.date.toISOString()}`);
  // count vs brute-force new-moon counting
  let k = 0, t = A.SearchMoonPhase(r.birth.phase, r.birth.time.AddDays(0.01), 31);
  while (t.ut <= r.now.time.ut) { k++; t = A.SearchMoonPhase(r.birth.phase, t.AddDays(1), 31); }
  check(`synodic integer part == brute force phase returns`, Math.floor(r.counts.synodic) === k, `formula=${r.counts.synodic.toFixed(4)} brute=${k}`);
}

// 5. Full Moon 2026-10-26 Moon constellation / illumination sanity
const s = L.moonState(new Date('2026-10-26T04:12Z'));
check('full moon illumination ~1', s.fraction > 0.99, `frac=${s.fraction.toFixed(4)} phase=${s.phase.toFixed(2)} ${L.phaseName(s.phase)} in ${s.constellation}`);
const band = L.eclipticConstellations();
check('ecliptic band has 13 zodiacal constellations', band.length === 13, band.map(b => `${b.symbol} ${b.start.toFixed(1)}-${b.end.toFixed(1)}`).join(', '));

console.log(fail ? `\n${fail} FAILED` : '\nALL PASSED');
process.exit(fail ? 1 : 0);
