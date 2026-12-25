/* Art kit for the prototype: every friend, prop and setting as SVG strings.
   Friends: viewBox -100 -198 200 208, feet at (0,0). Props: origin bottom-centre.
   Settings: 1180x820 far + mid backdrops, friend spots and prop zones in stage pixels. */
window.ART = (function () {
  const INK = '#3b2f2f';
  const PAINT = { red: '#E63946', orange: '#F4A261', yellow: '#FFD54A', green: '#6BCB77', blue: '#4D96FF', purple: '#9B5DE5', pink: '#FF7EB6' };

  function eye(x, y, r) {
    return `<g class="eye"><circle cx="${x}" cy="${y}" r="${r}" fill="${INK}"/><circle cx="${x + r * 0.35}" cy="${y - r * 0.42}" r="${r * 0.4}" fill="#fff"/></g>`;
  }
  const happyEye = (x, y, r) => `<path d="M${x - r} ${y + 1} Q${x} ${y - r * 1.25} ${x + r} ${y + 1}" stroke="${INK}" stroke-width="${r * 0.55}" fill="none" stroke-linecap="round"/>`;
  const sleepEye = (x, y, r) => `<path d="M${x - r} ${y - 1} Q${x} ${y + r * 1.15} ${x + r} ${y - 1}" stroke="${INK}" stroke-width="${r * 0.5}" fill="none" stroke-linecap="round"/>`;
  function eyes(pts, r) { // pts = [[x,y],...]
    return `<g class="eo">${pts.map(p => eye(p[0], p[1], r)).join('')}</g>` +
      `<g class="eh">${pts.map(p => happyEye(p[0], p[1], r)).join('')}</g>` +
      `<g class="es">${pts.map(p => sleepEye(p[0], p[1], r)).join('')}</g>`;
  }
  const cheek = (x, y, rx = 9, ry = 6) => `<ellipse cx="${x}" cy="${y}" rx="${rx}" ry="${ry}" fill="#FF8FA3" opacity=".55"/>`;
  // Worried brows: the end nearer the nose is higher. pts = [[x, y, side]], side 1 when the nose is to the right of the eye.
  const worried = (pts) => `<g class="brow">${pts.map(([x, y, side]) => `<path d="M${x - 9} ${y + 4 * side} Q${x + 2 * side} ${y - 3} ${x + 9} ${y - 4 * side}" stroke="${INK}" stroke-width="3.6" fill="none" stroke-linecap="round"/>`).join('')}</g>`;

  // ---------- paper edge: plain vector, no filters (task 1965). The piece's own outer shapes are drawn once more
  // behind it, flat cream with a round cream stroke, so the app's vector converter can carry it.
  const EDGE = '#FFFBEF';
  const EDGE_W = { far: 2, mid: 3, prop: 2.5, friend: 4 };
  // removes every balanced <g class="cls">..</g> whose class attribute starts with one of the given names
  function dropGroups(svg, names) {
    for (const n of names) {
      const open = `<g class="${n}"`;
      let i;
      while ((i = svg.indexOf(open)) >= 0) {
        const re = /<g[\s>]|<\/g>/g; re.lastIndex = i;
        let depth = 0, m, j = svg.length;
        while ((m = re.exec(svg))) { depth += m[0] === '</g>' ? -1 : 1; if (depth === 0) { j = m.index + 4; break; } }
        svg = svg.slice(0, i) + svg.slice(j);
      }
    }
    return svg;
  }
  // The edge of a drawing: face, glows, details and anything see-through are left out; the rest turns flat cream.
  function edgeOf(inner, w) {
    let s = dropGroups(inner, ['eo', 'eh', 'es', 'brow', 'wmouth', 'glow', 'sm-scarf paint']);
    s = s.replace(/<(?:path|ellipse|circle|rect)\b[^>]*\sclass="(?:sm-nose|glow)"[^>]*\/>/g, '');
    s = s.replace(/<(?:path|ellipse|circle|rect)\b[^>]*\sopacity="[^"]*"[^>]*\/>/g, '');
    s = s.replace(/<(?:path|ellipse|circle|rect)\b[^>]*\sfill="none"[^>]*\/>/g, '');
    s = s.replace(/\s(?:stroke|stroke-width|stroke-linecap|stroke-linejoin|stroke-dasharray|fill|class|opacity)="[^"]*"/g, '');
    return `<g class="edge" fill="${EDGE}" stroke="${EDGE}" stroke-width="${w * 2}" stroke-linejoin="round" stroke-linecap="round">${s}</g>`;
  }
  const withEdge = (svg, w, src) => edgeOf(src || svg, w) + svg;

  function spikes(cx, cy, rx, ry, a0, a1, n, k) {
    let d = '';
    for (let i = 0; i <= n * 2; i++) {
      const a = (a0 + (a1 - a0) * i / (n * 2)) * Math.PI / 180;
      const f = i % 2 ? k : 1;
      const x = cx + Math.cos(a) * rx * f, y = cy + Math.sin(a) * ry * f;
      d += (i ? 'L' : 'M') + x.toFixed(1) + ' ' + y.toFixed(1) + ' ';
    }
    return d + 'Z';
  }

  const FRIENDS = {
    pip: { scale: 0.78, faces: 'left', moves: ['waddle', 'flap'], draw: () => `
      <g class="fbody">
        <ellipse cx="-14" cy="-6" rx="17" ry="7" fill="#FF9F43"/><ellipse cx="22" cy="-6" rx="17" ry="7" fill="#FF9F43"/>
        <path d="M50 -64 C62 -86 80 -92 86 -84 C88 -72 76 -58 60 -50Z" fill="#F7C232"/>
        <path d="M-58 -58 C-58 -104 52 -110 62 -64 C68 -22 30 -12 0 -12 C-40 -12 -58 -28 -58 -58Z" fill="#FFD54A"/>
        <ellipse cx="-8" cy="-38" rx="34" ry="21" fill="#FFE58A"/>
        <g class="wing-r"><path d="M-8 -66 C10 -86 48 -80 48 -54 C44 -36 10 -38 -8 -66Z" fill="#F7C232"/></g>
        <g class="head">
          <circle cx="-22" cy="-112" r="42" fill="#FFD54A"/>
          <path d="M-34 -146 C-36 -166 -16 -172 -14 -156 C-8 -168 8 -162 0 -144Z" fill="#F7C232"/>
          <path d="M-54 -112 C-74 -116 -88 -108 -86 -100 C-84 -92 -70 -90 -52 -96Z" fill="#FF9F43"/>
          ${eyes([[-32, -122]], 8)}${worried([[-32, -137, -1]])}
          ${cheek(-20, -100)}
        </g>
      </g>` },
    fern: { scale: 0.8, pv: '-100 -156 200 168', moves: ['bighop'], draw: () => `
      <g class="fbody">
        <ellipse cx="-44" cy="-8" rx="24" ry="9" fill="#4E9F35"/><ellipse cx="44" cy="-8" rx="24" ry="9" fill="#4E9F35"/>
        <ellipse cx="0" cy="-50" rx="72" ry="46" fill="#66BB4A"/>
        <ellipse cx="0" cy="-32" rx="46" ry="26" fill="#B8E58E"/>
        <circle cx="-58" cy="-38" r="6" fill="#4E9F35"/><circle cx="56" cy="-34" r="5" fill="#4E9F35"/>
        <g class="head">
          <ellipse cx="0" cy="-76" rx="60" ry="34" fill="#66BB4A"/>
          <circle cx="-34" cy="-92" r="27" fill="#66BB4A"/><circle cx="34" cy="-92" r="27" fill="#66BB4A"/>
          <circle cx="-34" cy="-95" r="18" fill="#fff"/><circle cx="34" cy="-95" r="18" fill="#fff"/>
          ${eyes([[-32, -95], [36, -95]], 9)}${worried([[-34, -110, 1], [34, -110, -1]])}
          <g class="smile"><path d="M-30 -62 Q0 -42 30 -62" stroke="#2F4A22" stroke-width="5" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-13 -50 Q0 -60 13 -50" stroke="#2F4A22" stroke-width="4.5" fill="none" stroke-linecap="round"/></g>
          ${cheek(-50, -64)}${cheek(50, -64)}
        </g>
      </g>` },
    tully: { scale: 0.85, faces: 'right', pv: '-104 -150 210 162', moves: ['bob', 'wiggle'], draw: () => {
      const hex = (cx, cy, r) => `<path d="M${[30, 90, 150, 210, 270, 330].map(a => `${(cx + r * Math.cos(a * Math.PI / 180)).toFixed(1)} ${(cy + r * 0.92 * Math.sin(a * Math.PI / 180)).toFixed(1)}`).join('L')}Z" fill="#62BF88" stroke="#62BF88" stroke-width="7" stroke-linejoin="round"/>`;
      return `
      <g class="fbody">
        <ellipse cx="-62" cy="-10" rx="16" ry="11" fill="#9CCF7E"/><ellipse cx="-22" cy="-8" rx="16" ry="11" fill="#9CCF7E"/><ellipse cx="22" cy="-10" rx="16" ry="11" fill="#9CCF7E"/>
        <g class="head">
          <path d="M24 -40 C28 -68 54 -84 76 -78 C92 -72 94 -44 76 -34 C58 -26 38 -28 24 -40Z" fill="#9CCF7E"/>
          ${eyes([[72, -62]], 6.5)}${worried([[72, -75, 1]])}
          <g class="smile"><path d="M64 -44 Q74 -38 84 -46" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M67 -40 Q74 -47 82 -41" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/></g>
          ${cheek(62, -48, 7, 5)}
        </g>
        <path d="M-88 -22 C-92 -84 -46 -116 -8 -116 C34 -116 62 -84 60 -22Z" fill="#3E9F6B"/>
        ${hex(-14, -84, 17)}${hex(-56, -62, 14)}${hex(26, -62, 14)}
        <path d="M-92 -28 Q-16 -10 66 -28 Q74 -16 64 -10 Q-16 8 -90 -10 Q-100 -18 -92 -28Z" fill="#2F7F55"/>
      </g>`; } },
    olive: { scale: 0.82, moves: ['headspin', 'flap'], draw: () => `
      <g class="fbody">
        <ellipse cx="-20" cy="-6" rx="13" ry="6" fill="#F2A541"/><ellipse cx="20" cy="-6" rx="13" ry="6" fill="#F2A541"/>
        <ellipse cx="0" cy="-72" rx="60" ry="70" fill="#9B6B4C"/>
        <ellipse cx="0" cy="-52" rx="40" ry="44" fill="#EBD4B0"/>
        <path d="M-18 -62 l6 6 l6 -6 M6 -62 l6 6 l6 -6 M-6 -42 l6 6 l6 -6" stroke="#B88E6A" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"/>
        <g class="wing-l"><path d="M-48 -110 C-72 -98 -80 -66 -72 -40 C-68 -30 -56 -32 -52 -42 C-46 -62 -42 -92 -48 -110Z" fill="#7F543A"/></g>
        <g class="wing-r"><path d="M48 -110 C72 -98 80 -66 72 -40 C68 -30 56 -32 52 -42 C46 -62 42 -92 48 -110Z" fill="#7F543A"/></g>
        <g class="head">
          <path d="M-50 -122 C-54 -150 -46 -168 -36 -166 C-26 -162 -18 -146 -16 -130Z" fill="#9B6B4C" stroke="#9B6B4C" stroke-width="4" stroke-linejoin="round"/>
          <path d="M50 -122 C54 -150 46 -168 36 -166 C26 -162 18 -146 16 -130Z" fill="#9B6B4C" stroke="#9B6B4C" stroke-width="4" stroke-linejoin="round"/>
          <ellipse cx="0" cy="-112" rx="58" ry="40" fill="#9B6B4C"/>
          <circle cx="-25" cy="-110" r="30" fill="#E1B062"/><circle cx="25" cy="-110" r="30" fill="#E1B062"/>
          <circle cx="-25" cy="-110" r="26" fill="#F6EAD7"/><circle cx="25" cy="-110" r="26" fill="#F6EAD7"/>
          ${eyes([[-25, -110], [25, -110]], 12)}${worried([[-25, -142, 1], [25, -142, -1]])}
          <path d="M-9 -95 Q0 -99 9 -95 Q5 -79 0 -75 Q-5 -79 -9 -95Z" fill="#F2A541"/>
          ${cheek(-46, -86)}${cheek(46, -86)}
        </g>
      </g>` },
    bo: { scale: 0.82, moves: ['hop2'], draw: () => `
      <g class="fbody">
        <circle cx="46" cy="-34" r="15" fill="#fff"/>
        <ellipse cx="-24" cy="-8" rx="21" ry="9" fill="#DDD2C4"/><ellipse cx="24" cy="-8" rx="21" ry="9" fill="#DDD2C4"/>
        <ellipse cx="0" cy="-48" rx="48" ry="44" fill="#F7F3EC"/>
        <ellipse cx="0" cy="-40" rx="28" ry="26" fill="#fff"/>
        <g class="head">
          <g class="ear-l"><path d="M-32 -110 C-46 -140 -42 -178 -28 -184 C-14 -188 -9 -148 -10 -110Z" fill="#F7F3EC"/><path d="M-28 -114 C-36 -138 -34 -166 -27 -172 C-19 -174 -16 -146 -17 -114Z" fill="#F9B8C6"/></g>
          <g class="ear-r"><path d="M32 -110 C46 -140 42 -178 28 -184 C14 -188 9 -148 10 -110Z" fill="#F7F3EC"/><path d="M28 -114 C36 -138 34 -166 27 -172 C19 -174 16 -146 17 -114Z" fill="#F9B8C6"/></g>
          <circle cx="0" cy="-100" r="38" fill="#F7F3EC"/>
          <ellipse cx="0" cy="-88" rx="22" ry="15" fill="#fff"/>
          ${eyes([[-14, -104], [14, -104]], 6.5)}${worried([[-14, -118, 1], [14, -118, -1]])}
          <path d="M-6 -92 Q0 -88 6 -92 Q0 -83 -6 -92Z" fill="#F48FB1"/>
          <g class="smile"><path d="M0 -87 Q-5 -81 -9 -83 M0 -87 Q5 -81 9 -83" stroke="#8A6F6F" stroke-width="2.5" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M0 -87 Q-5 -89 -9 -81 M0 -87 Q5 -89 9 -81" stroke="#8A6F6F" stroke-width="2.5" fill="none" stroke-linecap="round"/></g>
          <path d="M-20 -90 L-40 -94 M-20 -86 L-40 -84 M20 -90 L40 -94 M20 -86 L40 -84" stroke="#C9BFB5" stroke-width="2" stroke-linecap="round"/>
          ${cheek(-26, -92, 7, 5)}${cheek(26, -92, 7, 5)}
        </g>
      </g>` },
    hazel: { scale: 0.8, faces: 'left', pv: '-104 -140 210 152', moves: ['roll'], draw: () => `
      <g class="fbody">
        <ellipse cx="-30" cy="-6" rx="13" ry="7" fill="#C99B74"/><ellipse cx="24" cy="-6" rx="13" ry="7" fill="#C99B74"/>
        <path d="${spikes(14, -40, 62, 52, 180, 362, 11, 1.26)}" fill="#6E4529" stroke="#6E4529" stroke-width="5" stroke-linejoin="round"/>
        <ellipse cx="14" cy="-38" rx="62" ry="42" fill="#8B5E3C"/>
        <path d="${spikes(18, -46, 52, 38, 205, 350, 8, 1.2)}" fill="#8B5E3C" stroke="#8B5E3C" stroke-width="5" stroke-linejoin="round"/>
        <g class="head">
          <path d="M-26 -72 C-58 -74 -82 -58 -90 -44 C-92 -34 -80 -28 -66 -26 C-48 -24 -26 -26 -18 -36Z" fill="#F3D9B1"/>
          <circle cx="-88" cy="-44" r="7" fill="${INK}"/>
          <circle cx="-26" cy="-70" r="8" fill="#C99B74"/>
          ${eyes([[-50, -56]], 6)}${worried([[-50, -68, -1]])}${cheek(-40, -40, 7, 5)}
        </g>
      </g>` },
    luna: { scale: 0.86, moves: ['howl', 'wag'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M26 -22 C64 -14 94 -42 88 -92 C86 -104 72 -102 68 -90 C62 -66 54 -48 26 -46Z" fill="#7F93A9"/><path d="M66 -92 C68 -108 88 -106 89 -92 C86 -84 74 -80 66 -92Z" fill="#EEF2F6"/></g>
        <ellipse cx="-36" cy="-18" rx="22" ry="18" fill="#8FA3B8"/><ellipse cx="36" cy="-18" rx="22" ry="18" fill="#8FA3B8"/>
        <path d="M-40 -10 C-48 -60 -34 -96 0 -98 C34 -96 48 -60 40 -10Z" fill="#8FA3B8"/>
        <path d="M-20 -86 C-26 -60 -22 -34 0 -24 C22 -34 26 -60 20 -86 C10 -78 -10 -78 -20 -86Z" fill="#EEF2F6"/>
        <ellipse cx="-16" cy="-8" rx="13" ry="9" fill="#EEF2F6"/><ellipse cx="16" cy="-8" rx="13" ry="9" fill="#EEF2F6"/>
        <g class="head">
          <path d="M-44 -116 C-48 -148 -42 -170 -34 -170 C-24 -166 -12 -150 -8 -134Z" fill="#7F93A9" stroke="#7F93A9" stroke-width="4" stroke-linejoin="round"/><path d="M-38 -126 C-40 -146 -36 -158 -33 -159 C-27 -156 -20 -146 -17 -138Z" fill="#F4B9C6"/>
          <path d="M44 -116 C48 -148 42 -170 34 -170 C24 -166 12 -150 8 -134Z" fill="#7F93A9" stroke="#7F93A9" stroke-width="4" stroke-linejoin="round"/><path d="M38 -126 C40 -146 36 -158 33 -159 C27 -156 20 -146 17 -138Z" fill="#F4B9C6"/>
          <ellipse cx="0" cy="-118" rx="42" ry="38" fill="#8FA3B8"/>
          <path d="M-30 -112 C-30 -96 -16 -84 0 -84 C16 -84 30 -96 30 -112 C20 -104 10 -108 0 -116 C-10 -108 -20 -104 -30 -112Z" fill="#EEF2F6"/>
          ${eyes([[-16, -124], [16, -124]], 7)}${worried([[-16, -138, 1], [16, -138, -1]])}
          <ellipse cx="0" cy="-104" rx="8" ry="6" fill="${INK}"/>
          <g class="smile"><path d="M0 -98 Q-6 -91 -11 -94 M0 -98 Q6 -91 11 -94" stroke="${INK}" stroke-width="2.5" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M0 -98 Q-6 -101 -11 -92 M0 -98 Q6 -101 11 -92" stroke="${INK}" stroke-width="2.5" fill="none" stroke-linecap="round"/></g>
          ${cheek(-28, -104, 7, 5)}${cheek(28, -104, 7, 5)}
        </g>
      </g>` },
    matt: { scale: 0.86, moves: ['jump'], draw: () => elf(`
        <rect x="-24" y="-48" width="18" height="40" rx="8" fill="url(#ks-hound)"/><rect x="6" y="-48" width="18" height="40" rx="8" fill="url(#ks-hound)"/>
        <g class="arm-l"><rect x="-54" y="-98" width="20" height="46" rx="10" fill="url(#ks-hound)" transform="rotate(14 -44 -76)"/><circle cx="-50" cy="-54" r="10" fill="#fff"/></g>
        <g class="arm-r"><rect x="34" y="-98" width="20" height="46" rx="10" fill="url(#ks-hound)" transform="rotate(-14 44 -76)"/><circle cx="50" cy="-54" r="10" fill="#fff"/></g>
        <rect x="-34" y="-102" width="68" height="64" rx="24" fill="url(#ks-hound)"/>
        <path d="M-26 -102 Q-13 -90 0 -102 Q13 -90 26 -102 Q0 -110 -26 -102Z" fill="#fff"/>
        <rect x="-25" y="-82" width="19" height="17" rx="3" fill="#FFD54A"/><rect x="-17" y="-82" width="3.5" height="17" fill="#C1121F"/><rect x="-25" y="-75" width="19" height="3.5" fill="#C1121F"/>`,
        `<path d="M-26 -136 Q0 -150 26 -136 L26 -130 Q0 -140 -26 -130Z" fill="#7A4B2A"/>`) },
    misha: { scale: 0.86, moves: ['jump'], draw: () => elf(`
        <rect x="-22" y="-44" width="16" height="36" rx="7" fill="#F4F4F4"/><rect x="6" y="-44" width="16" height="36" rx="7" fill="#F4F4F4"/>
        <path d="M-46 -42 Q-38 -30 -30 -40 Q-22 -30 -14 -40 Q-6 -30 2 -40 Q10 -30 18 -40 Q26 -30 34 -40 Q42 -30 47 -44 L-47 -46Z" fill="#fff"/>
        <path d="M-30 -74 L30 -74 L46 -42 L-46 -42Z" fill="url(#ks-plaid)"/>
        <g class="arm-l"><rect x="-50" y="-100" width="18" height="42" rx="9" fill="#D7263D" transform="rotate(14 -41 -79)"/><circle cx="-47" cy="-60" r="9" fill="#fff"/></g>
        <g class="arm-r"><rect x="32" y="-100" width="18" height="42" rx="9" fill="#D7263D" transform="rotate(-14 41 -79)"/><circle cx="47" cy="-60" r="9" fill="#fff"/></g>
        <rect x="-29" y="-104" width="58" height="38" rx="16" fill="#D7263D"/>
        <path d="M-22 -104 Q-11 -92 0 -102 Q11 -92 22 -104 Q0 -112 -22 -104Z" fill="#fff"/>`,
        `<path d="M-28 -136 Q-31 -118 -27 -104 L-20 -106 Q-23 -120 -19 -136Z M28 -136 Q31 -118 27 -104 L20 -106 Q23 -120 19 -136Z M-20 -137 Q-10 -129 0 -135 Q10 -129 20 -137Z" fill="#7A4B2A"/>
         <ellipse cx="-31" cy="-102" rx="6" ry="13" fill="#7A4B2A"/><ellipse cx="31" cy="-102" rx="6" ry="13" fill="#7A4B2A"/>
         <circle cx="-31" cy="-90" r="4" fill="#D7263D"/><circle cx="31" cy="-90" r="4" fill="#D7263D"/>`, true) },
    // Task 2403: the friends for the new settings. Not in kit/kit.json yet (row #1968).
    otto: { scale: 0.82, moves: ['wiggle', 'roll'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M18 -36 C42 -26 60 -18 76 -30 C90 -40 102 -26 92 -14 C76 4 40 2 14 -6Z" fill="#7E4A2C"/></g>
        <path d="M-42 -54 C-42 -108 42 -108 42 -54 C44 -20 28 -8 0 -8 C-28 -8 -44 -20 -42 -54Z" fill="#A8653F"/>
        <ellipse cx="-2" cy="-46" rx="27" ry="33" fill="#F6E3C5"/>
        <ellipse cx="-24" cy="-8" rx="22" ry="10" fill="#7E4A2C"/><ellipse cx="22" cy="-8" rx="22" ry="10" fill="#7E4A2C"/>
        <path d="M-37 -76 C-52 -62 -46 -42 -26 -44 C-16 -46 -16 -58 -26 -60 C-32 -62 -32 -70 -28 -78Z" fill="#7E4A2C"/>
        <path d="M37 -76 C52 -62 46 -42 26 -44 C16 -46 16 -58 26 -60 C32 -62 32 -70 28 -78Z" fill="#7E4A2C"/>
        <g class="head">
          <circle cx="-42" cy="-152" r="14" fill="#A8653F"/><circle cx="38" cy="-152" r="14" fill="#A8653F"/>
          <circle cx="-42" cy="-153" r="7" fill="#7E4A2C"/><circle cx="38" cy="-153" r="7" fill="#7E4A2C"/>
          <path d="M-56 -124 C-56 -160 -30 -174 -2 -174 C26 -174 52 -160 52 -124 C52 -96 26 -82 -2 -82 C-30 -82 -56 -96 -56 -124Z" fill="#A8653F"/>
          <path d="M-44 -108 C-44 -126 -20 -130 -2 -120 C16 -130 40 -126 40 -108 C40 -92 20 -85 -2 -85 C-24 -85 -44 -92 -44 -108Z" fill="#F6E3C5"/>
          ${eyes([[-24, -136], [20, -136]], 10)}${worried([[-24, -152, 1], [20, -152, -1]])}
          <ellipse cx="-2" cy="-118" rx="10" ry="7" fill="${INK}"/><circle cx="1" cy="-121" r="2.2" fill="#fff" opacity=".8"/>
          <g class="smile"><path d="M-18 -103 Q-10 -95 -2 -104 Q6 -95 14 -103" stroke="${INK}" stroke-width="3.8" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-12 -96 Q-2 -107 8 -96" stroke="${INK}" stroke-width="3.8" fill="none" stroke-linecap="round"/></g>
          ${cheek(-42, -116)}${cheek(38, -116)}
        </g>
      </g>` },
    skip: { scale: 0.8, pv: '-100 -156 200 168', moves: ['wiggle', 'hop'], draw: () => `
      <g class="fbody">
        <path d="M-48 -30 Q-72 -28 -76 -8 M-38 -20 Q-54 -18 -56 -5 M48 -30 Q72 -28 76 -8 M38 -20 Q54 -18 56 -5" stroke="#D8683A" stroke-width="11" fill="none" stroke-linecap="round"/>
        <ellipse cx="0" cy="-42" rx="58" ry="34" fill="#F2894E"/>
        <ellipse cx="0" cy="-26" rx="36" ry="16" fill="#FFC79A"/>
        <g class="claw-l"><path d="M-46 -50 Q-66 -56 -70 -78" stroke="#D8683A" stroke-width="14" fill="none" stroke-linecap="round"/><path d="M-72 -70 C-94 -72 -100 -98 -88 -114 C-84 -119 -78 -118 -77 -112 L-74 -100 L-64 -112 C-59 -117 -53 -114 -52 -108 C-48 -88 -54 -72 -72 -70Z" fill="#F2894E"/><ellipse cx="-72" cy="-84" rx="10" ry="8" fill="#FFC79A"/></g>
        <g class="claw-r"><path d="M46 -50 Q66 -56 70 -78" stroke="#D8683A" stroke-width="14" fill="none" stroke-linecap="round"/><path d="M72 -70 C94 -72 100 -98 88 -114 C84 -119 78 -118 77 -112 L74 -100 L64 -112 C59 -117 53 -114 52 -108 C48 -88 54 -72 72 -70Z" fill="#F2894E"/><ellipse cx="72" cy="-84" rx="10" ry="8" fill="#FFC79A"/></g>
        <g class="head">
          <rect x="-30" y="-122" width="18" height="44" rx="9" fill="#F2894E"/><rect x="12" y="-122" width="18" height="44" rx="9" fill="#F2894E"/>
          <path d="M-46 -68 C-46 -98 -24 -104 0 -104 C24 -104 46 -98 46 -68 C46 -50 26 -44 0 -44 C-26 -44 -46 -50 -46 -68Z" fill="#F2894E"/>
          <circle cx="-22" cy="-122" r="19" fill="#F2894E"/><circle cx="22" cy="-122" r="19" fill="#F2894E"/>
          <circle cx="-21" cy="-122" r="14" fill="#fff"/><circle cx="21" cy="-122" r="14" fill="#fff"/>
          ${eyes([[-20, -121], [22, -121]], 9)}${worried([[-22, -134, 1], [22, -134, -1]])}
          <g class="smile"><path d="M-17 -74 Q0 -59 17 -74" stroke="${INK}" stroke-width="4" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-11 -64 Q0 -74 11 -64" stroke="${INK}" stroke-width="4" fill="none" stroke-linecap="round"/></g>
          ${cheek(-30, -72)}${cheek(30, -72)}
        </g>
      </g>` },
    finn: { scale: 0.82, moves: ['roll', 'flap'], draw: () => `
      <g class="fbody">
        <path d="M30 -20 C46 -22 60 -34 72 -32 C84 -28 80 -18 72 -16 C86 -14 88 -2 74 -1 C56 2 40 0 26 -6Z" fill="#517F9F"/>
        <path d="M-52 -34 C-52 -76 -38 -112 0 -112 C38 -112 52 -76 52 -34 C54 -10 32 -2 0 -2 C-32 -2 -54 -10 -52 -34Z" fill="#6F9DBE"/>
        <ellipse cx="0" cy="-40" rx="31" ry="34" fill="#D6E8F2"/>
        <g class="flipper-l"><path d="M-36 -72 C-56 -66 -74 -42 -80 -18 C-82 -6 -68 -2 -60 -10 C-46 -24 -34 -44 -28 -62 C-26 -70 -30 -74 -36 -72Z" fill="#517F9F"/></g>
        <g class="flipper-r"><path d="M36 -72 C56 -66 74 -42 80 -18 C82 -6 68 -2 60 -10 C46 -24 34 -44 28 -62 C26 -70 30 -74 36 -72Z" fill="#517F9F"/></g>
        <g class="head">
          <ellipse cx="0" cy="-124" rx="52" ry="46" fill="#6F9DBE"/>
          <ellipse cx="-14" cy="-105" rx="21" ry="16" fill="#D6E8F2"/><ellipse cx="14" cy="-105" rx="21" ry="16" fill="#D6E8F2"/>
          ${eyes([[-22, -133], [22, -133]], 10.5)}${worried([[-22, -151, 1], [22, -151, -1]])}
          <ellipse cx="0" cy="-116" rx="9" ry="6.5" fill="${INK}"/><circle cx="3" cy="-118.5" r="2" fill="#fff" opacity=".8"/>
          <g class="smile"><path d="M0 -110 Q-6 -100 -13 -104 M0 -110 Q6 -100 13 -104" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M0 -110 L0 -106 M-9 -97 Q0 -107 9 -97" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/></g>
          <path d="M-25 -108 L-46 -112 M-25 -101 L-45 -98 M25 -108 L46 -112 M25 -101 L45 -98" stroke="#517F9F" stroke-width="2.4" fill="none" stroke-linecap="round"/>
          ${cheek(-37, -117)}${cheek(37, -117)}
        </g>
      </g>` },
    pebble: { scale: 0.78, moves: ['hop', 'wiggle'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M20 -16 C50 -4 80 -12 80 -40 C80 -58 62 -62 64 -78" stroke="#D99AA0" stroke-width="9" fill="none" stroke-linecap="round"/></g>
        <ellipse cx="-22" cy="-6" rx="17" ry="7" fill="#F4B9C6"/><ellipse cx="22" cy="-6" rx="17" ry="7" fill="#F4B9C6"/>
        <path d="M-38 -34 C-38 -72 -24 -90 0 -90 C24 -90 38 -72 38 -34 C40 -12 22 -6 0 -6 C-22 -6 -40 -12 -38 -34Z" fill="#A8978A"/>
        <ellipse cx="0" cy="-36" rx="24" ry="27" fill="#EDE2D6"/>
        <ellipse cx="-27" cy="-58" rx="8" ry="12" fill="#857466" transform="rotate(30 -27 -58)"/><ellipse cx="27" cy="-58" rx="8" ry="12" fill="#857466" transform="rotate(-30 27 -58)"/>
        <g class="head">
          <circle cx="-42" cy="-137" r="29" fill="#A8978A"/><circle cx="42" cy="-137" r="29" fill="#A8978A"/>
          <circle cx="-43" cy="-139" r="18" fill="#F4B9C6"/><circle cx="43" cy="-139" r="18" fill="#F4B9C6"/>
          <path d="M-46 -104 C-46 -136 -24 -148 0 -148 C24 -148 46 -136 46 -104 C46 -84 22 -70 0 -70 C-22 -70 -46 -84 -46 -104Z" fill="#A8978A"/>
          <ellipse cx="0" cy="-90" rx="23" ry="17" fill="#EDE2D6"/>
          ${eyes([[-19, -112], [19, -112]], 9.5)}${worried([[-19, -129, 1], [19, -129, -1]])}
          <ellipse cx="0" cy="-99" rx="7" ry="5" fill="#E0788C"/>
          <g class="smile"><path d="M0 -94 Q-5 -84 -11 -88 M0 -94 Q5 -84 11 -88" stroke="${INK}" stroke-width="2.6" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-8 -81 Q0 -90 8 -81" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g>
          <path d="M-20 -94 L-44 -99 M-20 -88 L-43 -85 M20 -94 L44 -99 M20 -88 L43 -85" stroke="#857466" stroke-width="2.2" fill="none" stroke-linecap="round"/>
          ${cheek(-31, -96, 8, 5.5)}${cheek(31, -96, 8, 5.5)}
        </g>
      </g>` },
    // Task 2404: friends for the orchard and the meadow. Not in kit/kit.json yet (row #1968).
    // Dot's two wing covers are wing-l and wing-r, so 'flap' opens them.
    dot: { scale: 0.76, moves: ['flap', 'hop'], draw: () => `
      <g class="fbody">
        <ellipse cx="-19" cy="-7" rx="16" ry="8" fill="#8E2F45"/><ellipse cx="19" cy="-7" rx="16" ry="8" fill="#8E2F45"/>
        <g class="wing-l"><path d="M-8 -96 C-52 -98 -80 -70 -76 -42 C-72 -16 -46 -6 -10 -12Z" fill="#DD3F4B"/><circle cx="-57" cy="-60" r="9" fill="#3b2f2f"/><circle cx="-54" cy="-30" r="7.5" fill="#3b2f2f"/></g>
        <g class="wing-r"><path d="M8 -96 C52 -98 80 -70 76 -42 C72 -16 46 -6 10 -12Z" fill="#DD3F4B"/><circle cx="57" cy="-60" r="9" fill="#3b2f2f"/><circle cx="54" cy="-30" r="7.5" fill="#3b2f2f"/></g>
        <ellipse cx="0" cy="-48" rx="41" ry="43" fill="#F9B8C6"/>
        <ellipse cx="0" cy="-42" rx="27" ry="29" fill="#FFD6DF"/>
        <ellipse cx="-35" cy="-55" rx="8" ry="13" fill="#8E2F45" transform="rotate(28 -35 -55)"/><ellipse cx="35" cy="-55" rx="8" ry="13" fill="#8E2F45" transform="rotate(-28 35 -55)"/>
        <g class="head">
          <path d="M-20 -160 Q-24 -180 -42 -182 M20 -160 Q24 -180 42 -182" stroke="#8E2F45" stroke-width="6" fill="none" stroke-linecap="round"/>
          <circle cx="-43" cy="-182" r="9" fill="#8E2F45"/><circle cx="43" cy="-182" r="9" fill="#8E2F45"/>
          <circle cx="0" cy="-122" r="49" fill="#8E2F45"/>
          <ellipse cx="0" cy="-114" rx="41" ry="36" fill="#FFE3DA"/>
          ${eyes([[-17, -121], [17, -121]], 9.5)}${worried([[-17, -138, 1], [17, -138, -1]])}
          <g class="smile"><path d="M-10 -100 Q0 -90 10 -100" stroke="${INK}" stroke-width="3.6" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-9 -93 Q0 -103 9 -93" stroke="${INK}" stroke-width="3.6" fill="none" stroke-linecap="round"/></g>
          ${cheek(-28, -103, 8, 5.5)}${cheek(28, -103, 8, 5.5)}
        </g>
      </g>` },
    nell: { scale: 0.76, moves: ['flap', 'hop'], draw: () => `
      <g class="fbody">
        <path d="M24 -50 C44 -66 58 -96 76 -102 C86 -106 96 -96 92 -86 C80 -68 66 -44 34 -30Z" fill="#5A3D30"/>
        <path d="M-16 -18 V-8 M16 -18 V-8" stroke="#C9773A" stroke-width="7" fill="none" stroke-linecap="round"/>
        <ellipse cx="-19" cy="-6" rx="15" ry="6.5" fill="#C9773A"/><ellipse cx="19" cy="-6" rx="15" ry="6.5" fill="#C9773A"/>
        <path d="M-48 -52 C-48 -98 48 -98 48 -52 C50 -24 30 -12 0 -12 C-30 -12 -50 -24 -48 -52Z" fill="#8C6650"/>
        <ellipse cx="0" cy="-55" rx="37" ry="36" fill="#E4572E"/>
        <ellipse cx="0" cy="-35" rx="28" ry="22" fill="#FBEBD3"/>
        <g class="wing-l"><path d="M-36 -80 C-62 -72 -74 -44 -68 -26 C-62 -16 -50 -22 -44 -34 C-36 -50 -30 -68 -36 -80Z" fill="#6F4E3D"/></g>
        <g class="wing-r"><path d="M36 -80 C62 -72 74 -44 68 -26 C62 -16 50 -22 44 -34 C36 -50 30 -68 36 -80Z" fill="#6F4E3D"/></g>
        <g class="head">
          <path d="M-10 -162 C-16 -182 2 -188 4 -172 C10 -184 24 -174 12 -160Z" fill="#6F4E3D"/>
          <circle cx="0" cy="-119" r="48" fill="#8C6650"/>
          <path d="M-41 -116 C-42 -144 -16 -150 0 -137 C16 -150 42 -144 41 -116 C40 -90 22 -76 0 -76 C-22 -76 -40 -90 -41 -116Z" fill="#E4572E"/>
          ${eyes([[-18, -119], [18, -119]], 10)}${worried([[-18, -136, 1], [18, -136, -1]])}
          <path d="M-10 -105 Q0 -110 10 -105 Q7 -93 0 -91 Q-7 -93 -10 -105Z" fill="#F7B733" stroke="#F7B733" stroke-width="4" stroke-linejoin="round"/>
          ${cheek(-29, -99, 8, 5.5)}${cheek(29, -99, 8, 5.5)}
        </g>
      </g>` },
    maple: { scale: 0.78, moves: ['wag', 'hop'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M4 -14 C44 -2 92 -18 96 -66 C100 -92 88 -104 92 -126 C96 -156 70 -174 48 -164 C26 -154 26 -126 46 -122 C58 -120 66 -130 60 -138 C72 -134 70 -114 60 -100 C46 -80 50 -52 12 -46Z" fill="#B9503A"/><path d="M34 -24 C66 -24 82 -48 78 -76 C74 -98 82 -114 80 -132 C78 -148 64 -156 52 -152" stroke="#E08A62" stroke-width="10" fill="none" stroke-linecap="round"/></g>
        <ellipse cx="-30" cy="-7" rx="19" ry="8" fill="#8C3527"/><ellipse cx="14" cy="-7" rx="19" ry="8" fill="#8C3527"/>
        <path d="M-44 -40 C-44 -78 -30 -96 -8 -96 C14 -96 28 -78 28 -40 C30 -14 14 -6 -8 -6 C-30 -6 -46 -14 -44 -40Z" fill="#B9503A"/>
        <ellipse cx="-8" cy="-40" rx="24" ry="29" fill="#F6DDBC"/>
        <ellipse cx="-33" cy="-58" rx="8" ry="13" fill="#8C3527" transform="rotate(30 -33 -58)"/><ellipse cx="17" cy="-58" rx="8" ry="13" fill="#8C3527" transform="rotate(-30 17 -58)"/>
        <g class="head">
          <path d="M-50 -130 C-58 -160 -52 -178 -40 -176 C-26 -172 -18 -158 -18 -146Z M34 -130 C42 -160 36 -178 24 -176 C10 -172 2 -158 2 -146Z" fill="#B9503A" stroke="#B9503A" stroke-width="5" stroke-linejoin="round"/>
          <path d="M-42 -144 C-46 -158 -44 -168 -39 -167 C-32 -164 -27 -156 -27 -150Z M26 -144 C30 -158 28 -168 23 -167 C16 -164 11 -156 11 -150Z" fill="#F4B9C6"/>
          <path d="M-55 -112 C-55 -142 -33 -158 -8 -158 C17 -158 39 -142 39 -112 C41 -90 19 -78 -8 -78 C-35 -78 -57 -90 -55 -112Z" fill="#B9503A"/>
          <ellipse cx="-8" cy="-101" rx="27" ry="18" fill="#F6DDBC"/>
          ${eyes([[-27, -122], [11, -122]], 9.5)}${worried([[-27, -139, 1], [11, -139, -1]])}
          <ellipse cx="-8" cy="-108" rx="7" ry="5" fill="${INK}"/>
          <g class="smile"><path d="M-8 -103 Q-13 -93 -19 -97 M-8 -103 Q-3 -93 3 -97" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-16 -90 Q-8 -99 0 -90" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g>
          ${cheek(-41, -105, 8, 5.5)}${cheek(25, -105, 8, 5.5)}
        </g>
      </g>` },
    clover: { scale: 0.8, moves: ['hop2', 'wiggle'], draw: () => `
      <g class="fbody">
        <circle cx="50" cy="-34" r="13" fill="#F1E2C0"/>
        <rect x="-30" y="-28" width="20" height="27" rx="9" fill="#B98F6E"/><rect x="10" y="-28" width="20" height="27" rx="9" fill="#B98F6E"/>
        <g fill="#F1E2C0"><circle cx="-28" cy="-66" r="23"/><circle cx="0" cy="-74" r="26"/><circle cx="28" cy="-66" r="23"/><circle cx="-36" cy="-42" r="22"/><circle cx="36" cy="-42" r="22"/><circle cx="-18" cy="-32" r="20"/><circle cx="18" cy="-32" r="20"/><circle cx="0" cy="-50" r="34"/></g>
        <g class="head">
          <g class="ear-l"><path d="M-30 -126 C-48 -146 -70 -144 -74 -132 C-72 -116 -50 -108 -32 -110Z" fill="#D9AE8C"/><path d="M-40 -125 C-52 -136 -63 -135 -65 -130 C-62 -121 -50 -117 -40 -117Z" fill="#F4B9C6"/></g>
          <g class="ear-r"><path d="M30 -126 C48 -146 70 -144 74 -132 C72 -116 50 -108 32 -110Z" fill="#D9AE8C"/><path d="M40 -125 C52 -136 63 -135 65 -130 C62 -121 50 -117 40 -117Z" fill="#F4B9C6"/></g>
          <ellipse cx="0" cy="-110" rx="40" ry="38" fill="#F8D7C4"/>
          <g fill="#F7ECD2"><circle cx="-24" cy="-141" r="16"/><circle cx="0" cy="-149" r="20"/><circle cx="24" cy="-141" r="16"/></g>
          ${eyes([[-16, -112], [16, -112]], 9)}${worried([[-16, -127, 1], [16, -127, -1]])}
          <path d="M-8 -98 Q0 -102 8 -98 Q5 -90 0 -89 Q-5 -90 -8 -98Z" fill="#E8708E"/>
          <g class="smile"><path d="M0 -89 Q-5 -80 -11 -84 M0 -89 Q5 -80 11 -84" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-8 -78 Q0 -87 8 -78" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g>
          ${cheek(-28, -97, 8, 5.5)}${cheek(28, -97, 8, 5.5)}
        </g>
      </g>` },
    // Task 2405: the friends of the last part. Not in kit/kit.json yet (row #1968).
    // Ember is told apart from Maple by the wide triangle ears, pointed cream muzzle and low straight brush tail.
    ember: { scale: 0.8, moves: ['wag', 'hop'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M20 -36 C44 -46 72 -44 90 -30 C100 -20 96 -8 82 -5 C60 0 38 0 20 -6Z" fill="#F8A23A"/><path d="M74 -39 C81 -36 86 -33 90 -30 C100 -20 96 -8 82 -5 L74 -4 L80 -12 L71 -17 L79 -25 L70 -30Z" fill="#FFF0D6"/></g>
        <path d="M-36 -36 C-36 -70 -24 -92 0 -92 C24 -92 36 -70 36 -36 C38 -14 22 -6 0 -6 C-22 -6 -38 -14 -36 -36Z" fill="#F8A23A"/>
        <path d="M-20 -80 C-30 -52 -22 -28 0 -18 C22 -28 30 -52 20 -80Z" fill="#FFF0D6"/>
        <ellipse cx="-19" cy="-7" rx="16" ry="8" fill="#B85A2A"/><ellipse cx="19" cy="-7" rx="16" ry="8" fill="#B85A2A"/>
        <g class="head">
          <path d="M-57 -132 L-62 -184 Q-62 -190 -56 -187 L-10 -158Z M57 -132 L62 -184 Q62 -190 56 -187 L10 -158Z" fill="#F8A23A" stroke="#F8A23A" stroke-width="6" stroke-linejoin="round"/>
          <path d="M-49 -146 L-53 -173 L-27 -157Z M49 -146 L53 -173 L27 -157Z" fill="#FFF0D6" stroke="#FFF0D6" stroke-width="4" stroke-linejoin="round"/>
          <path d="M-60 -122 C-58 -150 -32 -164 0 -164 C32 -164 58 -150 60 -122 C50 -100 26 -86 10 -80 Q0 -76 -10 -80 C-26 -86 -50 -100 -60 -122Z" fill="#F8A23A"/>
          <path d="M-58 -118 C-38 -120 -18 -116 0 -126 C18 -116 38 -120 58 -118 C46 -100 26 -87 10 -80 Q0 -76 -10 -80 C-26 -87 -46 -100 -58 -118Z" fill="#FFF0D6"/>
          ${eyes([[-22, -135], [22, -135]], 9.5)}${worried([[-22, -152, 1], [22, -152, -1]])}
          <ellipse cx="0" cy="-106" rx="8" ry="6" fill="${INK}"/>
          <g class="smile"><path d="M0 -101 Q-5 -92 -12 -96 M0 -101 Q5 -92 12 -96" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-8 -88 Q0 -97 8 -88" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/></g>
          ${cheek(-37, -110, 8, 5.5)}${cheek(37, -110, 8, 5.5)}
        </g>
      </g>` },
    // Gus looks to the right: the foot lies along the ground, the spiral shell rides behind the head.
    gus: { scale: 0.8, faces: 'right', pv: '-100 -168 200 180', moves: ['bob', 'wiggle'], draw: () => `
      <g class="fbody">
        <path d="M-88 -6 C-78 -22 -50 -30 -10 -32 C20 -38 16 -62 32 -68 L66 -60 C68 -36 80 -20 80 -10 C80 -2 72 0 60 0 L-78 0 C-90 0 -92 -2 -88 -6Z" fill="#F4CDA0"/>
        <path d="M-70 -6 H62" stroke="#DDA876" stroke-width="5" fill="none" stroke-linecap="round"/>
        <circle cx="-27" cy="-70" r="55" fill="#9457B0"/>
        <path d="M-27 -70 C-17 -72 -14 -58 -26 -55 C-44 -52 -52 -74 -40 -87 C-24 -104 8 -94 9 -68 C10 -40 -20 -26 -46 -34 C-72 -44 -80 -78 -62 -102" stroke="#C794DC" stroke-width="10" fill="none" stroke-linecap="round"/>
        <g class="head">
          <path d="M24 -52 C22 -70 30 -86 46 -86 C62 -86 70 -70 70 -50 C70 -38 62 -34 48 -34 C34 -34 24 -40 24 -52Z" fill="#F4CDA0"/>
          <g class="feelers"><path d="M32 -110 Q26 -134 12 -144 M62 -110 Q68 -134 82 -144" stroke="#F4CDA0" stroke-width="9" fill="none" stroke-linecap="round"/><circle cx="12" cy="-145" r="10" fill="#9457B0"/><circle cx="82" cy="-145" r="10" fill="#9457B0"/></g>
          <ellipse cx="47" cy="-90" rx="39" ry="35" fill="#F4CDA0"/>
          ${eyes([[33, -96], [63, -96]], 8.5)}${worried([[33, -111, 1], [63, -111, -1]])}
          <g class="smile"><path d="M38 -76 Q48 -66 58 -76" stroke="${INK}" stroke-width="3.4" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M40 -69 Q48 -78 56 -69" stroke="${INK}" stroke-width="3.4" fill="none" stroke-linecap="round"/></g>
          ${cheek(21, -80, 8, 5.5)}${cheek(74, -80, 7, 5.5)}
        </g>
      </g>` },
    // Bramble differs from Otto by the dark cocoa fur, big round ears, wide square body and no tail.
    bramble: { scale: 0.84, moves: ['roll', 'wiggle'], draw: () => `
      <g class="fbody">
        <path d="M-54 -44 C-54 -82 -34 -96 0 -96 C34 -96 54 -82 54 -44 C56 -16 36 -6 0 -6 C-36 -6 -56 -16 -54 -44Z" fill="#7B4F43"/>
        <ellipse cx="0" cy="-42" rx="32" ry="31" fill="#E8C49A"/>
        <ellipse cx="-30" cy="-11" rx="23" ry="13" fill="#5A362F"/><ellipse cx="30" cy="-11" rx="23" ry="13" fill="#5A362F"/>
        <ellipse cx="-30" cy="-9" rx="11" ry="7" fill="#B5306B"/><ellipse cx="30" cy="-9" rx="11" ry="7" fill="#B5306B"/>
        <g transform="rotate(24 -46 -58)"><ellipse cx="-46" cy="-58" rx="13" ry="25" fill="#5A362F"/><ellipse cx="-46" cy="-43" rx="8" ry="8" fill="#B5306B"/></g>
        <g transform="rotate(-24 46 -58)"><ellipse cx="46" cy="-58" rx="13" ry="25" fill="#5A362F"/><ellipse cx="46" cy="-43" rx="8" ry="8" fill="#B5306B"/></g>
        <g class="head">
          <g class="ear-l"><circle cx="-44" cy="-160" r="23" fill="#7B4F43"/><circle cx="-44" cy="-161" r="12" fill="#E8C49A"/></g>
          <g class="ear-r"><circle cx="44" cy="-160" r="23" fill="#7B4F43"/><circle cx="44" cy="-161" r="12" fill="#E8C49A"/></g>
          <path d="M-62 -124 C-62 -158 -36 -172 0 -172 C36 -172 62 -158 62 -124 C62 -94 36 -80 0 -80 C-36 -80 -62 -94 -62 -124Z" fill="#7B4F43"/>
          <circle cx="-25" cy="-132" r="15" fill="#F6DFC0"/><circle cx="25" cy="-132" r="15" fill="#F6DFC0"/>
          <ellipse cx="0" cy="-104" rx="30" ry="22" fill="#E8C49A"/>
          ${eyes([[-24, -132], [24, -132]], 9)}${worried([[-25, -154, 1], [25, -154, -1]]).replaceAll(INK, '#F6DFC0')}
          <ellipse cx="0" cy="-114" rx="11" ry="8" fill="${INK}"/><circle cx="3" cy="-117" r="2.4" fill="#fff" opacity=".8"/>
          <g class="smile"><path d="M0 -106 Q-6 -95 -13 -99 M0 -106 Q6 -95 13 -99" stroke="${INK}" stroke-width="3.2" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-9 -90 Q0 -100 9 -90" stroke="${INK}" stroke-width="3.2" fill="none" stroke-linecap="round"/></g>
          ${cheek(-45, -108)}${cheek(45, -108)}
        </g>
      </g>` },
    // Willow: plain tan, no spots.
    willow: { scale: 0.82, moves: ['hop', 'wag'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M20 -54 C28 -74 44 -82 52 -76 C56 -66 46 -52 28 -42Z" fill="#CF9A62"/><path d="M30 -46 C40 -52 48 -62 51 -74 C57 -64 46 -50 30 -42Z" fill="#FBEBCB"/></g>
        <rect x="-24" y="-46" width="12" height="42" rx="6" fill="#CF9A62"/><rect x="12" y="-46" width="12" height="42" rx="6" fill="#CF9A62"/>
        <path d="M-25 -16 H-11 L-7 -3 Q-7 0 -10 0 H-17 L-18 -7 L-19 0 H-26 Q-29 0 -29 -3Z M11 -16 H25 L29 -3 Q29 0 26 0 H19 L18 -7 L17 0 H10 Q7 0 7 -3Z" fill="#6E4A32"/>
        <path d="M-32 -52 C-32 -70 -15 -72 -13 -100 L13 -100 C15 -72 32 -70 32 -52 C34 -36 20 -30 0 -30 C-20 -30 -34 -36 -32 -52Z" fill="#CF9A62"/>
        <ellipse cx="0" cy="-52" rx="19" ry="20" fill="#FBEBCB"/>
        <g class="head">
          <g class="ear-l"><path d="M-28 -148 C-42 -166 -66 -168 -82 -156 C-74 -138 -52 -128 -32 -132Z" fill="#CF9A62"/><path d="M-38 -146 C-48 -156 -62 -158 -71 -153 C-65 -143 -52 -138 -38 -139Z" fill="#FBEBCB"/></g>
          <g class="ear-r"><path d="M28 -148 C42 -166 66 -168 82 -156 C74 -138 52 -128 32 -132Z" fill="#CF9A62"/><path d="M38 -146 C48 -156 62 -158 71 -153 C65 -143 52 -138 38 -139Z" fill="#FBEBCB"/></g>
          <path d="M-8 -158 C-14 -174 -4 -182 2 -170 C6 -184 20 -180 12 -158Z" fill="#A9713F"/>
          <path d="M-40 -132 C-40 -154 -24 -164 0 -164 C24 -164 40 -154 40 -132 C40 -116 26 -108 22 -96 C22 -80 12 -73 0 -73 C-12 -73 -22 -80 -22 -96 C-26 -108 -40 -116 -40 -132Z" fill="#CF9A62"/>
          <path d="M-7 -163 C-8 -140 -6 -118 0 -108 C6 -118 8 -140 7 -163Z" fill="#B57F4C"/>
          <ellipse cx="0" cy="-92" rx="20" ry="19" fill="#FBEBCB"/>
          ${eyes([[-20, -128], [20, -128]], 10.5)}${worried([[-20, -147, 1], [20, -147, -1]])}
          <ellipse cx="0" cy="-101" rx="12" ry="8" fill="${INK}"/><circle cx="4" cy="-104" r="2.4" fill="#fff" opacity=".8"/>
          <g class="smile"><path d="M0 -95 Q-5 -86 -11 -90 M0 -95 Q5 -86 11 -90" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-8 -82 Q0 -91 8 -82" stroke="${INK}" stroke-width="2.8" fill="none" stroke-linecap="round"/></g>
          ${cheek(-27, -114, 6, 4.5)}${cheek(27, -114, 6, 4.5)}
        </g>
      </g>` },
  };

  function elf(bodyParts, hair, curlLeft) {
    const hat = curlLeft
      ? `<path d="M30 -140 C28 -168 4 -192 -26 -186 C-10 -178 -6 -164 -30 -140Z" fill="#D7263D"/><circle cx="-27" cy="-186" r="7" fill="#fff"/>`
      : `<path d="M-30 -140 C-28 -168 -4 -192 26 -186 C10 -178 6 -164 30 -140Z" fill="#D7263D"/><circle cx="27" cy="-186" r="7" fill="#fff"/>`;
    return `<g class="fbody">
        <path d="M-34 -10 C-36 -20 -12 -22 -8 -12 C-6 -4 -16 0 -28 0 C-38 0 -44 -6 -46 -12 C-48 -18 -42 -20 -38 -16Z" fill="#2E4A3B"/>
        <path d="M34 -10 C36 -20 12 -22 8 -12 C6 -4 16 0 28 0 C38 0 44 -6 46 -12 C48 -18 42 -20 38 -16Z" fill="#2E4A3B"/>
        ${bodyParts}
        <g class="head">
          <path d="M-26 -132 L-44 -140 L-26 -116Z" fill="#F6CFA8"/><path d="M26 -132 L44 -140 L26 -116Z" fill="#F6CFA8"/>
          <circle cx="0" cy="-126" r="28" fill="#F6CFA8"/>
          ${hair}
          ${eyes([[-10, -126], [10, -126]], 5)}${worried([[-10, -137, 1], [10, -137, -1]])}
          <circle cx="-17" cy="-116" r="5.5" fill="#F07A7A" opacity=".75"/><circle cx="17" cy="-116" r="5.5" fill="#F07A7A" opacity=".75"/>
          <g class="smile"><path d="M-7 -114 Q0 -107 7 -114" stroke="#7A2E2E" stroke-width="2.5" fill="none" stroke-linecap="round"/></g><g class="wmouth"><path d="M-6 -109 Q0 -115 6 -109" stroke="#7A2E2E" stroke-width="2.5" fill="none" stroke-linecap="round"/></g>
          ${hat}
          <rect x="-32" y="-148" width="64" height="13" rx="6.5" fill="#fff"/>
        </g>
      </g>`;
  }

  function friendSVG(id, portrait) {
    const vb = portrait && FRIENDS[id].pv ? FRIENDS[id].pv : '-100 -198 200 208';
    const body = FRIENDS[id].draw();
    const edged = body.replace('<g class="fbody">', '<g class="fbody">' + edgeOf(body, EDGE_W.friend));
    return `<svg class="fsvg" viewBox="${vb}" overflow="visible"><ellipse class="shadow" cx="0" cy="-1" rx="60" ry="9" fill="#2B1E10" opacity=".16"/>${edged}</svg>`;
  }

  // ---------- props: {w, h, vb, draw(color)}; origin bottom-centre
  const P = (w, h, draw, extra = {}) => Object.assign({ w, h, draw }, extra);
  const PROPS = {
    apple: P(40, 46, () => `<circle cx="0" cy="-20" r="18" fill="#E63946"/><circle cx="6" cy="-27" r="5" fill="#fff" opacity=".45"/><rect x="-1.5" y="-44" width="3" height="10" rx="1.5" fill="#6B4226"/><path d="M1 -38 C10 -46 18 -42 16 -36 C10 -34 4 -34 1 -38Z" fill="#4CAF50"/>`),
    stone: P(92, 34, () => `<ellipse cx="0" cy="-15" rx="42" ry="15" fill="#A3A6AB"/><ellipse cx="9" cy="-21" rx="22" ry="6" fill="#C9CCD0"/>`),
    'lily-pad': P(100, 30, () => `<path d="M0 -15 L36 -24 A44 14 0 1 1 22 -26Z" fill="#4CAF50"/><path d="M-30 -14 L0 -15 L28 -8 M0 -15 L-6 -4" stroke="#3E8E41" stroke-width="2.5" fill="none" stroke-linecap="round"/><ellipse cx="18" cy="-17" rx="13" ry="3" fill="#fff" opacity=".3"/>`),
    flower: P(54, 74, (c = PAINT.pink) => `<path d="M0 0 C-2 -20 2 -36 0 -50" stroke="#4CAF50" stroke-width="5" fill="none" stroke-linecap="round"/><path d="M0 -22 C10 -30 22 -28 22 -22 C14 -16 6 -18 0 -22Z" fill="#5DBB63"/>
      <g class="paint" fill="${c}"><circle cx="0" cy="-66" r="11"/><circle cx="12" cy="-57" r="11"/><circle cx="8" cy="-43" r="11"/><circle cx="-8" cy="-43" r="11"/><circle cx="-12" cy="-57" r="11"/></g><circle cx="0" cy="-54" r="8" fill="#FFD54A"/><ellipse cx="9" cy="-68" rx="4" ry="2.4" fill="#fff" opacity=".5" transform="rotate(-30 9 -68)"/>`, { paintable: true }),
    bush: P(184, 112, () => `<circle cx="-52" cy="-40" r="40" fill="#4FA65A"/><circle cx="52" cy="-40" r="40" fill="#4FA65A"/><circle cx="0" cy="-62" r="50" fill="#57B062"/><circle cx="22" cy="-78" r="22" fill="#6CC476"/><rect x="-86" y="-30" width="172" height="30" rx="15" fill="#4FA65A"/><circle cx="-40" cy="-58" r="5" fill="#E63946"/><circle cx="20" cy="-34" r="5" fill="#E63946"/><circle cx="58" cy="-62" r="5" fill="#E63946"/>`),
    log: P(196, 72, () => `<rect x="-92" y="-62" width="170" height="58" rx="26" fill="#9C6B3F"/><path d="M-70 -46 h60 M-40 -26 h70 M-80 -16 h30" stroke="#7E5230" stroke-width="5" stroke-linecap="round"/><ellipse cx="76" cy="-33" rx="18" ry="29" fill="#D9A066"/><ellipse cx="76" cy="-33" rx="11" ry="18" fill="#C48F55"/><ellipse cx="76" cy="-33" rx="5" ry="10" fill="#D9A066"/><path d="M-60 -56 h96" stroke="#B98550" stroke-width="5" stroke-linecap="round" opacity=".7"/><circle cx="-30" cy="-66" r="9" fill="#6CC476"/>`),
    'leaf-pile': P(184, 86, () => `<path d="M-90 0 C-84 -60 -30 -84 0 -82 C40 -80 86 -56 90 0Z" fill="#E9854D"/>` +
      [[-60, -30, '#F4A259', 20], [-30, -56, '#E76F51', -30], [8, -66, '#F6C453', 15], [40, -44, '#E76F51', 40], [64, -20, '#F6C453', -20], [-20, -22, '#F6C453', 60], [20, -20, '#F4A259', -50], [-50, -8, '#E76F51', 10], [50, -6, '#F4A259', 30]]
        .map(([x, y, c, r]) => `<ellipse cx="${x}" cy="${y}" rx="18" ry="9" fill="${c}" transform="rotate(${r} ${x} ${y})"/>`).join('')),
    mushroom: P(58, 62, () => `<rect x="-11" y="-34" width="22" height="34" rx="9" fill="#F6E7CF"/><path d="M-28 -30 C-28 -62 28 -62 28 -30Z" fill="#E63946"/><circle cx="-12" cy="-44" r="5" fill="#fff"/><circle cx="8" cy="-50" r="4" fill="#fff"/><circle cx="16" cy="-36" r="4" fill="#fff"/><ellipse cx="16" cy="-55" rx="7" ry="2.6" fill="#fff" opacity=".4" transform="rotate(-30 16 -55)"/>`),
    acorn: P(36, 44, () => `<ellipse cx="0" cy="-16" rx="13" ry="16" fill="#C68B59"/><path d="M-16 -26 C-16 -40 16 -40 16 -26Z" fill="#8B5A2B"/><rect x="-1.5" y="-44" width="3" height="8" rx="1.5" fill="#6B4226"/><ellipse cx="5" cy="-15" rx="3" ry="6" fill="#fff" opacity=".3"/>`),
    firefly: P(44, 44, () => `<circle class="glow" cx="0" cy="-22" r="20" fill="url(#ks-ffglow)"/><ellipse cx="-5" cy="-27" rx="6" ry="4" fill="#fff" opacity=".7"/><ellipse cx="5" cy="-27" rx="6" ry="4" fill="#fff" opacity=".7"/><ellipse cx="0" cy="-22" rx="4" ry="6" fill="#3b2f2f"/><circle cx="0" cy="-16" r="4.5" fill="#FFF27A"/>`),
    star: P(60, 60, () => `<path d="M0 -58 L8 -38 L29 -37 L13 -23 L18 -2 L0 -13 L-18 -2 L-13 -23 L-29 -37 L-8 -38Z" fill="#FFD447" stroke="#FFD447" stroke-width="3" stroke-linejoin="round"/><ellipse cx="10" cy="-42" rx="5" ry="2.6" fill="#fff" opacity=".55" transform="rotate(-50 10 -42)"/><circle cx="-5" cy="-30" r="2.2" fill="${INK}"/><circle cx="5" cy="-30" r="2.2" fill="${INK}"/><path d="M-4 -24 Q0 -20 4 -24" stroke="${INK}" stroke-width="1.8" fill="none" stroke-linecap="round"/>`),
    lantern: P(70, 100, () => `<path d="M-14 -88 Q0 -104 14 -88" stroke="#4A4A55" stroke-width="4" fill="none"/><rect x="-22" y="-86" width="44" height="10" rx="4" fill="#4A4A55"/><rect class="lglass" x="-18" y="-76" width="36" height="58" rx="8" fill="url(#ks-lanternglow)"/><path d="M0 -76 V-18 M-18 -47 H18" stroke="#4A4A55" stroke-width="3"/><rect x="-24" y="-18" width="48" height="12" rx="5" fill="#4A4A55"/><rect x="8" y="-72" width="5" height="40" rx="2.5" fill="#fff" opacity=".4"/>`),
    blanket: P(176, 70, (c = PAINT.blue) => `<path class="paint" d="M-84 -8 C-86 -40 -60 -60 -20 -58 L60 -56 C82 -54 88 -34 84 -10 C60 0 -60 2 -84 -8Z" fill="${c}"/><path d="M-60 -48 h22 v18 h-22z M-10 -50 h22 v18 h-22z M40 -48 h22 v18 h-22z M-36 -28 h22 v18 h-22z M14 -28 h22 v18 h-22z" fill="#fff" opacity=".35"/><path d="M-80 -10 C-60 -2 60 -2 80 -12" stroke="#fff" stroke-width="3" stroke-dasharray="6 6" fill="none" opacity=".7"/>`, { paintable: true }),
    snowman: P(136, 222, () => `<circle cx="0" cy="-50" r="50" fill="#FDFEFF"/><path d="M-30 -90 A50 50 0 0 0 -20 -4 A56 56 0 0 1 -30 -90Z" fill="#DCE8F3"/>
      <circle cx="0" cy="-124" r="36" fill="#FDFEFF"/><circle cx="0" cy="-180" r="28" fill="#FDFEFF"/>
      <path d="M-34 -126 L-74 -150 M-60 -142 L-66 -160 M34 -126 L74 -150 M60 -142 L68 -158" stroke="#7A4B2A" stroke-width="5" stroke-linecap="round"/>
      <circle cx="-9" cy="-186" r="4" fill="${INK}"/><circle cx="9" cy="-186" r="4" fill="${INK}"/>
      <path d="M-10 -168 Q0 -162 10 -168" stroke="${INK}" stroke-width="3.5" fill="none" stroke-linecap="round" stroke-dasharray="0.1 5.5"/>
      <circle cx="0" cy="-132" r="4.5" fill="${INK}"/><circle cx="0" cy="-114" r="4.5" fill="${INK}"/><circle cx="0" cy="-64" r="5" fill="${INK}"/>
      <g class="sm-scarf paint" fill="${PAINT.red}"><path d="M-30 -158 Q0 -146 30 -158 L32 -148 Q0 -136 -32 -148Z"/><path d="M14 -150 L24 -112 L12 -110 L6 -148Z"/></g>
      <path class="sm-nose" d="M0 -178 L30 -172 L0 -168Z" fill="#F77F00"/>`, { paintable: true }),
    carrot: P(64, 40, () => `<path d="M-26 -10 C-20 -22 10 -30 22 -24 C24 -20 -10 -6 -26 -10Z" fill="#F77F00"/><path d="M-12 -16 l3 5 M0 -20 l3 6 M10 -22 l2 5" stroke="#D95F02" stroke-width="2" stroke-linecap="round"/><path d="M20 -24 C28 -38 34 -36 30 -24 M22 -24 C34 -30 38 -24 30 -20" stroke="#4CAF50" stroke-width="4" fill="none" stroke-linecap="round"/><ellipse cx="4" cy="-22" rx="10" ry="2.2" fill="#fff" opacity=".35" transform="rotate(-10 4 -22)"/>`),
    scarf: P(104, 58, (c = PAINT.red) => `<path class="paint" d="M-48 -34 C-30 -52 30 -52 48 -34 C30 -22 -30 -22 -48 -34Z" fill="${c}"/><path class="paint" d="M26 -30 L40 -2 L26 0 L16 -28Z" fill="${c}"/><path d="M-30 -40 l6 10 M-10 -44 l6 12 M12 -44 l6 12 M32 -38 l6 8 M28 -14 l10 -2" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".8"/><path d="M28 0 v6 M33 -1 v6 M38 -2 v6" stroke="${c}" stroke-width="2.5" stroke-linecap="round"/>`, { paintable: true }),
    gift: P(78, 84, (c = PAINT.red) => `<rect class="paint" x="-32" y="-58" width="64" height="56" rx="6" fill="${c}"/><rect x="-36" y="-66" width="72" height="16" rx="5" fill="${c}" class="paint"/><rect x="-6" y="-66" width="12" height="64" fill="#FFD54A"/><rect x="14" y="-50" width="6" height="40" rx="3" fill="#fff" opacity=".25"/><path d="M0 -66 C-18 -86 -32 -74 -20 -66Z M0 -66 C18 -86 32 -74 20 -66Z" fill="#FFD54A"/><rect x="-36" y="-66" width="72" height="16" rx="5" fill="#000" opacity=".08"/>`, { paintable: true }),
    sled: P(176, 60, () => `<path d="M-80 -8 L64 -8 C84 -8 90 -30 74 -36" stroke="#C1121F" stroke-width="7" fill="none" stroke-linecap="round"/><rect x="-70" y="-38" width="130" height="16" rx="5" fill="#C98B4E"/><path d="M-40 -38 V-22 M0 -38 V-22 M40 -38 V-22" stroke="#A8703A" stroke-width="3"/><path d="M-60 -22 V-8 M40 -22 V-8" stroke="#C1121F" stroke-width="6"/><rect x="-56" y="-36" width="104" height="4" rx="2" fill="#fff" opacity=".3"/>`),
    'snow-pile': P(184, 84, () => `<path d="M-90 0 C-86 -56 -36 -84 4 -80 C48 -76 86 -50 90 0Z" fill="#FDFEFF"/><path d="M-30 -74 C-60 -60 -84 -40 -90 0 L-50 0 C-60 -30 -52 -56 -30 -74Z" fill="#DCE8F3"/>`),
    cookie: P(50, 50, () => `<circle cx="0" cy="-23" r="22" fill="#C08447"/><circle cx="1" cy="-24" r="19.5" fill="#D9A066"/><ellipse cx="9" cy="-34" rx="6" ry="2.8" fill="#fff" opacity=".3" transform="rotate(-35 9 -34)"/><circle cx="-8" cy="-30" r="3.5" fill="#6B4226"/><circle cx="7" cy="-26" r="3.5" fill="#6B4226"/><circle cx="-2" cy="-14" r="3.5" fill="#6B4226"/><circle cx="10" cy="-36" r="2.5" fill="#6B4226"/>`),
    bell: P(46, 54, () => `<path d="M-6 -50 A6 6 0 1 1 6 -50" stroke="#C99A2E" stroke-width="3" fill="none"/><circle cx="0" cy="-24" r="20" fill="#F2C14E"/><path d="M-14 -24 H14" stroke="#B8860B" stroke-width="3" stroke-linecap="round"/><circle cx="0" cy="-12" r="4" fill="#8B6508"/><circle cx="7" cy="-32" r="5" fill="#fff" opacity=".5"/><path d="M0 -46 C-14 -58 -20 -44 -8 -42Z M0 -46 C14 -58 20 -44 8 -42Z" fill="#D7263D"/>`),
    // Task 2403: props of the cove and the burrow.
    shell: P(62, 52, () => `<path d="M-10 -2 C-28 -10 -32 -28 -27 -38 C-22 -46 -16 -40 -14 -44 C-10 -52 -4 -48 0 -50 C4 -48 10 -52 14 -44 C16 -40 22 -46 27 -38 C32 -28 28 -10 10 -2Z" fill="#F7A6A0"/><path d="M-3 -8 L-20 -34 M-1 -9 L-7 -42 M1 -9 L7 -42 M3 -8 L20 -34" stroke="#FFD9C9" stroke-width="4" fill="none" stroke-linecap="round"/><rect x="-15" y="-10" width="30" height="10" rx="5" fill="#E8847F"/><ellipse cx="13" cy="-37" rx="5" ry="3" fill="#fff" opacity=".6" transform="rotate(40 13 -37)"/>`),
    bucket: P(84, 92, () => `<path d="M-32 -58 C-32 -100 32 -100 32 -58" stroke="#8A8F99" stroke-width="5" fill="none" stroke-linecap="round"/><path d="M-36 -60 L36 -60 L28 -6 Q27 0 20 0 L-20 0 Q-27 0 -28 -6Z" fill="#2BA7A0"/><rect x="-40" y="-68" width="80" height="13" rx="6.5" fill="#45C4BB"/><path d="M-30 -36 Q-15 -28 0 -36 Q15 -44 30 -36" stroke="#FFF6D8" stroke-width="6" fill="none" stroke-linecap="round"/><rect x="17" y="-52" width="6" height="38" rx="3" fill="#fff" opacity=".3" transform="rotate(7 20 -33)"/>`),
    'driftwood-pile': P(188, 92, () => `<path d="M-86 -22 C-60 -40 -30 -24 0 -34 C34 -46 60 -34 84 -42 C94 -44 96 -26 86 -20 C90 -6 80 0 64 0 L-72 0 C-90 0 -96 -14 -86 -22Z" fill="#B39B80"/><path d="M-70 -30 C-46 -56 -12 -50 14 -66 C30 -76 44 -84 52 -82 C62 -78 54 -68 44 -62 C34 -54 36 -48 52 -46 C62 -44 60 -34 48 -34 C10 -34 -30 -22 -66 -16Z" fill="#C9B397"/><path d="M-38 -46 C-44 -66 -58 -70 -56 -80 C-52 -90 -40 -84 -36 -72 C-32 -64 -24 -58 -20 -48Z" fill="#B39B80"/><path d="M-64 -12 C-30 -18 20 -10 66 -18 M-40 -36 C-20 -42 0 -42 20 -52" stroke="#9A8369" stroke-width="4" fill="none" stroke-linecap="round"/><ellipse cx="84" cy="-31" rx="7" ry="11" fill="#D9C7AC"/><path d="M-60 -26 C-42 -38 -22 -38 -6 -44" stroke="#E3D4BC" stroke-width="4" fill="none" stroke-linecap="round"/>`),
    lamp: P(84, 112, () => `<circle class="glow" cx="0" cy="-78" r="52" fill="url(#ks-lampglow)"/><ellipse cx="0" cy="-7" rx="27" ry="7" fill="#9A5B3A"/><path d="M-9 -10 C-24 -20 -20 -40 -7 -46 L-6 -58 L6 -58 L7 -46 C20 -40 24 -20 9 -10Z" fill="#C97B4A"/><path class="lglass" d="M-20 -108 L20 -108 L38 -56 L-38 -56Z" fill="url(#ks-lanternglow)"/><rect x="-40" y="-60" width="80" height="9" rx="4.5" fill="#E0913F"/><rect x="-23" y="-112" width="46" height="9" rx="4.5" fill="#E0913F"/><ellipse cx="-9" cy="-30" rx="3.5" ry="9" fill="#fff" opacity=".35"/>`),
    'quilt-bed': P(232, 116, () => `<g transform="scale(1.18)"><rect x="-96" y="-94" width="22" height="90" rx="10" fill="#8B5A2B"/><rect x="76" y="-62" width="20" height="58" rx="9" fill="#8B5A2B"/><rect x="-86" y="-34" width="174" height="24" rx="8" fill="#A8703A"/><rect x="-80" y="-12" width="14" height="12" rx="4" fill="#7A4E2D"/><rect x="66" y="-12" width="14" height="12" rx="4" fill="#7A4E2D"/><ellipse cx="-52" cy="-58" rx="30" ry="18" fill="#FFF6E4"/><path d="M-30 -56 C-18 -72 14 -68 36 -64 C58 -62 82 -58 82 -44 L82 -28 Q82 -22 74 -22 L-28 -22 Q-36 -22 -36 -30Z" fill="#D9685F"/><path d="M-24 -52 h24 v15 h-24z M26 -56 h24 v17 h-24z M2 -37 h24 v15 h-24z M52 -38 h24 v16 h-24z" fill="#F2C14E"/><path d="M2 -60 h22 v21 h-22z M52 -56 h22 v17 h-22z M-24 -35 h24 v13 h-24z" fill="#8DB7C9"/><path d="M-32 -26 h108" stroke="#FFF6E4" stroke-width="3" stroke-dasharray="6 6" opacity=".85"/></g>`),
    // Task 2404: props of the orchard and the meadow. The kite rests on the ground: nothing floats without a holder.
    berry: P(52, 52, () => `<g fill="#B5306B"><circle cx="-13" cy="-26" r="11"/><circle cx="13" cy="-26" r="11"/><circle cx="0" cy="-13" r="12"/></g><path d="M0 -36 C-4 -50 -18 -50 -22 -44 C-16 -34 -6 -34 0 -36 C4 -50 18 -50 22 -44 C16 -34 6 -34 0 -36Z" fill="#4CAF50"/><g fill="#fff" opacity=".45"><circle cx="-9" cy="-30" r="3.4"/><circle cx="17" cy="-30" r="3.4"/><circle cx="4" cy="-17" r="3.6"/></g>`),
    basket: P(108, 92, () => `<path d="M-34 -48 C-34 -100 34 -100 34 -48" stroke="#A8703A" stroke-width="9" fill="none" stroke-linecap="round"/><path d="M-48 -50 L48 -50 L38 -8 Q36 0 28 0 L-28 0 Q-36 0 -38 -8Z" fill="#C98B4E"/><rect x="-53" y="-58" width="106" height="14" rx="7" fill="#DDA466"/><path d="M-41 -30 H41 M-37 -15 H37 M-22 -43 L-18 -4 M0 -43 V-4 M22 -43 L18 -4" stroke="#A8703A" stroke-width="4" fill="none" stroke-linecap="round"/>`),
    kite: P(112, 138, (c = PAINT.red) => `<path d="M2 -24 C-20 -14 -26 -2 -46 -4" stroke="#7A6A5A" stroke-width="2.5" fill="none" stroke-linecap="round"/><path d="M2 -24 C20 -6 34 -14 50 -5" stroke="#7A6A5A" stroke-width="3" fill="none" stroke-linecap="round"/><path class="paint" d="M14 -134 L52 -92 L2 -24 L-36 -96Z" fill="${c}" stroke="${c}" stroke-width="6" stroke-linejoin="round"/><path d="M14 -134 L2 -24 M-36 -96 L52 -92" stroke="#FFF6E4" stroke-width="4" fill="none" stroke-linecap="round"/><path d="M14 -134 L52 -92 L8 -94Z" fill="#fff" opacity=".28"/><g fill="#FFD54A"><path d="M24 -14 l-9 -7 v15z M24 -14 l9 -6 -1 14z"/><path d="M45 -7 l-8 -8 -1 14z M45 -7 l9 -5 -2 13z"/></g><rect x="-57" y="-11" width="20" height="11" rx="5" fill="#A8703A"/>`, { paintable: true }),
    dandelion: P(60, 96, () => `<path d="M0 -2 C4 -22 -4 -42 2 -64" stroke="#4E9A45" stroke-width="5" fill="none" stroke-linecap="round"/><path d="M0 0 C-10 -4 -18 -18 -28 -16 C-22 -10 -26 -4 -16 -4 C-12 0 -6 0 0 0Z M0 0 C10 -4 18 -20 28 -18 C22 -12 26 -6 16 -4 C12 0 6 0 0 0Z" fill="#5DAE52"/><g fill="#F6F3E6">${Array.from({ length: 10 }, (_, i) => { const a = i * Math.PI / 5; return `<circle cx="${(2 + 16 * Math.cos(a)).toFixed(1)}" cy="${(-70 + 16 * Math.sin(a)).toFixed(1)}" r="9"/>`; }).join('')}<circle cx="2" cy="-70" r="18"/></g>${Array.from({ length: 14 }, (_, i) => { const a = i * Math.PI / 7, r = i % 2 ? 13 : 20, x = (2 + r * Math.cos(a)).toFixed(1), y = (-70 + r * Math.sin(a)).toFixed(1); return `<path d="M2 -70 L${x} ${y}" stroke="#D3CCB0" stroke-width="1.4" fill="none"/><circle cx="${x}" cy="${y}" r="2.6" fill="#C9BE92" opacity=".9"/>`; }).join('')}<circle cx="2" cy="-70" r="5" fill="#B9A46A"/>`),
    // Task 2405: props of the puddle lane. The umbrella rests on its rim and handle; the puddle lies flat, so it has no contact shadow.
    umbrella: P(132, 104, (c = PAINT.red) => `<g transform="translate(-4 -47) rotate(-40)"><path d="M0 -14 V50 C0 66 24 66 24 50" stroke="#8B5A2B" stroke-width="8" fill="none" stroke-linecap="round"/><rect x="-4" y="-60" width="8" height="12" rx="4" fill="#8B5A2B"/><path class="paint" d="M-66 0 C-64 -34 -36 -54 0 -54 C36 -54 64 -34 66 0 Q50 -12 33 0 Q16 -12 0 0 Q-16 -12 -33 0 Q-50 -12 -66 0Z" fill="${c}" stroke="${c}" stroke-width="3" stroke-linejoin="round"/><path d="M0 -50 C-22 -38 -32 -22 -33 -4 M0 -50 C22 -38 32 -22 33 -4" stroke="#fff" stroke-width="3" fill="none" stroke-linecap="round" opacity=".5"/><ellipse cx="-30" cy="-32" rx="13" ry="6" fill="#fff" opacity=".35" transform="rotate(-36 -30 -32)"/></g>`, { paintable: true }),
    puddle: P(156, 48, () => `<path d="M-72 -16 C-78 -34 -44 -42 -20 -38 C0 -48 40 -46 52 -36 C76 -36 82 -18 66 -10 C58 0 20 -2 6 -4 C-14 4 -44 0 -52 -6 C-66 -6 -70 -10 -72 -16Z" fill="#4FAEDD"/><ellipse cx="0" cy="-22" rx="56" ry="13" fill="#7ACBF0"/><ellipse cx="6" cy="-22" rx="30" ry="7" fill="none" stroke="#fff" stroke-width="3" opacity=".7"/><path d="M-44 -24 q10 -7 24 -7" stroke="#fff" stroke-width="4" fill="none" stroke-linecap="round" opacity=".8"/>`, { flat: true }),
    boots: P(148, 132, () => { const boot = (c) => `<path d="M-30 -122 L26 -122 L26 -52 C50 -48 68 -36 68 -20 L68 -8 L-32 -8Z" fill="${c}" stroke="${c}" stroke-width="4" stroke-linejoin="round"/><rect x="-35" y="-130" width="66" height="17" rx="8" fill="#F0A81E"/><rect x="-35" y="-13" width="106" height="13" rx="6" fill="#C9841A"/><rect x="-20" y="-106" width="9" height="66" rx="4.5" fill="#fff" opacity=".45"/>`; return `<g transform="translate(22 -4) scale(.92)">${boot('#E9A91C')}</g><g transform="translate(-36 0)">${boot('#FFC93C')}</g>`; }),
  };
  // Task 2424: where a hidden friend peeks. A friend's `eye` is the middle of its eyes in its own drawing. A hiding
  // prop's `peek` is [x the eyes are centred on, height of the top edge there, height under which the friend is cut off].
  const EYES = { pip: [-32, -122], fern: [2, -95], tully: [72, -62], olive: [0, -110], bo: [0, -104], hazel: [-50, -56], luna: [0, -124], dot: [0, -121], pebble: [0, -112], otto: [-2, -136], ember: [0, -135], nell: [0, -119], clover: [0, -112], bramble: [0, -132], skip: [1, -121], gus: [48, -96], finn: [0, -133], maple: [-8, -122], willow: [0, -128], matt: [0, -126], misha: [0, -126] };
  for (const [k, eye] of Object.entries(EYES)) FRIENDS[k].eye = eye;
  const PEEKS = { bush: [0, 112, 10], log: [0, 64, 6], 'leaf-pile': [0, 83, 2], 'snow-pile': [0, 81, 2], 'driftwood-pile': [38, 80, 4],
    'quilt-bed': [20, 82, 14], boots: [0, 128, 4] };
  for (const [k, peek] of Object.entries(PEEKS)) PROPS[k].peek = peek;
  const PEEK_SINK = 8; // at rest the eyes are this far below the edge; the peek animation lifts them 16
  /** The hidden friend's feet, facing and cut-off line behind the hiding prop of `kind` at (px, py). */
  function peekAt(kind, who, px, py) {
    const f = FRIENDS[who], k = 0.9 * f.scale, [dx, edge, floor] = PROPS[kind].peek;
    const mirror = (f.faces === 'left' && px + 10 < 560) || (f.faces === 'right' && px + 10 > 620);
    return { x: px + dx - (mirror ? -1 : 1) * f.eye[0] * k, y: py - edge - f.eye[1] * k + PEEK_SINK, mirror, base: py - floor };
  }

  function propSVG(kind, color) {
    const p = PROPS[kind];
    const pad = 40;
    const grounded = !p.flat && ['ground', 'front'].includes(ZONE_OF[kind]);
    const shadow = grounded ? `<ellipse cx="0" cy="-1" rx="${p.w * 0.42}" ry="${Math.max(4, p.w * 0.06)}" fill="#2B1E10" opacity=".15"/>` : '';
    return `<svg class="psvg" viewBox="${-p.w / 2 - pad} ${-p.h - pad} ${p.w + pad * 2} ${p.h + pad * 2}" width="${p.w + pad * 2}" height="${p.h + pad * 2}" overflow="visible">${shadow}<g class="ink">${edgeOf(p.edgeSrc ? p.edgeSrc(color) : p.draw(color), EDGE_W.prop)}${p.draw(color)}</g></svg>`;
  }
  const ZONE_OF = { apple: 'tree', stone: 'water', 'lily-pad': 'water', flower: 'front', bush: 'ground', log: 'ground', 'leaf-pile': 'ground',
    mushroom: 'front', acorn: 'front', firefly: 'air', star: 'sky', lantern: 'ground', blanket: 'ground', snowman: 'ground', carrot: 'front',
    scarf: 'front', gift: 'ground', sled: 'ground', 'snow-pile': 'ground', cookie: 'front', bell: 'front',
    shell: 'front', bucket: 'ground', 'driftwood-pile': 'ground', lamp: 'ground', 'quilt-bed': 'ground',
    berry: 'front', basket: 'ground', kite: 'ground', dandelion: 'front',
    umbrella: 'ground', puddle: 'front', boots: 'ground' };

  // ---------- front grass: two rows of tufts along the bottom edge, drawn over the friends (task 1965).
  // A back row (smaller, lighter) and a front row (taller, darker, under 70 units), each with its own paper edge.
  // Rows are plain vector; the scene code gives each row its shadow. Nothing stands near the "right" friend spot.
  const blade = (x, lean, h, w) => `M${x - w} 826 Q${x - w * 0.6 + lean * 0.3} ${826 - h * 0.6} ${x + lean} ${826 - h} Q${x + w * 0.5 + lean * 0.3} ${826 - h * 0.55} ${x + w} 826Z`;
  const tuft = (x, h, c) => `<path d="${blade(x - 13, -9, h * 0.74, 8)} ${blade(x - 3, -2, h, 10)} ${blade(x + 9, 9, h * 0.86, 9)} ${blade(x + 20, 12, h * 0.6, 7)}" fill="${c}"/>`;
  const GRASS_X = (n, off, jit) => Array.from({ length: n }, (_, i) => Math.round(off + i * (1180 / n) + Math.sin(i * 7.3 + off) * jit));
  function grassRows(back, front) {
    const row = (xs, hMin, hMax, cols) => xs.map((x, i) => tuft(x, hMin + ((i * 37) % 11) / 10 * (hMax - hMin), cols[i % cols.length])).join('');
    const b = row(GRASS_X(11, 40, 22), 26, 38, back), f = row(GRASS_X(8, 90, 26), 52, 66, front);
    return { back: `<g class="grass-back">${edgeOf(b, 2)}${b}</g>`, front: `<g class="grass-front">${edgeOf(f, 2.5)}${f}</g>` };
  }
  const GRASS = {
    pond: grassRows(['#6DBB57', '#74C25E'], ['#3F8F3A', '#4C9A3F']),
    forest: grassRows(['#5C9A5C', '#67A664'], ['#2F6E45', '#3A7B4C']),
    'snowy-hill': grassRows(['#E8F1FA', '#F4F9FF'], ['#B89E6A', '#A8905C']),
    cove: grassRows(['#A9BE72', '#B7C97E'], ['#7E9A52', '#8CA85C']), // dune grass
    burrow: grassRows(['#C79A55', '#D4AA62'], ['#A97B3C', '#B8894A']), // nest straw
    orchard: grassRows(['#7DBA52', '#8AC45C'], ['#4F8F36', '#5E9E40']),
    meadow: grassRows(['#9CCB58', '#ABD566'], ['#5F9E3A', '#6DAB45']),
    puddles: grassRows(['#72B862', '#7FC06C'], ['#478C45', '#559A50']),
  };

  // ---------- settings
  // n short slanted strokes of rain scattered over the stage from y0 down h units (a fixed scatter, the same every time).
  const rain = (n, y0, h) => Array.from({ length: n }, (_, i) => { const r = k => { const v = Math.sin(i * 12.9898 + k * 78.233) * 43758.5453; return v - Math.floor(v); }; return `M${Math.round((i + r(1)) * 1180 / n)} ${Math.round(y0 + r(2) * h)} l-7 22`; }).join('');
  const cloud = (x, y, s) => `<g transform="translate(${x} ${y}) scale(${s})"><circle cx="-40" cy="0" r="30" fill="#fff"/><circle cx="0" cy="-16" r="40" fill="#fff"/><circle cx="42" cy="0" r="30" fill="#fff"/><rect x="-70" y="0" width="140" height="28" rx="14" fill="#fff"/></g>`;
  const pine = (x, y, s, snow) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-9" y="-30" width="18" height="30" fill="#6B4226"/><path d="M-70 -30 L0 -110 L70 -30Z M-56 -84 L0 -160 L56 -84Z M-42 -136 L0 -206 L42 -136Z" fill="#2F7D5B"/>${snow ? '<path d="M-24 -110 Q0 -100 24 -110 L0 -160Z M-18 -168 Q0 -160 18 -168 L0 -206Z M-40 -54 Q-20 -44 0 -52 Q20 -44 40 -54 L28 -66 Q0 -58 -28 -66Z" fill="#fff"/>' : ''}</g>`;
  const roundTree = (x, y, s, c1, c2) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-8" y="-50" width="16" height="50" fill="#7A4E2D"/><circle cx="0" cy="-90" r="52" fill="${c1}"/><circle cx="-16" cy="-104" r="22" fill="${c2}"/></g>`;

  const SETTINGS = {
    pond: {
      sky: { day: ['#9ED8FF', '#E6F6FF'], sunset: ['#FFB27A', '#FBE3C0'] },
      celestial: { day: ['sun', 990, 196], sunset: ['sun', 1030, 300] },
      clouds: true,
      far: `<path d="M0 420 C140 360 300 350 440 395 C580 440 700 360 860 352 C990 346 1100 380 1180 400 L1180 560 L0 560Z" fill="#BDE2AA"/>
        ${[[560, 400, 1], [592, 406, 0.7], [880, 364, 0.9], [1110, 394, 0.8]].map(([x, y, s]) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-3" y="-12" width="6" height="14" fill="#7A9A5A"/><circle cx="0" cy="-22" r="15" fill="#92C27C"/></g>`).join('')}
        <path d="M0 468 C160 430 320 440 470 462 C640 488 760 432 930 430 C1050 429 1120 446 1180 456 L1180 600 L0 600Z" fill="#A8D98F"/>`,
      mid: `<path d="M0 474 C200 444 420 456 600 464 C800 476 1000 450 1180 460 L1180 820 L0 820Z" fill="url(#ks-meadow)"/>
        <ellipse cx="700" cy="514" rx="292" ry="50" fill="#4FAEDD"/><ellipse cx="700" cy="510" rx="266" ry="39" fill="#7ACBF0"/>
        <ellipse cx="700" cy="512" rx="200" ry="26" fill="none" stroke="#fff" stroke-width="3" opacity=".25"/><path d="M470 514 q30 -6 60 0 M880 524 q26 -5 52 0" stroke="#fff" stroke-width="4" opacity=".45" fill="none" stroke-linecap="round"/>
        <g transform="translate(140 0)"><ellipse cx="985" cy="548" rx="38" ry="10" fill="#4E9A45"/><g fill="#3E8E41"><path d="M975 548 C972 500 978 470 984 450 L989 452 C984 480 982 510 984 548Z"/><path d="M995 548 C996 506 1004 476 1012 460 L1017 463 C1008 486 1004 512 1004 548Z"/><path d="M958 550 C952 515 950 495 952 480 L957 480 C958 500 962 520 966 550Z"/></g>
        <g fill="#8B5A2B"><rect x="979" y="446" width="9" height="30" rx="4.5"/><rect x="1006" y="456" width="9" height="28" rx="4.5"/></g></g>
        <ellipse cx="190" cy="726" rx="104" ry="13" fill="#2B1E10" opacity=".16"/><ellipse cx="124" cy="716" rx="34" ry="10" fill="#7A4E2D" transform="rotate(-6 124 716)"/><ellipse cx="258" cy="716" rx="34" ry="10" fill="#7A4E2D" transform="rotate(6 258 716)"/><path d="M134 722 C152 690 156 640 152 560 C148 470 160 380 174 330 L206 330 C220 380 232 470 228 560 C226 640 232 690 252 722 C224 732 162 732 134 722Z" fill="#8B5A2B"/><path d="M206 330 C220 380 232 470 228 560 C226 640 232 690 252 722 C240 726 232 727 226 727 C214 690 212 640 214 560 C216 470 210 380 196 330Z" fill="#7A4E2D"/>
        
        <g fill="#4FAE5A"><circle cx="110" cy="250" r="80"/><circle cx="200" cy="196" r="96"/><circle cx="292" cy="250" r="78"/><circle cx="168" cy="300" r="70"/><circle cx="250" cy="304" r="62"/></g>
        <g fill="#67C46F"><circle cx="238" cy="166" r="38"/><circle cx="296" cy="228" r="24"/></g>
        `,
      prefer: { blanket: [[466, 602]] },
      spots: { left: [330, 632], middle: [600, 646], right: [1010, 630], water: [738, 548], tree: [262, 352] },
      zones: {
        tree: [[110, 252], [205, 186], [290, 250], [160, 304], [238, 290]],
        water: [[505, 516], [618, 490], [842, 504], [925, 532], [478, 552]],
        front: [[470, 650], [770, 652], [58, 668], [1130, 640], [880, 650]],
        ground: [[800, 606], [112, 612], [1126, 600], [466, 602]],
        sky: [[180, 210], [400, 300], [560, 330], [720, 300], [860, 320]],
        air: [[420, 420], [560, 380], [860, 400], [960, 340], [620, 430]],
      },
    },
    forest: {
      sky: { sunset: ['#F7A26B', '#C9A3D6'], night: ['#1A2350', '#3B3F7A'] },
      celestial: { sunset: ['sun', 690, 236], night: ['moon', 760, 196] },
      clouds: false,
      far: `<g fill="#62907C">${[60, 170, 290, 410, 540, 660, 780, 900, 1020, 1140].map((x, i) => `<rect x="${x - 7}" y="${330 + (i % 3) * 14}" width="14" height="160"/><circle cx="${x}" cy="${312 + (i % 3) * 14}" r="${54 + (i % 2) * 10}"/>`).join('')}</g>
        <path d="M0 440 C200 410 420 430 600 420 C800 410 1000 430 1180 415 L1180 600 L0 600Z" fill="#7BA98A"/>`,
      mid: `<path d="M0 495 C300 478 600 500 900 488 C1000 484 1100 490 1180 492 L1180 820 L0 820Z" fill="url(#ks-moss)"/>
        <path d="M560 820 C560 700 640 600 640 498 L676 498 C690 600 640 700 700 820Z" fill="#B99B6B" opacity=".55"/>
        <path d="M-20 820 L-20 100 C10 90 40 92 70 100 C64 300 60 560 80 820Z" fill="#6B4528"/>
        <g fill="#2F6E45"><circle cx="20" cy="70" r="110"/><circle cx="120" cy="20" r="80"/></g>
        <ellipse cx="1040" cy="672" rx="120" ry="13" fill="#2B1E10" opacity=".16"/><path d="M944 668 C964 640 968 560 966 480 C964 400 974 320 988 250 L1088 250 C1102 320 1108 400 1104 480 C1102 560 1108 640 1134 668 C1090 680 990 680 944 668Z" fill="#7A4E2D"/>
        <path d="M1000 640 C1010 560 1004 470 1014 400" stroke="#644027" stroke-width="5" fill="none"/>
        <g fill="#3E8E4F"><circle cx="940" cy="210" r="96"/><circle cx="1050" cy="160" r="112"/><circle cx="1150" cy="220" r="90"/><circle cx="1010" cy="270" r="70"/><circle cx="1084" cy="250" r="58"/></g>
        <g fill="#56A866"><circle cx="1030" cy="120" r="44"/><circle cx="930" cy="190" r="30"/></g>
        <ellipse cx="1038" cy="366" rx="54" ry="66" fill="#5E3B22"/><ellipse cx="1038" cy="370" rx="46" ry="58" fill="#2A180C"/>
        <g fill="#4C9A56">${[120, 300, 470, 820, 900].map(x => `<path d="M${x} 600 q-10 -30 -24 -40 q18 6 24 20 q4 -26 -6 -46 q18 16 14 46 q10 -18 26 -24 q-16 14 -18 44Z"/>`).join('')}</g>`,
      prefer: { blanket: [[400, 606]] },
      spots: { left: [250, 630], middle: [560, 642], right: [840, 630], tree: [1038, 418] },
      zones: {
        tree: [[960, 220], [1060, 170], [1120, 240], [1000, 280], [900, 200]],
        water: [],
        front: [[420, 652], [700, 654], [120, 648], [960, 652], [330, 656]],
        ground: [[400, 606], [700, 610], [100, 604], [1130, 640]],
        sky: [[200, 200], [380, 310], [540, 335], [120, 320], [850, 340]],
        air: [[380, 440], [500, 380], [660, 450], [760, 390], [300, 360]],
      },
    },
    'snowy-hill': {
      sky: { day: ['#A9DBFF', '#EAF6FF'], night: ['#16204A', '#33407A'] },
      celestial: { day: ['sun', 1000, 196], night: ['moon', 990, 196] },
      clouds: true, snow: true,
      far: `<path d="M0 430 C60 380 120 330 180 340 C240 350 270 400 330 370 C400 330 440 300 500 320 C580 350 620 420 700 400 C780 380 820 320 900 330 C980 340 1020 400 1090 380 C1130 368 1160 350 1180 345 L1180 600 L0 600Z" fill="#DCE7F3"/>`,
      mid: `<path d="M0 505 C250 485 500 498 760 502 C900 504 1010 470 1180 420 L1180 820 L0 820Z" fill="url(#ks-snow)"/>
        <path d="M760 502 C900 504 1010 470 1180 420 L1180 470 C1020 520 900 530 760 520Z" fill="#E4EEF8" opacity=".8"/>
        <g class="house"><rect x="62" y="404" width="236" height="176" fill="#E9B872"/>
          <path d="M62 440 h236 M62 480 h236 M62 520 h236 M62 560 h236" stroke="#D49C55" stroke-width="3"/>
          <rect x="230" y="320" width="34" height="70" fill="#B5473A"/><rect x="226" y="312" width="42" height="14" rx="5" fill="#fff"/>
          <path d="M40 414 L180 298 L320 414Z" fill="#B5473A"/><path d="M46 408 Q180 286 314 408 L304 418 Q180 308 56 418Z" fill="#fff"/>
          <rect x="104" y="496" width="46" height="84" rx="20" fill="#8B5A2B"/><circle cx="140" cy="540" r="4" fill="#FFD54A"/>
          <rect x="182" y="448" width="76" height="66" rx="10" fill="#7A4B2A"/><rect class="window" x="188" y="454" width="64" height="54" rx="7" fill="#FFD56B"/>
          <path d="M220 454 V508 M188 481 H252" stroke="#7A4B2A" stroke-width="5"/><path d="M184 516 h80" stroke="#fff" stroke-width="8" stroke-linecap="round"/><path d="M44 590 Q120 570 180 582 Q250 570 318 588 L318 600 L44 600Z" fill="#F7FBFF"/></g>
        ${pine(540, 478, 0.8, true)}${pine(1130, 438, 0.75, true)}${pine(960, 478, 0.55, true)}${pine(20, 520, 0.7, true)}`,
      spots: { left: [404, 634], middle: [650, 642], right: [880, 630], hilltop: [1062, 462] },
      zones: {
        tree: [],
        water: [],
        front: [[510, 654], [760, 656], [960, 652], [1110, 648], [300, 656]],
        ground: [[505, 614], [760, 618], [226, 600], [1128, 600]],
        sky: [[200, 220], [380, 300], [560, 330], [740, 310], [960, 230]],
        air: [[500, 400], [640, 360], [760, 420], [880, 380], [560, 450]],
      },
      windowGlow: [220, 481],
      prefer: { blanket: [[760, 618]], snowman: [[528, 614]], gift: [[226, 604], [300, 606]], lantern: [[770, 620]], sled: [[1128, 600]] },
    },
    // Task 2403. cove: calm sea and headland, sand, a rock pool (the 'water' spot), a flat rock on the left.
    cove: {
      sky: { day: ['#9ED8FF', '#E6F6FF'], sunset: ['#FFB27A', '#FBE3C0'] },
      celestial: { day: ['sun', 990, 196], sunset: ['sun', 930, 300] },
      clouds: true,
      far: `<path d="M0 408 L1180 408 L1180 600 L0 600Z" fill="#4FAEDD"/>
        <path d="M0 412 C10 330 70 300 130 318 C180 296 250 330 280 370 C310 384 340 396 372 412Z" fill="#8FB89A"/>
        <path d="M30 412 C60 380 130 372 190 388 C250 392 300 402 340 412Z" fill="#E8D3A2"/>
        <path d="M430 438 q34 -9 68 0 M690 426 q30 -8 60 0 M900 448 q34 -9 68 0 M1060 424 q26 -7 52 0 M580 458 q30 -8 60 0" stroke="#fff" stroke-width="4" fill="none" stroke-linecap="round" opacity=".6"/>
        <path d="M640 408 L676 408 L668 418 L646 418Z" fill="#B5473A"/><path d="M658 364 L658 406 L684 406Z M654 376 L654 406 L636 406Z" fill="#FFF6E4"/>`,
      mid: `<path d="M0 478 C180 458 360 490 560 476 C780 460 980 486 1180 470 L1180 820 L0 820Z" fill="url(#ks-sand)"/>
        <path d="M0 478 C180 458 360 490 560 476 C780 460 980 486 1180 470" stroke="#fff" stroke-width="10" fill="none" stroke-linecap="round" opacity=".75"/>
        <ellipse cx="716" cy="552" rx="180" ry="48" fill="#C9AC74"/><ellipse cx="716" cy="552" rx="158" ry="36" fill="#4FAEDD"/><ellipse cx="716" cy="548" rx="138" ry="26" fill="#7ACBF0"/>
        <path d="M624 548 q24 -6 48 0 M760 558 q22 -5 44 0" stroke="#fff" stroke-width="4" opacity=".6" fill="none" stroke-linecap="round"/>
        <ellipse cx="538" cy="560" rx="30" ry="18" fill="#9AA0A8"/><ellipse cx="894" cy="556" rx="36" ry="22" fill="#A8AEB6"/><ellipse cx="872" cy="574" rx="20" ry="11" fill="#8E949C"/>
        <ellipse cx="178" cy="604" rx="128" ry="14" fill="#2B1E10" opacity=".16"/>
        <path d="M58 604 C54 560 76 500 112 488 C140 470 230 470 262 490 C292 510 306 566 298 604 C250 618 100 618 58 604Z" fill="#8F959E"/>
        <path d="M96 500 C130 476 232 474 262 492 C250 508 130 514 96 500Z" fill="#B9BFC7"/>
        <path d="M262 490 C292 510 306 566 298 604 C280 610 262 612 250 612 C268 576 264 530 236 506Z" fill="#7D838C"/>
        <circle cx="96" cy="568" r="7" fill="#F4F1E8"/><circle cx="116" cy="582" r="5" fill="#F4F1E8"/>
        <g fill="#C9AC74"><circle cx="420" cy="590" r="5"/><circle cx="446" cy="680" r="4"/><circle cx="760" cy="690" r="5"/><circle cx="1090" cy="560" r="5"/><circle cx="330" cy="668" r="4"/></g>
        <ellipse cx="1104" cy="546" rx="30" ry="6" fill="#2B1E10" opacity=".16"/>
        <path d="M1096 512 l8 -17 l8 17 l18 3 l-13 13 l3 18 l-16 -9 l-16 9 l3 -18 l-13 -13Z" fill="#F4845F" stroke="#F4845F" stroke-width="7" stroke-linejoin="round"/>`,
      spots: { left: [386, 636], middle: [596, 648], right: [1000, 632], water: [716, 562], rock: [180, 500] },
      zones: {
        tree: [],
        water: [[620, 544], [820, 546], [668, 570], [780, 530]],
        front: [[490, 656], [720, 660], [120, 652], [850, 658], [290, 660]],
        ground: [[500, 610], [800, 620], [100, 640], [330, 596], [290, 626]],
        sky: [[200, 200], [380, 310], [560, 340], [720, 305], [960, 200]],
        air: [[420, 420], [560, 370], [700, 420], [860, 380], [500, 450]],
      },
      prefer: { 'driftwood-pile': [[500, 606]], bucket: [[830, 640]] },
    },
    // Task 2403. burrow: a round earth room at night. The moon shows through the round window; indoors, so no night wash.
    burrow: {
      sky: { night: ['#1A2350', '#3B3F7A'] },
      celestial: { night: ['moon', 850, 262] },
      clouds: false,
      indoors: true,
      far: `<path fill-rule="evenodd" d="M0 0 H1180 V820 H0Z M760 262 a90 90 0 1 0 180 0 a90 90 0 1 0 -180 0Z" fill="#9C6644"/>
        <path d="M120 520 C90 260 300 90 590 90 C880 90 1090 260 1060 520Z M760 262 a90 90 0 1 0 180 0 a90 90 0 1 0 -180 0Z" fill-rule="evenodd" fill="#B98058"/>
        <circle cx="850" cy="262" r="96" fill="none" stroke="#7A4E2D" stroke-width="16"/>
        <rect x="784" y="354" width="132" height="14" rx="7" fill="#8B5A2B"/>
        <g fill="#A8704C"><circle cx="70" cy="150" r="12"/><circle cx="180" cy="90" r="8"/><circle cx="1120" cy="330" r="11"/><circle cx="1080" cy="90" r="9"/><circle cx="60" cy="360" r="7"/></g>
        <path d="M250 0 C262 50 236 80 258 132 M250 60 C282 68 292 86 290 104 M690 0 C676 30 700 50 690 84 M1040 0 C1046 30 1024 56 1034 90" stroke="#6B4528" stroke-width="9" fill="none" stroke-linecap="round"/>`,
      mid: `<path d="M0 506 C220 486 420 496 620 494 C840 492 1000 486 1180 504 L1180 820 L0 820Z" fill="url(#ks-earth)"/>
        <ellipse cx="590" cy="628" rx="270" ry="56" fill="#B5564E"/><ellipse cx="590" cy="628" rx="220" ry="42" fill="#D98566"/><ellipse cx="590" cy="628" rx="150" ry="27" fill="#E9B872"/>
        <path d="M0 0 H150 C90 80 62 200 66 330 C68 420 60 500 92 560 L0 600Z" fill="#7A4E2D"/>
        <path d="M1180 0 H1070 C1112 80 1134 200 1128 330 C1124 420 1136 490 1100 548 L1180 590Z" fill="#7A4E2D"/>
        <rect x="190" y="288" width="240" height="18" rx="8" fill="#8B5A2B"/><path d="M214 306 L214 336 L240 306Z M406 306 L406 336 L380 306Z" fill="#7A4E2D"/>
        <rect x="208" y="238" width="26" height="50" rx="4" fill="#4E9A7A"/><rect x="236" y="246" width="22" height="42" rx="4" fill="#D9685F"/><rect x="260" y="232" width="24" height="56" rx="4" fill="#F2C14E"/>
        <rect x="308" y="250" width="44" height="38" rx="12" fill="#E3B48C"/><rect x="304" y="242" width="52" height="12" rx="6" fill="#C97B4A"/>
        <circle cx="392" cy="270" r="18" fill="#E9854D"/><path d="M392 254 q6 -14 16 -12 q-4 12 -16 12Z" fill="#6DA35A"/>
        <path d="M470 176 Q590 232 710 176" stroke="#7A4E2D" stroke-width="4" fill="none"/><g fill="#6B4528"><circle cx="470" cy="176" r="8"/><circle cx="710" cy="176" r="8"/></g>
        <g fill="#8DB25E"><ellipse cx="506" cy="210" rx="11" ry="22"/><ellipse cx="674" cy="210" rx="11" ry="22"/></g><g fill="#E0A04F"><ellipse cx="560" cy="222" rx="11" ry="22"/><ellipse cx="620" cy="222" rx="11" ry="22"/></g>`,
      spots: { left: [320, 634], middle: [590, 648], right: [930, 634], bed: [200, 550] },
      zones: {
        tree: [],
        water: [],
        front: [[460, 660], [720, 660], [130, 660], [1110, 662], [390, 664]],
        ground: [[180, 604], [455, 600], [735, 604], [1100, 620], [600, 566]],
        sky: [[380, 300], [590, 300], [720, 380], [160, 180], [500, 410]],
        air: [[460, 420], [590, 370], [730, 410], [860, 430], [330, 420]],
      },
      prefer: { 'quilt-bed': [[190, 608]], lamp: [[735, 606]] },
    },
    // Task 2404. orchard: a fruit tree with a branch to sit on (the 'tree' spot), a ladder against it, berry bushes, fallen leaves.
    orchard: {
      sky: { day: ['#9ED8FF', '#E6F6FF'], sunset: ['#FFB27A', '#FBE3C0'] },
      celestial: { day: ['sun', 990, 196], sunset: ['sun', 1030, 300] },
      clouds: true,
      far: `<path d="M0 424 C160 370 330 372 480 408 C640 444 760 366 930 362 C1040 360 1120 390 1180 400 L1180 560 L0 560Z" fill="#CBE0A0"/>
        ${[[470, 410, 0.9, '#E9A64F'], [525, 420, 0.7, '#A9C96A'], [760, 392, 0.8, '#D97F45'], [830, 376, 1, '#A9C96A'], [905, 368, 0.85, '#F0C255'], [1118, 388, 0.9, '#D97F45'], [1164, 398, 0.7, '#A9C96A']].map(([x, y, s, c]) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-4" y="-16" width="8" height="20" fill="#8B6A45"/><circle cx="0" cy="-32" r="22" fill="${c}"/></g>`).join('')}
        <path d="M0 470 C160 436 330 448 470 462 C640 482 770 436 940 436 C1060 436 1130 452 1180 458 L1180 600 L0 600Z" fill="#B5D682"/>`,
      mid: `<path d="M0 482 C200 456 420 466 600 474 C800 484 1000 458 1180 468 L1180 820 L0 820Z" fill="url(#ks-meadow)"/>
        ${[[520, 508, 0.9], [610, 502, 0.7], [792, 500, 0.85], [1150, 498, 0.9]].map(([x, y, s]) => `<g transform="translate(${x} ${y}) scale(${s})"><ellipse cx="0" cy="0" rx="74" ry="9" fill="#2B1E10" opacity=".15"/><g fill="#3F8E47"><circle cx="-40" cy="-26" r="30"/><circle cx="40" cy="-26" r="30"/><circle cx="0" cy="-44" r="38"/><rect x="-66" y="-24" width="132" height="24" rx="12"/></g><circle cx="10" cy="-60" r="15" fill="#55A65C"/><g fill="#B5306B"><circle cx="-42" cy="-34" r="7"/><circle cx="-30" cy="-26" r="7"/><circle cx="2" cy="-48" r="7"/><circle cx="14" cy="-41" r="7"/><circle cx="38" cy="-22" r="7"/><circle cx="48" cy="-32" r="7"/></g></g>`).join('')}
        <ellipse cx="166" cy="640" rx="92" ry="12" fill="#2B1E10" opacity=".16"/>
        <path d="M112 640 C136 622 142 580 138 500 C134 420 140 330 134 270 L196 270 C192 330 196 420 194 500 C192 580 200 622 224 640 C196 650 140 650 112 640Z" fill="#8B5A2B"/>
        <path d="M180 270 C178 330 180 420 178 500 C176 570 182 620 198 646 C210 644 218 642 224 640 C200 622 192 580 194 500 C196 420 192 330 196 270Z" fill="#7A4E2D"/>
        <path d="M184 330 C198 366 240 372 300 366 L366 362 C378 364 378 376 366 379 C300 388 232 396 192 430Z" fill="#8B5A2B"/>
        <path d="M322 368 C344 352 350 340 368 336" stroke="#8B5A2B" stroke-width="7" fill="none" stroke-linecap="round"/>
        <g fill="#6DB356"><circle cx="370" cy="332" r="13"/><circle cx="354" cy="330" r="9"/></g>
        <g fill="#4E9F4A"><circle cx="80" cy="220" r="80"/><circle cx="170" cy="160" r="98"/><circle cx="276" cy="200" r="76"/><circle cx="140" cy="276" r="66"/><circle cx="228" cy="246" r="54"/></g>
        <g fill="#6DB356"><circle cx="206" cy="130" r="40"/><circle cx="88" cy="200" r="30"/></g>
        <g fill="#E9A64F"><circle cx="300" cy="196" r="30"/><circle cx="60" cy="250" r="26"/></g>
        <g fill="#D97F45"><circle cx="124" cy="126" r="24"/><circle cx="240" cy="260" r="20"/></g>
        <ellipse cx="78" cy="668" rx="46" ry="8" fill="#2B1E10" opacity=".16"/>
        <path d="M50 662 L141 424 M96 668 L181 430" stroke="#D9A066" stroke-width="11" fill="none" stroke-linecap="round"/>
        <path d="M65 622 L109 629 M81 580 L124 587 M97 538 L139 545 M113 497 L154 504 M129 456 L169 463" stroke="#C48F55" stroke-width="9" fill="none" stroke-linecap="round"/>
        ${[[270, 672, '#E9854D', 20], [306, 684, '#F6C453', -30], [520, 690, '#E76F51', 35], [830, 682, '#F6C453', 15], [868, 694, '#E9854D', -40], [1070, 596, '#E76F51', -15], [420, 560, '#F6C453', 40], [720, 560, '#E9854D', -20]].map(([x, y, c, r]) => `<ellipse cx="${x}" cy="${y + 5}" rx="15" ry="4" fill="#2B1E10" opacity=".14"/><path d="M-16 0 Q-6 -12 16 -2 Q4 12 -16 0Z" fill="${c}" transform="translate(${x} ${y}) rotate(${r})"/>`).join('')}`,
      spots: { left: [400, 636], middle: [652, 646], right: [960, 634], tree: [298, 368] },
      zones: {
        tree: [[90, 236], [178, 176], [278, 212], [144, 292], [232, 140]],
        water: [],
        front: [[520, 660], [790, 662], [180, 668], [1134, 660], [300, 654]],
        ground: [[526, 610], [796, 612], [250, 622], [1136, 606]],
        sky: [[200, 190], [560, 310], [700, 330], [940, 200], [420, 310]],
        air: [[470, 420], [600, 370], [720, 430], [840, 390], [520, 470]],
      },
      prefer: { basket: [[796, 624]] },
    },
    // Task 2404. meadow: tall grass leaning in the breeze, a kite hill on the left (the 'hilltop' spot).
    meadow: {
      sky: { day: ['#9ED8FF', '#E6F6FF'] },
      celestial: { day: ['sun', 990, 196] },
      clouds: true,
      far: `<path d="M0 416 C180 392 300 420 460 404 C620 388 720 334 880 350 C1000 362 1090 404 1180 394 L1180 560 L0 560Z" fill="#C3E3A8"/>
        <path d="M0 462 C200 450 380 466 560 446 C740 426 900 442 1180 436 L1180 600 L0 600Z" fill="#ABD98C"/>
        <path d="M100 290 H212 C244 290 244 250 218 252 C206 254 204 266 214 270 M132 316 H188 M500 356 H630 C658 356 660 322 636 322 C624 324 622 334 632 338 M546 380 H594" stroke="#fff" stroke-width="6" fill="none" stroke-linecap="round" opacity=".85"/>`,
      mid: `<path d="M0 476 C50 446 110 430 180 430 C290 430 350 500 480 506 C660 514 800 476 960 484 C1060 490 1120 474 1180 466 L1180 820 L0 820Z" fill="url(#ks-meadow)"/>
        <path d="M184 442 C150 470 290 492 236 530 C200 556 90 560 60 620 L104 626 C130 574 240 570 280 536 C330 494 200 470 196 442Z" fill="#D8C48A" opacity=".8"/>
        ${[[362, 516, 1], [434, 534, 0.8], [520, 530, 1.1], [760, 522, 0.9], [840, 516, 1.15], [1110, 520, 1], [40, 560, 1.1], [1150, 600, 0.9], [250, 584, 0.6]].map(([x, y, s]) => `<g transform="translate(${x} ${y}) scale(${s})"><path d="M-24 0 Q-22 -34 4 -54 Q-10 -28 -10 0Z M-10 0 Q-4 -50 34 -70 Q8 -38 8 0Z M6 0 Q14 -34 46 -44 Q24 -24 22 0Z" fill="#5FA348"/></g>`).join('')}
        ${[[262, 600, '#fff'], [420, 566, '#FFD54A'], [492, 688, '#fff'], [770, 690, '#FFD54A'], [884, 574, '#fff'], [1086, 570, '#FFD54A'], [180, 660, '#FFD54A'], [880, 688, '#fff']].map(([x, y, c]) => `<g transform="translate(${x} ${y})"><g fill="${c}"><circle cx="-7" cy="0" r="6"/><circle cx="7" cy="0" r="6"/><circle cx="0" cy="-6" r="6"/><circle cx="0" cy="6" r="6"/></g><circle r="4" fill="#F4A261"/></g>`).join('')}`,
      spots: { left: [340, 636], middle: [620, 646], right: [960, 634], hilltop: [180, 446] },
      zones: {
        tree: [],
        water: [],
        front: [[480, 660], [760, 662], [150, 660], [1134, 662], [230, 648]],
        ground: [[482, 610], [774, 618], [140, 610], [1130, 618]],
        sky: [[200, 200], [380, 310], [560, 340], [720, 305], [950, 320]],
        air: [[430, 420], [580, 370], [710, 430], [850, 390], [520, 470]],
      },
      prefer: { kite: [[776, 622]] },
    },
    // Task 2405. puddles: a cobbled lane beside a mossy stone wall, a big puddle (the 'water' spot). Rain by day, a
    // rainbow at sunset: what only one time of day has is in byTime, drawn on top of that layer.
    puddles: {
      sky: { day: ['#9DBBE6', '#E3EDF8'], sunset: ['#F9B98F', '#FBE3C0'] },
      celestial: { day: ['sun', 990, 196], sunset: ['sun', 1050, 300] },
      clouds: false,
      far: `<path d="M0 422 C150 374 320 372 470 402 C640 436 780 372 940 374 C1060 376 1120 394 1180 402 L1180 560 L0 560Z" fill="#B9D9B2"/>
        ${[[520, 424, 0.9, '#E8927C'], [612, 432, 0.7, '#F2C879'], [1012, 402, 0.8, '#E8927C'], [1132, 408, 0.7, '#F2C879']].map(([x, y, s, c]) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-30" y="-36" width="60" height="44" fill="#F6E3C5"/><path d="M-42 -32 L0 -70 L42 -32Z" fill="${c}" stroke="${c}" stroke-width="5" stroke-linejoin="round"/><rect x="-10" y="-22" width="20" height="20" rx="5" fill="#8DB7C9"/></g>`).join('')}
        <path d="M0 462 C200 438 360 452 520 456 C700 462 820 432 960 436 C1060 438 1130 452 1180 456 L1180 600 L0 600Z" fill="#9CCB8E"/>`,
      mid: `<path d="M0 486 C220 470 440 478 640 480 C860 482 1020 470 1180 476 L1180 820 L0 820Z" fill="url(#ks-meadow)"/>
        <path d="M760 480 C744 530 640 560 420 586 C220 612 80 660 40 820 L1080 820 C1100 700 1060 610 900 570 C820 548 784 516 796 480Z" fill="url(#ks-lane)"/>
        <g fill="#D9CCBB">${[[760, 510, 20], [700, 560, 24], [520, 596, 30], [330, 640, 34], [180, 704, 40], [430, 700, 36], [640, 690, 40], [870, 660, 36], [980, 730, 42], [300, 770, 40], [760, 762, 44], [860, 596, 24]].map(([x, y, r]) => `<ellipse cx="${x}" cy="${y}" rx="${r}" ry="${r * 0.36}"/>`).join('')}</g>
        <ellipse cx="200" cy="520" rx="220" ry="11" fill="#2B1E10" opacity=".16"/>
        <path d="M-20 430 L390 430 Q404 430 404 444 L404 520 L-20 520Z" fill="#A99689"/>
        ${[[0, 436, 74], [80, 436, 92], [178, 436, 70], [254, 436, 88], [348, 436, 50], [-16, 464, 56], [46, 464, 86], [138, 464, 78], [222, 464, 96], [324, 464, 74], [0, 492, 90], [96, 492, 68], [170, 492, 84], [260, 492, 72], [338, 492, 60]].map(([x, y, w], i) => `<rect x="${x}" y="${y}" width="${w}" height="24" rx="9" fill="${['#C4B3A4', '#D2C3B4', '#B9A697'][i % 3]}"/>`).join('')}
        <path d="M-20 436 L-20 420 C40 408 90 414 130 420 C180 408 250 410 290 422 C330 414 380 416 408 428 Q410 440 398 440 C380 436 372 450 360 444 C340 436 320 438 300 440 C286 462 268 460 262 440 C220 434 180 438 140 440 C130 452 112 456 104 440 C70 434 30 440 -20 436Z" fill="#6FAA62"/>
        <g fill="#8CC474"><circle cx="54" cy="420" r="8"/><circle cx="196" cy="419" r="10"/><circle cx="346" cy="423" r="7"/></g>
        <g fill="#4E9A45">${[[430, 522], [456, 524], [1010, 500], [1150, 520], [58, 528]].map(([x, y]) => `<path d="M${x - 16} ${y} q2 -22 -8 -32 q18 6 20 20 q0 -24 10 -34 q8 18 0 34 q8 -16 22 -18 q-14 14 -14 30Z"/>`).join('')}</g>
        <path d="M588 560 C584 532 646 522 690 528 C730 514 828 520 848 538 C896 540 900 574 858 584 C836 600 764 598 730 592 C686 606 624 598 612 586 C592 582 590 572 588 560Z" fill="#4FAEDD"/>
        <ellipse cx="736" cy="558" rx="120" ry="25" fill="#7ACBF0"/>
        <path d="M632 556 q24 -8 50 -5 M796 572 q22 -2 40 -9" stroke="#fff" stroke-width="4" opacity=".65" fill="none" stroke-linecap="round"/>`,
      byTime: {
        day: {
          far: `<g fill="#DCE4F3">${[[190, 150, 1.2], [520, 112, 1], [790, 214, 0.8]].map(([x, y, s]) => `<g transform="translate(${x} ${y}) scale(${s})"><circle cx="-52" cy="0" r="34"/><circle cx="-6" cy="-20" r="48"/><circle cx="46" cy="-2" r="36"/><rect x="-86" y="0" width="166" height="34" rx="17"/></g>`).join('')}</g>
            <path d="${rain(56, 60, 360)}" stroke="#6F93C9" stroke-width="4" fill="none" stroke-linecap="round" opacity=".55"/>`,
          mid: `<path d="${rain(20, 450, 270)}" stroke="#fff" stroke-width="3.5" fill="none" stroke-linecap="round" opacity=".6"/><g fill="none" stroke="#fff" stroke-width="3" opacity=".7">${[[676, 566, 16], [774, 546, 20], [818, 570, 12], [236, 690, 18], [560, 740, 22], [900, 700, 15]].map(([x, y, r]) => `<ellipse cx="${x}" cy="${y}" rx="${r}" ry="${r * 0.34}"/>`).join('')}</g>`,
        },
        sunset: {
          far: `<g fill="none" stroke-width="17" opacity=".75">${['#E63946', '#F4A261', '#FFD54A', '#6BCB77', '#4D96FF', '#9B5DE5'].map((c, i) => { const r = 372 - i * 16; return `<path d="M${590 - r} 470 A${r} ${r} 0 0 1 ${590 + r} 470" stroke="${c}"/>`; }).join('')}</g>
            <path d="M0 462 C200 438 360 452 520 456 C700 462 820 432 960 436 C1060 438 1130 452 1180 456 L1180 600 L0 600Z" fill="#9CCB8E"/>`,
        },
      },
      spots: { left: [340, 636], middle: [560, 646], right: [950, 636], water: [722, 566] },
      zones: {
        tree: [],
        water: [[640, 556], [806, 560], [690, 578], [784, 540]],
        front: [[470, 664], [760, 666], [150, 662], [1134, 662], [250, 650]],
        ground: [[468, 610], [790, 624], [130, 614], [1130, 616]],
        sky: [[200, 180], [380, 310], [560, 340], [720, 305], [960, 190]],
        air: [[430, 420], [580, 370], [710, 420], [860, 390], [520, 470]],
      },
      prefer: { boots: [[130, 620]] },
    },
  };

  // A setting's backdrop layer ('far' or 'mid') at a time of day: the layer, then what only that time has.
  const backdrop = (set, layer, time) => set[layer] + (set.byTime?.[time]?.[layer] || '');

  const SUN = `<svg viewBox="-90 -90 180 180" width="150" height="150" overflow="visible"><g class="rays">${Array.from({ length: 12 }, (_, i) => `<rect x="-5" y="-86" width="10" height="22" rx="5" fill="#FFC93C" transform="rotate(${i * 30})"/>`).join('')}</g><circle r="56" fill="#FFD84D"/><circle r="56" fill="none" stroke="#FFC93C" stroke-width="5"/>
    <g class="eo"><circle cx="-18" cy="-8" r="6" fill="${INK}"/><circle cx="18" cy="-8" r="6" fill="${INK}"/></g><g class="eh"><path d="M-25 -6 Q-18 -16 -11 -6 M11 -6 Q18 -16 25 -6" stroke="${INK}" stroke-width="4" fill="none" stroke-linecap="round"/></g>
    <path d="M-16 14 Q0 28 16 14" stroke="${INK}" stroke-width="4" fill="none" stroke-linecap="round"/><circle cx="-30" cy="10" r="8" fill="#FF8FA3" opacity=".6"/><circle cx="30" cy="10" r="8" fill="#FF8FA3" opacity=".6"/></svg>`;
  const MOON = `<svg viewBox="-90 -90 180 180" width="170" height="170" overflow="visible"><circle r="86" fill="url(#ks-halo)" opacity=".32"/><path d="M20 -52 A56 56 0 1 0 20 52 A60 60 0 0 1 20 -52Z" fill="#FFF1A8"/>
    <path d="M-42 -12 Q-35 -5 -28 -12" stroke="${INK}" stroke-width="3.5" fill="none" stroke-linecap="round"/><path d="M-38 12 Q-31 18 -24 12" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/><circle cx="-45" cy="2" r="6" fill="#FF8FA3" opacity=".55"/></svg>`;

  const DEFS = `<svg width="0" height="0" style="position:absolute" aria-hidden="true"><defs>
    <pattern id="ks-hound" width="8" height="8" patternUnits="userSpaceOnUse"><rect width="8" height="8" fill="#D7263D"/><rect width="4" height="4" fill="#fff" opacity=".9"/><rect x="4" y="4" width="4" height="4" fill="#fff" opacity=".9"/></pattern>
    <pattern id="ks-plaid" width="16" height="16" patternUnits="userSpaceOnUse"><rect width="16" height="16" fill="#C62839"/><rect y="6" width="16" height="4" fill="#1F6B4A" opacity=".85"/><rect x="6" width="4" height="16" fill="#1F6B4A" opacity=".85"/><rect y="13" width="16" height="1.2" fill="#F6D365" opacity=".8"/><rect x="13" width="1.2" height="16" fill="#F6D365" opacity=".8"/></pattern>
    <linearGradient id="ks-meadow" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8BD06F"/><stop offset="1" stop-color="#62B24E"/></linearGradient>
    <linearGradient id="ks-moss" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#6FAA62"/><stop offset="1" stop-color="#4C8A4A"/></linearGradient>
    <linearGradient id="ks-snow" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FBFDFF"/><stop offset="1" stop-color="#DDE9F6"/></linearGradient>
    <radialGradient id="ks-lanternglow"><stop offset="0" stop-color="#FFF6C9"/><stop offset=".6" stop-color="#FFD27A"/><stop offset="1" stop-color="#FF9F1C"/></radialGradient>
    <linearGradient id="ks-sand" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#F3DCA6"/><stop offset="1" stop-color="#DDBD7E"/></linearGradient>
    <linearGradient id="ks-earth" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#C69063"/><stop offset="1" stop-color="#9A6640"/></linearGradient>
    <linearGradient id="ks-lane" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#D2C1AC"/><stop offset="1" stop-color="#B39E8B"/></linearGradient>
    <radialGradient id="ks-lampglow"><stop offset="0" stop-color="#FFF6C9" stop-opacity=".8"/><stop offset=".55" stop-color="#FFD27A" stop-opacity=".3"/><stop offset="1" stop-color="#FFD27A" stop-opacity="0"/></radialGradient>
    <radialGradient id="ks-ffglow"><stop offset="0" stop-color="#FFF9B0" stop-opacity=".95"/><stop offset=".45" stop-color="#FFE873" stop-opacity=".5"/><stop offset="1" stop-color="#FFE873" stop-opacity="0"/></radialGradient>
    <radialGradient id="ks-halo"><stop offset="0" stop-color="#FFE6A0" stop-opacity=".85"/><stop offset=".5" stop-color="#FFC861" stop-opacity=".35"/><stop offset="1" stop-color="#FFC861" stop-opacity="0"/></radialGradient>
    <filter id="f-paper" x="-15%" y="-15%" width="130%" height="140%">
      <feTurbulence type="fractalNoise" baseFrequency="0.8" numOctaves="1" seed="3" result="n"/>
      <feDisplacementMap in="SourceGraphic" in2="n" scale="2.5" xChannelSelector="R" yChannelSelector="G" result="d"/>
      <feDropShadow in="d" dx="0" dy="5" stdDeviation="3.2" flood-color="#3B2A1A" flood-opacity=".38"/>
    </filter>
    <filter id="f-water" x="-8%" y="-8%" width="116%" height="116%">
      <feTurbulence type="fractalNoise" baseFrequency="0.028" numOctaves="3" seed="7" result="noise"/>
      <feDisplacementMap in="SourceGraphic" in2="noise" scale="9" xChannelSelector="R" yChannelSelector="G" result="wob"/>
      <feMorphology in="wob" operator="erode" radius="1.6" result="inner"/>
      <feComposite in="wob" in2="inner" operator="out" result="edge"/>
      <feColorMatrix in="edge" type="matrix" values=".55 0 0 0 0  0 .55 0 0 0  0 0 .6 0 0  0 0 0 .55 0" result="darkEdge"/>
      <feGaussianBlur in="wob" stdDeviation="0.7" result="soft"/>
      <feComponentTransfer in="soft" result="wash"><feFuncA type="linear" slope=".9"/></feComponentTransfer>
      <feMerge><feMergeNode in="wash"/><feMergeNode in="darkEdge"/></feMerge>
    </filter>
  </defs></svg>`;

  const HAND = `<svg viewBox="0 0 64 80" width="64" height="80"><path d="M22 6 C22 0 32 0 32 6 L32 34 L36 30 C38 26 46 27 46 33 L46 36 C48 32 56 33 56 39 L56 41 C58 38 64 40 64 46 L62 62 C60 72 52 78 42 78 L34 78 C26 78 20 74 16 68 L4 50 C0 44 6 38 12 42 L22 50Z" fill="#fff" stroke="#3b2f2f" stroke-width="3.5" stroke-linejoin="round"/></svg>`;

  return { PAINT, FRIENDS, friendSVG, PROPS, propSVG, peekAt, ZONE_OF, SETTINGS, backdrop, SUN, MOON, DEFS, HAND, cloud, GRASS, EDGE };
})();
