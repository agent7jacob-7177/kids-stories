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
  const worried = (pts) => `<g class="brow">${pts.map(([x, y]) => `<path d="M${x - 9} ${y + 3} Q${x} ${y - 5} ${x + 9} ${y + 3}" stroke="${INK}" stroke-width="3.2" fill="none" stroke-linecap="round"/>`).join('')}</g>`;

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
        <path d="M-58 -58 C-58 -104 52 -110 62 -64 C68 -22 30 -12 0 -12 C-40 -12 -58 -28 -58 -58Z" fill="#FFD54A"/>
        <path d="M54 -72 L80 -88 L70 -60Z" fill="#FFD54A"/>
        <ellipse cx="-8" cy="-40" rx="34" ry="21" fill="#FFE58A"/>
        <g class="wing-r"><path d="M-6 -64 C12 -84 48 -78 46 -54 C42 -38 12 -40 -6 -64Z" fill="#F7C232"/></g>
        <g class="head">
          <circle cx="-22" cy="-112" r="42" fill="#FFD54A"/>
          <path d="M-32 -150 C-30 -168 -12 -170 -14 -152 C-6 -164 8 -158 -2 -146Z" fill="#F7C232"/>
          <path d="M-60 -108 C-86 -108 -94 -98 -80 -90 C-70 -85 -57 -89 -50 -95Z" fill="#FF9F43"/>
          ${eyes([[-32, -122]], 8)}${worried([[-32, -136, 1]])}
          ${cheek(-20, -100)}
        </g>
      </g>` },
    fern: { scale: 0.8, pv: '-100 -156 200 168', moves: ['bighop'], draw: () => `
      <g class="fbody">
        <ellipse cx="-44" cy="-8" rx="24" ry="9" fill="#4E9F35"/><ellipse cx="44" cy="-8" rx="24" ry="9" fill="#4E9F35"/>
        <ellipse cx="0" cy="-50" rx="72" ry="46" fill="#66BB4A"/>
        <ellipse cx="0" cy="-34" rx="44" ry="26" fill="#B8E58E"/>
        <circle cx="-48" cy="-60" r="7" fill="#4E9F35" opacity=".55"/><circle cx="54" cy="-44" r="5" fill="#4E9F35" opacity=".55"/>
        <g class="head">
          <circle cx="-34" cy="-92" r="27" fill="#66BB4A"/><circle cx="34" cy="-92" r="27" fill="#66BB4A"/>
          <circle cx="-34" cy="-95" r="18" fill="#fff"/><circle cx="34" cy="-95" r="18" fill="#fff"/>
          ${eyes([[-32, -95], [36, -95]], 9)}${worried([[-34, -122, 1], [34, -122, -1]])}
          <path d="M-30 -62 Q0 -42 30 -62" stroke="#2F4A22" stroke-width="5" fill="none" stroke-linecap="round"/>
          ${cheek(-50, -64)}${cheek(50, -64)}
        </g>
      </g>` },
    tully: { scale: 0.85, faces: 'right', pv: '-104 -150 210 162', moves: ['bob', 'wiggle'], draw: () => `
      <g class="fbody">
        <ellipse cx="-62" cy="-10" rx="16" ry="11" fill="#9CCF7E"/><ellipse cx="-22" cy="-8" rx="16" ry="11" fill="#9CCF7E"/><ellipse cx="22" cy="-10" rx="16" ry="11" fill="#9CCF7E"/>
        <g class="head">
          <path d="M28 -42 C44 -66 66 -84 80 -76 C96 -66 94 -36 76 -32 C60 -28 42 -32 28 -42Z" fill="#9CCF7E"/>
          ${eyes([[78, -62]], 6.5)}${worried([[76, -74, -1]])}
          <path d="M70 -44 Q80 -38 88 -46" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/>
          ${cheek(66, -48, 7, 5)}
        </g>
        <path d="M-88 -24 C-90 -86 -40 -116 -2 -114 C42 -112 62 -70 58 -24Z" fill="#3E9F6B"/>
        <path d="M-46 -90 L-18 -100 L4 -84 L-2 -58 L-30 -52 L-50 -68Z" fill="#62BF88"/>
        <path d="M10 -96 L34 -86 L40 -60 L16 -54 L8 -78Z" fill="#62BF88"/>
        <path d="M-78 -64 L-58 -66 L-40 -46 L-48 -30 L-76 -30Z" fill="#62BF88"/>
        <path d="M-94 -26 Q-16 -8 64 -26 Q72 -16 62 -10 Q-16 6 -92 -10 Q-102 -18 -94 -26Z" fill="#2F7F55"/>
      </g>` },
    olive: { scale: 0.82, moves: ['headspin', 'flap'], draw: () => `
      <g class="fbody">
        <ellipse cx="-20" cy="-6" rx="13" ry="6" fill="#F2A541"/><ellipse cx="20" cy="-6" rx="13" ry="6" fill="#F2A541"/>
        <ellipse cx="0" cy="-72" rx="60" ry="70" fill="#9B6B4C"/>
        <ellipse cx="0" cy="-52" rx="40" ry="44" fill="#EBD4B0"/>
        <path d="M-18 -62 l6 6 l6 -6 M6 -62 l6 6 l6 -6 M-6 -42 l6 6 l6 -6" stroke="#B88E6A" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"/>
        <g class="wing-l"><ellipse cx="-58" cy="-70" rx="16" ry="42" fill="#7F543A"/></g>
        <g class="wing-r"><ellipse cx="58" cy="-70" rx="16" ry="42" fill="#7F543A"/></g>
        <g class="head">
          <path d="M-52 -126 L-42 -170 L-18 -136Z" fill="#9B6B4C"/><path d="M52 -126 L42 -170 L18 -136Z" fill="#9B6B4C"/>
          <ellipse cx="0" cy="-112" rx="58" ry="40" fill="#9B6B4C"/>
          <circle cx="-25" cy="-110" r="26" fill="#F6EAD7" stroke="#E1B062" stroke-width="4"/>
          <circle cx="25" cy="-110" r="26" fill="#F6EAD7" stroke="#E1B062" stroke-width="4"/>
          ${eyes([[-25, -110], [25, -110]], 12)}${worried([[-25, -142, 1], [25, -142, -1]])}
          <path d="M-8 -92 L8 -92 L0 -76Z" fill="#F2A541"/>
          ${cheek(-46, -90)}${cheek(46, -90)}
        </g>
      </g>` },
    bo: { scale: 0.82, moves: ['hop2'], draw: () => `
      <g class="fbody">
        <circle cx="46" cy="-34" r="15" fill="#fff"/>
        <ellipse cx="-24" cy="-8" rx="21" ry="9" fill="#E9E2D8"/><ellipse cx="24" cy="-8" rx="21" ry="9" fill="#E9E2D8"/>
        <ellipse cx="0" cy="-48" rx="48" ry="44" fill="#F7F3EC" stroke="#DDD2C4" stroke-width="3"/>
        <ellipse cx="0" cy="-40" rx="28" ry="26" fill="#fff"/>
        <g class="head">
          <g class="ear-l"><ellipse cx="-20" cy="-148" rx="13" ry="38" fill="#F7F3EC" transform="rotate(-10 -20 -148)"/><ellipse cx="-20" cy="-146" rx="6" ry="27" fill="#F9B8C6" transform="rotate(-10 -20 -146)"/></g>
          <g class="ear-r"><ellipse cx="20" cy="-148" rx="13" ry="38" fill="#F7F3EC" transform="rotate(10 20 -148)"/><ellipse cx="20" cy="-146" rx="6" ry="27" fill="#F9B8C6" transform="rotate(10 20 -146)"/></g>
          <circle cx="0" cy="-100" r="38" fill="#F7F3EC" stroke="#DDD2C4" stroke-width="3"/>
          ${eyes([[-14, -104], [14, -104]], 6.5)}${worried([[-14, -118, 1], [14, -118, -1]])}
          <path d="M-6 -91 Q0 -87 6 -91 Q0 -82 -6 -91Z" fill="#F48FB1"/>
          <path d="M0 -86 Q-5 -80 -9 -82 M0 -86 Q5 -80 9 -82" stroke="#8A6F6F" stroke-width="2.5" fill="none" stroke-linecap="round"/>
          <path d="M-20 -90 L-40 -94 M-20 -86 L-40 -84 M20 -90 L40 -94 M20 -86 L40 -84" stroke="#C9BFB5" stroke-width="2" stroke-linecap="round"/>
          ${cheek(-24, -92, 7, 5)}${cheek(24, -92, 7, 5)}
        </g>
      </g>` },
    hazel: { scale: 0.8, faces: 'left', pv: '-104 -140 210 152', moves: ['roll'], draw: () => `
      <g class="fbody">
        <ellipse cx="-30" cy="-6" rx="13" ry="7" fill="#C99B74"/><ellipse cx="24" cy="-6" rx="13" ry="7" fill="#C99B74"/>
        <path d="${spikes(14, -40, 66, 56, 175, 365, 11, 1.28)}" fill="#6E4529"/>
        <ellipse cx="14" cy="-38" rx="62" ry="42" fill="#8B5E3C"/>
        <path d="M-26 -72 C-58 -74 -82 -58 -90 -44 C-92 -34 -80 -28 -66 -26 C-48 -24 -26 -26 -18 -36Z" fill="#F3D9B1"/>
        <circle cx="-89" cy="-44" r="7" fill="${INK}"/>
        <circle cx="-26" cy="-72" r="9" fill="#E8C49C"/>
        <g class="head">${eyes([[-50, -56]], 6)}${worried([[-50, -68, 1]])}${cheek(-40, -40, 7, 5)}</g>
      </g>` },
    luna: { scale: 0.86, moves: ['howl', 'wag'], draw: () => `
      <g class="fbody">
        <g class="tail"><path d="M30 -20 C86 -18 104 -66 80 -104 C70 -96 58 -84 60 -64 C60 -48 46 -40 28 -40Z" fill="#7F93A9"/><path d="M80 -104 C92 -88 90 -72 78 -62 C72 -74 72 -92 80 -104Z" fill="#EEF2F6"/></g>
        <ellipse cx="-36" cy="-18" rx="22" ry="18" fill="#8FA3B8"/><ellipse cx="36" cy="-18" rx="22" ry="18" fill="#8FA3B8"/>
        <path d="M-40 -10 C-48 -60 -34 -96 0 -98 C34 -96 48 -60 40 -10Z" fill="#8FA3B8"/>
        <path d="M-20 -86 C-26 -60 -22 -34 0 -24 C22 -34 26 -60 20 -86 C10 -78 -10 -78 -20 -86Z" fill="#EEF2F6"/>
        <ellipse cx="-16" cy="-8" rx="13" ry="9" fill="#EEF2F6"/><ellipse cx="16" cy="-8" rx="13" ry="9" fill="#EEF2F6"/>
        <g class="head">
          <path d="M-42 -126 L-34 -174 L-6 -140Z" fill="#7F93A9"/><path d="M-35 -134 L-31 -162 L-15 -140Z" fill="#F4B9C6"/>
          <path d="M42 -126 L34 -174 L6 -140Z" fill="#7F93A9"/><path d="M35 -134 L31 -162 L15 -140Z" fill="#F4B9C6"/>
          <ellipse cx="0" cy="-118" rx="42" ry="38" fill="#8FA3B8"/>
          <path d="M-30 -112 C-30 -96 -16 -84 0 -84 C16 -84 30 -96 30 -112 C20 -104 10 -108 0 -116 C-10 -108 -20 -104 -30 -112Z" fill="#EEF2F6"/>
          ${eyes([[-16, -124], [16, -124]], 7)}${worried([[-16, -138, 1], [16, -138, -1]])}
          <ellipse cx="0" cy="-104" rx="8" ry="6" fill="${INK}"/>
          <path d="M0 -98 Q-6 -91 -11 -94 M0 -98 Q6 -91 11 -94" stroke="${INK}" stroke-width="2.5" fill="none" stroke-linecap="round"/>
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
          <path d="M-7 -114 Q0 -107 7 -114" stroke="#7A2E2E" stroke-width="2.5" fill="none" stroke-linecap="round"/>
          ${hat}
          <rect x="-32" y="-148" width="64" height="13" rx="6.5" fill="#fff"/>
        </g>
      </g>`;
  }

  function friendSVG(id, portrait) {
    const vb = portrait && FRIENDS[id].pv ? FRIENDS[id].pv : '-100 -198 200 208';
    return `<svg class="fsvg" viewBox="${vb}" overflow="visible"><ellipse class="shadow" cx="0" cy="-1" rx="60" ry="9" fill="#2B1E10" opacity=".16"/>${FRIENDS[id].draw()}</svg>`;
  }

  // ---------- props: {w, h, vb, draw(color)}; origin bottom-centre
  const P = (w, h, draw, extra = {}) => Object.assign({ w, h, draw }, extra);
  const PROPS = {
    apple: P(40, 46, () => `<circle cx="0" cy="-20" r="18" fill="#E63946"/><circle cx="-6" cy="-27" r="5" fill="#fff" opacity=".45"/><rect x="-1.5" y="-44" width="3" height="10" rx="1.5" fill="#6B4226"/><path d="M1 -38 C10 -46 18 -42 16 -36 C10 -34 4 -34 1 -38Z" fill="#4CAF50"/>`),
    stone: P(92, 34, () => `<ellipse cx="0" cy="-15" rx="42" ry="15" fill="#A3A6AB"/><ellipse cx="-8" cy="-21" rx="22" ry="6" fill="#C9CCD0"/>`),
    'lily-pad': P(100, 30, () => `<path d="M0 -15 L36 -24 A44 14 0 1 1 22 -26Z" fill="#4CAF50"/><path d="M-30 -14 L0 -15 L28 -8 M0 -15 L-6 -4" stroke="#3E8E41" stroke-width="2.5" fill="none" stroke-linecap="round"/>`),
    flower: P(54, 74, (c = PAINT.pink) => `<path d="M0 0 C-2 -20 2 -36 0 -50" stroke="#4CAF50" stroke-width="5" fill="none" stroke-linecap="round"/><path d="M0 -22 C10 -30 22 -28 22 -22 C14 -16 6 -18 0 -22Z" fill="#5DBB63"/>
      <g class="paint" fill="${c}"><circle cx="0" cy="-66" r="11"/><circle cx="12" cy="-57" r="11"/><circle cx="8" cy="-43" r="11"/><circle cx="-8" cy="-43" r="11"/><circle cx="-12" cy="-57" r="11"/></g><circle cx="0" cy="-54" r="8" fill="#FFD54A"/>`, { paintable: true }),
    bush: P(184, 112, () => `<circle cx="-52" cy="-40" r="40" fill="#4FA65A"/><circle cx="52" cy="-40" r="40" fill="#4FA65A"/><circle cx="0" cy="-62" r="50" fill="#57B062"/><circle cx="-20" cy="-76" r="22" fill="#6CC476"/><circle cx="34" cy="-58" r="16" fill="#6CC476"/><rect x="-86" y="-30" width="172" height="30" rx="15" fill="#4FA65A"/><circle cx="-40" cy="-58" r="5" fill="#E63946"/><circle cx="20" cy="-34" r="5" fill="#E63946"/><circle cx="58" cy="-62" r="5" fill="#E63946"/>`),
    log: P(196, 72, () => `<rect x="-92" y="-62" width="170" height="58" rx="26" fill="#9C6B3F"/><path d="M-70 -46 h60 M-40 -26 h70 M-80 -16 h30" stroke="#7E5230" stroke-width="5" stroke-linecap="round"/><ellipse cx="76" cy="-33" rx="18" ry="29" fill="#D9A066"/><ellipse cx="76" cy="-33" rx="10" ry="17" fill="none" stroke="#B07D4A" stroke-width="3"/><circle cx="-30" cy="-66" r="9" fill="#6CC476"/>`),
    'leaf-pile': P(184, 86, () => `<path d="M-90 0 C-84 -60 -30 -84 0 -82 C40 -80 86 -56 90 0Z" fill="#E9854D"/>` +
      [[-60, -30, '#F4A259', 20], [-30, -56, '#E76F51', -30], [8, -66, '#F6C453', 15], [40, -44, '#E76F51', 40], [64, -20, '#F6C453', -20], [-20, -22, '#F6C453', 60], [20, -20, '#F4A259', -50], [-50, -8, '#E76F51', 10], [50, -6, '#F4A259', 30]]
        .map(([x, y, c, r]) => `<ellipse cx="${x}" cy="${y}" rx="18" ry="9" fill="${c}" transform="rotate(${r} ${x} ${y})"/>`).join('')),
    mushroom: P(58, 62, () => `<rect x="-11" y="-34" width="22" height="34" rx="9" fill="#F6E7CF"/><path d="M-28 -30 C-28 -62 28 -62 28 -30Z" fill="#E63946"/><circle cx="-12" cy="-44" r="5" fill="#fff"/><circle cx="8" cy="-50" r="4" fill="#fff"/><circle cx="16" cy="-36" r="4" fill="#fff"/>`),
    acorn: P(36, 44, () => `<ellipse cx="0" cy="-16" rx="13" ry="16" fill="#C68B59"/><path d="M-16 -26 C-16 -40 16 -40 16 -26Z" fill="#8B5A2B"/><rect x="-1.5" y="-44" width="3" height="8" rx="1.5" fill="#6B4226"/><ellipse cx="-4" cy="-14" rx="3" ry="6" fill="#fff" opacity=".3"/>`),
    firefly: P(44, 44, () => `<circle class="glow" cx="0" cy="-22" r="20" fill="url(#ks-ffglow)"/><ellipse cx="-5" cy="-27" rx="6" ry="4" fill="#fff" opacity=".7"/><ellipse cx="5" cy="-27" rx="6" ry="4" fill="#fff" opacity=".7"/><ellipse cx="0" cy="-22" rx="4" ry="6" fill="#3b2f2f"/><circle cx="0" cy="-16" r="4.5" fill="#FFF27A"/>`),
    star: P(60, 60, () => `<path d="M0 -58 L8 -38 L29 -37 L13 -23 L18 -2 L0 -13 L-18 -2 L-13 -23 L-29 -37 L-8 -38Z" fill="#FFD447" stroke="#F5B700" stroke-width="2" stroke-linejoin="round"/><circle cx="-5" cy="-30" r="2.2" fill="${INK}"/><circle cx="5" cy="-30" r="2.2" fill="${INK}"/><path d="M-4 -24 Q0 -20 4 -24" stroke="${INK}" stroke-width="1.8" fill="none" stroke-linecap="round"/>`),
    lantern: P(70, 100, () => `<path d="M-14 -88 Q0 -104 14 -88" stroke="#4A4A55" stroke-width="4" fill="none"/><rect x="-22" y="-86" width="44" height="10" rx="4" fill="#4A4A55"/><rect class="lglass" x="-18" y="-76" width="36" height="58" rx="8" fill="url(#ks-lanternglow)"/><path d="M0 -76 V-18 M-18 -47 H18" stroke="#4A4A55" stroke-width="3"/><rect x="-24" y="-18" width="48" height="12" rx="5" fill="#4A4A55"/>`),
    blanket: P(176, 70, (c = PAINT.blue) => `<path class="paint" d="M-84 -8 C-86 -40 -60 -60 -20 -58 L60 -56 C82 -54 88 -34 84 -10 C60 0 -60 2 -84 -8Z" fill="${c}"/><path d="M-60 -48 h22 v18 h-22z M-10 -50 h22 v18 h-22z M40 -48 h22 v18 h-22z M-36 -28 h22 v18 h-22z M14 -28 h22 v18 h-22z" fill="#fff" opacity=".35"/><path d="M-80 -10 C-60 -2 60 -2 80 -12" stroke="#fff" stroke-width="3" stroke-dasharray="6 6" fill="none" opacity=".7"/>`, { paintable: true }),
    snowman: P(136, 222, () => `<circle cx="0" cy="-50" r="50" fill="#FDFEFF"/><path d="M30 -90 A50 50 0 0 1 20 -4 A56 56 0 0 0 30 -90Z" fill="#DCE8F3"/>
      <circle cx="0" cy="-124" r="36" fill="#FDFEFF"/><circle cx="0" cy="-180" r="28" fill="#FDFEFF"/>
      <path d="M-34 -126 L-74 -150 M-60 -142 L-66 -160 M34 -126 L74 -150 M60 -142 L68 -158" stroke="#7A4B2A" stroke-width="5" stroke-linecap="round"/>
      <circle cx="-9" cy="-186" r="4" fill="${INK}"/><circle cx="9" cy="-186" r="4" fill="${INK}"/>
      <path d="M-10 -168 Q0 -162 10 -168" stroke="${INK}" stroke-width="3.5" fill="none" stroke-linecap="round" stroke-dasharray="0.1 5.5"/>
      <circle cx="0" cy="-132" r="4.5" fill="${INK}"/><circle cx="0" cy="-114" r="4.5" fill="${INK}"/><circle cx="0" cy="-64" r="5" fill="${INK}"/>
      <g class="sm-scarf paint" fill="${PAINT.red}"><path d="M-30 -158 Q0 -146 30 -158 L32 -148 Q0 -136 -32 -148Z"/><path d="M14 -150 L24 -112 L12 -110 L6 -148Z"/></g>
      <path class="sm-nose" d="M0 -178 L30 -172 L0 -168Z" fill="#F77F00"/>`, { paintable: true }),
    carrot: P(64, 40, () => `<path d="M-26 -10 C-20 -22 10 -30 22 -24 C24 -20 -10 -6 -26 -10Z" fill="#F77F00"/><path d="M-12 -16 l3 5 M0 -20 l3 6 M10 -22 l2 5" stroke="#D95F02" stroke-width="2" stroke-linecap="round"/><path d="M20 -24 C28 -38 34 -36 30 -24 M22 -24 C34 -30 38 -24 30 -20" stroke="#4CAF50" stroke-width="4" fill="none" stroke-linecap="round"/>`),
    scarf: P(104, 58, (c = PAINT.red) => `<path class="paint" d="M-48 -34 C-30 -52 30 -52 48 -34 C30 -22 -30 -22 -48 -34Z" fill="${c}"/><path class="paint" d="M26 -30 L40 -2 L26 0 L16 -28Z" fill="${c}"/><path d="M-30 -40 l6 10 M-10 -44 l6 12 M12 -44 l6 12 M32 -38 l6 8 M28 -14 l10 -2" stroke="#fff" stroke-width="4" stroke-linecap="round" opacity=".8"/><path d="M28 0 v6 M33 -1 v6 M38 -2 v6" stroke="${c}" stroke-width="2.5" stroke-linecap="round"/>`, { paintable: true }),
    gift: P(78, 84, (c = PAINT.red) => `<rect class="paint" x="-32" y="-58" width="64" height="56" rx="6" fill="${c}"/><rect x="-36" y="-66" width="72" height="16" rx="5" fill="${c}" class="paint"/><rect x="-6" y="-66" width="12" height="64" fill="#FFD54A"/><rect x="-36" y="-62" width="72" height="8" fill="#FFD54A" opacity=".0"/><path d="M0 -66 C-18 -86 -32 -74 -20 -66Z M0 -66 C18 -86 32 -74 20 -66Z" fill="#FFD54A"/><rect x="-36" y="-66" width="72" height="16" rx="5" fill="#000" opacity=".08"/>`, { paintable: true }),
    sled: P(176, 60, () => `<path d="M-80 -8 L64 -8 C84 -8 90 -30 74 -36" stroke="#C1121F" stroke-width="7" fill="none" stroke-linecap="round"/><rect x="-70" y="-38" width="130" height="16" rx="5" fill="#C98B4E"/><path d="M-40 -38 V-22 M0 -38 V-22 M40 -38 V-22" stroke="#A8703A" stroke-width="3"/><path d="M-60 -22 V-8 M40 -22 V-8" stroke="#C1121F" stroke-width="6"/>`),
    'snow-pile': P(184, 84, () => `<path d="M-90 0 C-86 -56 -36 -84 4 -80 C48 -76 86 -50 90 0Z" fill="#FDFEFF"/><path d="M30 -74 C60 -60 84 -40 90 0 L50 0 C60 -30 52 -56 30 -74Z" fill="#DCE8F3"/><circle cx="-40" cy="-50" r="3" fill="#fff"/><circle cx="-10" cy="-66" r="2.5" fill="#BFD6EE"/>`),
    cookie: P(50, 50, () => `<circle cx="0" cy="-23" r="22" fill="#D9A066"/><circle cx="0" cy="-23" r="22" fill="none" stroke="#C08447" stroke-width="3"/><circle cx="-8" cy="-30" r="3.5" fill="#6B4226"/><circle cx="7" cy="-26" r="3.5" fill="#6B4226"/><circle cx="-2" cy="-14" r="3.5" fill="#6B4226"/><circle cx="10" cy="-36" r="2.5" fill="#6B4226"/>`),
    bell: P(46, 54, () => `<path d="M-6 -50 A6 6 0 1 1 6 -50" stroke="#C99A2E" stroke-width="3" fill="none"/><circle cx="0" cy="-24" r="20" fill="#F2C14E"/><path d="M-14 -24 H14" stroke="#B8860B" stroke-width="3" stroke-linecap="round"/><circle cx="0" cy="-12" r="4" fill="#8B6508"/><circle cx="-7" cy="-32" r="5" fill="#fff" opacity=".5"/><path d="M0 -46 C-14 -58 -20 -44 -8 -42Z M0 -46 C14 -58 20 -44 8 -42Z" fill="#D7263D"/>`),
  };
  function propSVG(kind, color) {
    const p = PROPS[kind];
    const pad = 40;
    const grounded = ['ground', 'front'].includes(ZONE_OF[kind]);
    const shadow = grounded ? `<ellipse cx="0" cy="-1" rx="${p.w * 0.42}" ry="${Math.max(4, p.w * 0.06)}" fill="#2B1E10" opacity=".15"/>` : '';
    return `<svg class="psvg" viewBox="${-p.w / 2 - pad} ${-p.h - pad} ${p.w + pad * 2} ${p.h + pad * 2}" width="${p.w + pad * 2}" height="${p.h + pad * 2}" overflow="visible">${shadow}<g class="ink">${p.draw(color)}</g></svg>`;
  }
  const ZONE_OF = { apple: 'tree', stone: 'water', 'lily-pad': 'water', flower: 'front', bush: 'ground', log: 'ground', 'leaf-pile': 'ground',
    mushroom: 'front', acorn: 'front', firefly: 'air', star: 'sky', lantern: 'ground', blanket: 'ground', snowman: 'ground', carrot: 'front',
    scarf: 'front', gift: 'ground', sled: 'ground', 'snow-pile': 'ground', cookie: 'front', bell: 'front' };

  // ---------- settings
  const cloud = (x, y, s) => `<g transform="translate(${x} ${y}) scale(${s})"><circle cx="-40" cy="0" r="30" fill="#fff"/><circle cx="0" cy="-16" r="40" fill="#fff"/><circle cx="42" cy="0" r="30" fill="#fff"/><rect x="-70" y="0" width="140" height="28" rx="14" fill="#fff"/></g>`;
  const pine = (x, y, s, snow) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-9" y="-30" width="18" height="30" fill="#6B4226"/><path d="M-70 -30 L0 -110 L70 -30Z M-56 -84 L0 -160 L56 -84Z M-42 -136 L0 -206 L42 -136Z" fill="#2F7D5B"/>${snow ? '<path d="M-24 -110 Q0 -100 24 -110 L0 -160Z M-18 -168 Q0 -160 18 -168 L0 -206Z M-40 -54 Q-20 -44 0 -52 Q20 -44 40 -54 L28 -66 Q0 -58 -28 -66Z" fill="#fff"/>' : ''}</g>`;
  const roundTree = (x, y, s, c1, c2) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-8" y="-50" width="16" height="50" fill="#7A4E2D"/><circle cx="0" cy="-90" r="52" fill="${c1}"/><circle cx="-16" cy="-104" r="22" fill="${c2}"/></g>`;

  const SETTINGS = {
    pond: {
      sky: { day: ['#9ED8FF', '#E6F6FF'], sunset: ['#FFB27A', '#FBE3C0'] },
      celestial: { day: ['sun', 990, 196], sunset: ['sun', 1030, 300] },
      clouds: true,
      far: `<path d="M0 420 C140 360 300 350 440 395 C580 440 700 360 860 352 C990 346 1100 380 1180 400 L1180 560 L0 560Z" fill="#A9DB8E"/>
        ${[[560, 400, 1], [592, 406, 0.7], [880, 364, 0.9], [1110, 394, 0.8]].map(([x, y, s]) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-3" y="-12" width="6" height="14" fill="#7A9A5A"/><circle cx="0" cy="-22" r="15" fill="#7DB862"/></g>`).join('')}
        <path d="M0 468 C160 430 320 440 470 462 C640 488 760 432 930 430 C1050 429 1120 446 1180 456 L1180 600 L0 600Z" fill="#93D077"/>`,
      mid: `<path d="M0 474 C200 444 420 456 600 464 C800 476 1000 450 1180 460 L1180 820 L0 820Z" fill="url(#ks-meadow)"/>
        <ellipse cx="700" cy="514" rx="292" ry="50" fill="#4FAEDD"/><ellipse cx="700" cy="510" rx="266" ry="39" fill="#7ACBF0"/>
        <ellipse cx="700" cy="512" rx="200" ry="26" fill="none" stroke="#fff" stroke-width="3" opacity=".25"/><path d="M470 514 q30 -6 60 0 M880 524 q26 -5 52 0" stroke="#fff" stroke-width="4" opacity=".45" fill="none" stroke-linecap="round"/>
        <g transform="translate(140 0)"><ellipse cx="985" cy="548" rx="38" ry="10" fill="#4E9A45"/><g fill="#3E8E41"><path d="M975 548 C972 500 978 470 984 450 L989 452 C984 480 982 510 984 548Z"/><path d="M995 548 C996 506 1004 476 1012 460 L1017 463 C1008 486 1004 512 1004 548Z"/><path d="M958 550 C952 515 950 495 952 480 L957 480 C958 500 962 520 966 550Z"/></g>
        <g fill="#8B5A2B"><rect x="979" y="446" width="9" height="30" rx="4.5"/><rect x="1006" y="456" width="9" height="28" rx="4.5"/></g></g>
        <path d="M140 720 C156 600 150 430 172 330 L206 330 C216 430 214 600 240 720Z" fill="#8B5A2B"/><path d="M150 650 C130 660 112 664 96 662 C118 650 136 640 150 628Z M232 650 C250 660 268 664 284 660 C262 650 244 640 232 628Z" fill="#7A4E2D"/>
        <path d="M196 362 C232 350 272 346 300 350 L300 361 C272 359 238 366 206 380Z" fill="#8B5A2B"/><circle cx="306" cy="350" r="16" fill="#57B062"/><circle cx="322" cy="342" r="11" fill="#67C46F"/>
        <g fill="#4FAE5A"><circle cx="110" cy="250" r="80"/><circle cx="200" cy="196" r="96"/><circle cx="292" cy="250" r="78"/><circle cx="168" cy="300" r="70"/><circle cx="250" cy="304" r="62"/></g>
        <g fill="#67C46F"><circle cx="178" cy="168" r="40"/><circle cx="94" cy="228" r="28"/><circle cx="286" cy="226" r="26"/></g>
        <g fill="#FF7EB6"><circle cx="420" cy="600" r="6"/><circle cx="436" cy="606" r="5"/><circle cx="880" cy="604" r="6"/><circle cx="1110" cy="560" r="6"/></g>
        <g fill="#FFD54A"><circle cx="452" cy="598" r="5"/><circle cx="1094" cy="566" r="5"/><circle cx="60" cy="560" r="6"/></g>`,
      prefer: { blanket: [[466, 602]] },
      spots: { left: [330, 632], middle: [600, 646], right: [1010, 630], water: [738, 548], tree: [262, 352] },
      zones: {
        tree: [[110, 252], [205, 186], [290, 250], [160, 304], [238, 290]],
        water: [[505, 516], [618, 490], [842, 504], [925, 532], [590, 545]],
        front: [[470, 650], [770, 652], [120, 646], [1130, 640], [880, 650]],
        ground: [[800, 606], [112, 612], [1126, 600], [466, 602]],
        sky: [[180, 210], [360, 170], [520, 230], [700, 170], [860, 230]],
        air: [[420, 420], [560, 380], [860, 400], [960, 340], [620, 430]],
      },
    },
    forest: {
      sky: { sunset: ['#F7A26B', '#C9A3D6'], night: ['#1A2350', '#3B3F7A'] },
      celestial: { sunset: ['sun', 690, 236], night: ['moon', 760, 196] },
      clouds: false,
      far: `<g fill="#4D7B66">${[60, 170, 290, 410, 540, 660, 780, 900, 1020, 1140].map((x, i) => `<rect x="${x - 7}" y="${330 + (i % 3) * 14}" width="14" height="160"/><circle cx="${x}" cy="${312 + (i % 3) * 14}" r="${54 + (i % 2) * 10}"/>`).join('')}</g>
        <path d="M0 440 C200 410 420 430 600 420 C800 410 1000 430 1180 415 L1180 600 L0 600Z" fill="#5E8F6E"/>`,
      mid: `<path d="M0 495 C300 478 600 500 900 488 C1000 484 1100 490 1180 492 L1180 820 L0 820Z" fill="url(#ks-moss)"/>
        <path d="M560 820 C560 700 640 600 640 498 L676 498 C690 600 640 700 700 820Z" fill="#B99B6B" opacity=".55"/>
        <path d="M-20 820 L-20 100 C10 90 40 92 70 100 C64 300 60 560 80 820Z" fill="#6B4528"/>
        <g fill="#2F6E45"><circle cx="20" cy="70" r="110"/><circle cx="120" cy="20" r="80"/></g>
        <path d="M955 660 C968 560 962 420 984 300 L1092 300 C1102 420 1100 560 1122 660Z" fill="#7A4E2D"/>
        <path d="M1000 640 C1010 560 1004 470 1014 400" stroke="#644027" stroke-width="5" fill="none"/>
        <g fill="#3E8E4F"><circle cx="940" cy="210" r="96"/><circle cx="1050" cy="160" r="112"/><circle cx="1150" cy="220" r="90"/><circle cx="1010" cy="270" r="70"/></g>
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
        sky: [[300, 170], [445, 250], [575, 160], [505, 345], [385, 330]],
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
        sky: [[470, 190], [610, 250], [750, 180], [880, 240], [330, 250]],
        air: [[500, 400], [640, 360], [760, 420], [880, 380], [560, 450]],
      },
      windowGlow: [220, 481],
      prefer: { blanket: [[760, 618]], snowman: [[528, 614]], gift: [[226, 604], [300, 606]], lantern: [[770, 620]], sled: [[1128, 600]] },
    },
  };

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

  return { PAINT, FRIENDS, friendSVG, PROPS, propSVG, ZONE_OF, SETTINGS, SUN, MOON, DEFS, HAND, cloud };
})();
