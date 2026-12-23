/*
 * Munin moon disc renderer (prototype). Shared by index.html and design galleries.
 * Spec for the Compose MoonDisc component. Depends on Lunar.litPolygon.
 */
(function (root) {
  'use strict';

  // Crow silhouette from Media/CrowIcon.svg (bbox x 28.15–156.70, y 43.78–233.80; eye is an evenodd cutout).
  const CROW_PATH = 'm 154.33111,229.70079 c -1.10153,-2.25589 -3.13317,-6.43113 -4.51478,-9.27832 -1.3816,-2.84719 -2.53895,-5.17591 -2.57188,-5.17494 -0.0329,10e-4 -2.21397,3.35439 -4.84675,7.45205 -7.51142,11.69079 -7.03527,10.98773 -7.15436,10.56392 -0.0555,-0.1976 -0.98662,-5.66095 -2.06913,-12.14079 -1.08251,-6.47984 -1.98364,-11.79524 -2.0025,-11.81204 -0.0189,-0.0168 -3.53714,2.1678 -7.81838,4.85462 -4.28124,2.68683 -7.8199,4.8497 -7.86369,4.80637 -0.0438,-0.0433 1.58671,-8.10834 3.62332,-17.92226 2.03661,-9.81392 3.68913,-17.90726 3.67226,-17.98518 -0.0225,-0.10423 -51.95798,-40.33953 -53.303259,-41.29499 -0.208317,-0.14795 0.149504,-1.13375 6.179033,-17.02314 3.520087,-9.27635 6.360836,-16.88194 6.312781,-16.90131 -0.08338,-0.0336 -53.309247,10.22347 -53.612274,10.33155 -0.08022,0.0286 -0.174746,0.005 -0.210055,-0.0519 -0.0353,-0.0571 10.431047,-8.41626 23.258572,-18.575854 12.827529,-10.15958 23.363674,-18.50699 23.413661,-18.54979 0.04998,-0.0428 0.998827,-4.61614 2.108541,-10.16297 1.109709,-5.54684 2.038828,-10.103544 2.064704,-10.126016 0.140452,-0.121974 42.879046,-16.978989 42.926796,-16.931245 0.0314,0.03135 1.72797,14.089767 3.77026,31.240921 2.04229,17.15115 3.73682,31.291694 3.76562,31.423424 0.0288,0.13173 6.17082,10.06659 13.64893,22.07747 l 13.59656,21.83796 v 41.72201 c 0,37.60435 -0.0183,41.72202 -0.18562,41.72202 -0.12506,0 -0.83904,-1.33821 -2.18836,-4.10161 z M 98.313059,94.037296 c 2.115281,-0.41114 4.100361,-2.3542 4.699051,-4.59957 0.21338,-0.80027 0.2046,-2.36278 -0.0181,-3.21769 -0.4025,-1.54534 -1.18652,-2.67295 -2.49701,-3.59136 -1.408834,-0.98732 -2.894614,-1.35505 -4.565767,-1.13001 -1.97047,0.26534 -3.923166,1.64608 -4.76798,3.37141 -1.216713,2.48486 -0.839556,5.32213 0.967243,7.27635 1.609693,1.74103 3.686138,2.37609 6.182545,1.89087 z';

  // Same placement as icon C2 (moon r=26 at (53,48), crow at (52,60) scale .34), rescaled to moon radius 48.
  const CROW_TRANSFORM = 'translate(-1.85,22.15) scale(.6277) translate(-92.4,-138.8)';

  const MARIA = [[-14, -18, 13, 10], [6, -22, 9, 8], [12, -6, 10, 13], [-22, 4, 11, 15], [-4, 10, 8, 6], [18, 18, 7, 6], [-10, 26, 6, 5]]
    .map(([x, y, rx, ry]) => `<ellipse cx="${x}" cy="${y}" rx="${rx}" ry="${ry}" fill="#5c5566" opacity=".11"/>`).join('');

  const DEFS = `<svg width="0" height="0" style="position:absolute" aria-hidden="true"><defs>
    <radialGradient id="lit" cx="38%" cy="35%" r="75%"><stop offset="0" stop-color="#fbf8ef"/><stop offset=".65" stop-color="#e3ddcf"/><stop offset="1" stop-color="#b9b2a2"/></radialGradient>
    <radialGradient id="dark" cx="50%" cy="50%" r="60%"><stop offset="0" stop-color="#2a2733"/><stop offset="1" stop-color="#141318"/></radialGradient>
    <radialGradient id="halo" cx="50%" cy="50%" r="50%"><stop offset=".72" stop-color="#9B59B6" stop-opacity=".55"/><stop offset="1" stop-color="#9B59B6" stop-opacity="0"/></radialGradient>
  </defs></svg>`;
  if (typeof document !== 'undefined' && !document.getElementById('lit')) document.body.insertAdjacentHTML('afterbegin', DEFS);

  /*
   * phase: 0..360 (0 new, 180 full). opts:
   *   detail  shaded disc with halo and maria (false = flat mini icon)
   *   frac    illuminated fraction, drives halo strength
   *   mirror  southern-hemisphere view (lit side flipped)
   *   crow    overlay the Munin crow silhouette (detail only)
   */
  function moonSVG(phase, size, { detail = true, frac = 1, mirror = false, crow = false } = {}) {
    const R = 48;
    const pts = root.Lunar.litPolygon(phase, detail ? 72 : 24, mirror).map(([x, y]) => `${(x * R).toFixed(2)},${(y * R).toFixed(2)}`).join(' ');
    if (!detail) return `<svg width="${size}" height="${size}" viewBox="-50 -50 100 100"><circle r="${R}" fill="#2a2731"/><polygon points="${pts}" fill="#e9e4d8"/></svg>`;
    // the crow's neck runs below the disc, so the crow variant gets a taller canvas
    const vh = crow ? 152 : 132;
    return `<svg width="${size}" height="${(size * vh / 132).toFixed(0)}" viewBox="-66 -66 132 ${vh}">
    <circle r="64" fill="url(#halo)" opacity="${(0.12 + 0.6 * frac).toFixed(2)}"/>
    <circle r="${R}" fill="url(#dark)"/>
    <polygon points="${pts}" fill="url(#lit)"/>
    ${MARIA}
    <circle r="${R}" fill="none" stroke="#000" stroke-opacity=".25"/>
    ${crow ? `<path d="${CROW_PATH}" transform="${CROW_TRANSFORM}" fill="#050505" fill-rule="evenodd" stroke="#9B59B6" stroke-opacity=".35" stroke-width="2" stroke-linejoin="round"/>` : ''}
  </svg>`;
  }

  root.MoonSVG = moonSVG;
  root.CROW_PATH = CROW_PATH;
})(typeof self !== 'undefined' ? self : this);
