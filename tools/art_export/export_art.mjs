// Evaluates prototype/src/art.js with a stub window and writes
//   build/art-svg/<name>.svg   one standalone SVG per art item (not committed)
//   build/art-svg/manifest.json
//   shared/.../art/generated/ArtGeometry.kt   every number the scene needs, straight from art.js
// Node 22, no npm packages. Usage: node tools/art_export/export_art.mjs
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
const OUT = path.join(ROOT, 'build', 'art-svg');
const GEO = path.join(ROOT, 'shared/src/commonMain/kotlin/com/code7/kidsstories/art/generated/ArtGeometry.kt');

const sandbox = { window: {}, console };
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(ROOT, 'prototype/src/art.js'), 'utf8'), sandbox, { filename: 'art.js' });
const ART = sandbox.window.ART;
const KIT = JSON.parse(fs.readFileSync(path.join(ROOT, 'kit/kit.json'), 'utf8'));

// Only what the kit has is exported: a drawing added to art.js before its kit entry stays out of the app.
const inKit = (table, part) => Object.fromEntries(Object.entries(table).filter(([k]) => KIT[part][k]));
const FRIENDS = inKit(ART.FRIENDS, 'friends');
const PROPS = inKit(ART.PROPS, 'props');
const SETTINGS = inKit(ART.SETTINGS, 'settings');

const XMLNS = 'xmlns="http://www.w3.org/2000/svg"';
const id = (s) => s.replace(/-/g, '_');

/** Removes every `<g class="cls">...</g>` (balanced) from an SVG string. */
function removeGroup(svg, cls) {
  const open = `<g class="${cls}"`;
  let i;
  while ((i = svg.indexOf(open)) >= 0) {
    let depth = 0, j = i;
    const re = /<g[\s>]|<\/g>/g;
    re.lastIndex = i;
    let m;
    while ((m = re.exec(svg))) {
      depth += m[0] === '</g>' ? -1 : 1;
      if (depth === 0) { j = m.index + 4; break; }
    }
    svg = svg.slice(0, i) + svg.slice(j);
  }
  return svg;
}
/** Friend shadows have class="shadow"; the grounded-prop shadow is the first ellipse (fill #2B1E10). SCENE draws shadows. */
const removeShadow = (svg) => svg.replace(/<ellipse (class="shadow"[^>]*|cx="0" cy="-1"[^>]*fill="#2B1E10"[^>]*)\/>/, '');
/** The balanced `<g class="cls">...</g>` of an SVG string, or ''. */
function extractGroup(svg, cls) {
  const open = `<g class="${cls}"`;
  const i = svg.indexOf(open);
  if (i < 0) return '';
  const rest = removeGroupAt(svg, i);
  return svg.slice(i, svg.length - rest.length);
}
function removeGroupAt(svg, i) {
  let depth = 0;
  const re = /<g[\s>]|<\/g>/g;
  re.lastIndex = i;
  let m;
  while ((m = re.exec(svg))) {
    depth += m[0] === '</g>' ? -1 : 1;
    if (depth === 0) return svg.slice(m.index + 4);
  }
  return '';
}

/** Poses come from player.css: .eo open eyes, .es sleepy eyes, .brow worried brows, .eh only for bliss. */
function poseSvg(svg, pose) {
  svg = removeShadow(svg).replace('overflow="visible"', '');
  svg = removeGroup(svg, 'eh');
  if (pose !== 'sleepy') svg = removeGroup(svg, 'es');
  if (pose === 'sleepy') svg = removeGroup(svg, 'eo');
  if (pose !== 'worried') { svg = removeGroup(svg, 'brow'); svg = removeGroup(svg, 'wmouth'); }
  else svg = removeGroup(svg, 'smile'); // worried friends have a small worried mouth instead of the smile
  return svg;
}

/** Adds xmlns, width and height from the viewBox, and the referenced gradient/pattern defs. */
function finish(svg, defsSource) {
  const vb = svg.match(/viewBox="([^"]+)"/)[1].split(/\s+/).map(Number);
  svg = svg.replace(/<svg /, `<svg ${XMLNS} `);
  if (!/ width="/.test(svg.slice(0, svg.indexOf('>')))) svg = svg.replace('<svg ', `<svg width="${vb[2]}" height="${vb[3]}" `);
  const ids = [...new Set([...svg.matchAll(/url\(#([\w-]+)\)/g)].map((m) => m[1]))];
  if (ids.length) {
    const defs = ids.map((i) => defsSource.match(new RegExp(`<(linearGradient|radialGradient|pattern) id="${i}"[\\s\\S]*?</\\1>`))[0]);
    svg = svg.replace(/(<svg[^>]*>)/, `$1<defs>${defs.join('')}</defs>`);
  }
  return svg.replace(/\s+overflow="visible"/, '').replace(/>\s+</g, '><');
}

/**
 * Eye variants for the friends' own life (task 1335, player.css `.eo` blink and `.bliss`): the open eyes squashed to
 * scaleY .1 about the middle of the eyes (the blink), and the happy closed eyes `.eh` with `.eo`, `.es` and `.brow` gone.
 */
function blinkSvg(svg) {
  const eo = extractGroup(svg, 'eo');
  const xs = [], ys = [];
  for (const m of eo.matchAll(/<circle cx="([-\d.]+)" cy="([-\d.]+)" r="([-\d.]+)"/g)) {
    xs.push(+m[1] - +m[3], +m[1] + +m[3]);
    ys.push(+m[2] - +m[3], +m[2] + +m[3]);
  }
  const cx = (Math.min(...xs) + Math.max(...xs)) / 2, cy = (Math.min(...ys) + Math.max(...ys)) / 2;
  return svg.replace('<g class="eo"', `<g class="eo" transform="translate(${cx} ${cy}) scale(1 0.1) translate(${-cx} ${-cy})"`);
}
function blissSvg(svg) {
  svg = removeShadow(svg).replace('overflow="visible"', '');
  svg = removeGroup(svg, 'eo');
  svg = removeGroup(svg, 'es');
  svg = removeGroup(svg, 'wmouth');
  return removeGroup(svg, 'brow');
}

/** Applies CSS `brightness(b) saturate(s)` in sRGB using the CSS/SVG feColorMatrix luminance weights. */
function dimColor(hex, brightness = 0.55, saturate = 0.6) {
  const n = parseInt(hex.slice(1), 16);
  const r = ((n >> 16) & 0xff) * brightness;
  const g = ((n >> 8) & 0xff) * brightness;
  const b = (n & 0xff) * brightness;
  const lum = 0.213 * r + 0.715 * g + 0.072 * b;
  const mix = (c) => Math.min(255, Math.max(0, Math.round(lum * (1 - saturate) + c * saturate)));
  const toHex = (c) => c.toString(16).padStart(2, '0').toUpperCase();
  return `#${toHex(mix(r))}${toHex(mix(g))}${toHex(mix(b))}`;
}

/** Dims only `.lglass` shapes (and any gradients they reference) for `prop_lantern_dim`. */
function dimLanternGlass(svg, defsSource) {
  let extraDefs = '';
  const dimmedSvg = svg.replace(/<[^>]*\bclass="[^"]*\blglass\b[^"]*"[^>]*>/g, (el) => {
    const urlMatch = el.match(/\bfill="url\(#([\w-]+)\)"/);
    if (urlMatch) {
      const gid = urlMatch[1];
      const def = defsSource.match(new RegExp(`<(linearGradient|radialGradient) id="${gid}"[\\s\\S]*?</\\1>`))[0];
      const dimId = `${gid}-dim`;
      if (!extraDefs.includes(`id="${dimId}"`)) {
        extraDefs += def
          .replace(`id="${gid}"`, `id="${dimId}"`)
          .replace(/stop-color="(#[0-9A-Fa-f]{6})"/g, (_, c) => `stop-color="${dimColor(c)}"`);
      }
      return el.replace(`fill="url(#${gid})"`, `fill="url(#${dimId})"`);
    }
    return el.replace(/\bfill="(#[0-9A-Fa-f]{6})"/, (_, c) => `fill="${dimColor(c)}"`);
  });
  return { svg: dimmedSvg, defsSource: defsSource + extraDefs };
}

const items = {};
const add = (name, svg, defsSource = ART.DEFS) => { items[name] = finish(svg, defsSource); };

for (const f of Object.keys(FRIENDS)) {
  for (const pose of KIT.poses) add(`friend_${id(f)}_${pose}`, poseSvg(ART.friendSVG(f), pose));
  for (const pose of ['happy', 'worried']) add(`friend_${id(f)}_${pose}_blink`, blinkSvg(poseSvg(ART.friendSVG(f), pose)));
  add(`friend_${id(f)}_bliss`, blissSvg(ART.friendSVG(f)));
  if (ART.FRIENDS[f].pv) add(`friend_${id(f)}_portrait`, poseSvg(ART.friendSVG(f, true), 'happy'));
}
for (const k of Object.keys(PROPS)) {
  const strip = (s) => removeShadow(s);
  if (k === 'snowman') {
    // player.css hides the nose and scarf until the story gives them; they are separate overlays here, same view box.
    const full = strip(ART.propSVG(k));
    const header = full.match(/^<svg[^>]*>/)[0];
    const nose = full.match(/<path class="sm-nose"[^>]*\/>/)[0];
    const scarf = extractGroup(full, 'sm-scarf paint');
    add('prop_snowman', removeGroup(full.replace(nose, ''), 'sm-scarf paint'));
    add('prop_snowman_nose', `${header}${nose}</svg>`);
    add('prop_snowman_scarf', `${header}${scarf}</svg>`);
    for (const c of KIT.colors) add(`prop_snowman_scarf_${c}`, `${header}${scarf.replace(/fill="#[0-9A-Fa-f]+"/, `fill="${ART.PAINT[c]}"`)}</svg>`);
    continue;
  }
  add(`prop_${id(k)}`, strip(ART.propSVG(k)));
  if (k === 'firefly') {
    // Separate the 20-unit glow circle at (0, -22) from the body so SCENE can pulse the glow as its own layer.
    const full = strip(ART.propSVG(k));
    const header = full.match(/^<svg[^>]*>/)[0];
    const glow = full.match(/<circle class="glow"[^>]*\/>/)[0];
    add('prop_firefly_body', full.replace(glow, ''));
    add('prop_firefly_glow', `${header}${glow}</svg>`);
  }
  if (k === 'lantern') {
    const dim = dimLanternGlass(strip(ART.propSVG(k)), ART.DEFS);
    add('prop_lantern_dim', dim.svg, dim.defsSource);
  }
  if (KIT.props[k] && KIT.props[k].colorable) {
    for (const c of KIT.colors) add(`prop_${id(k)}_${c}`, strip(ART.propSVG(k, ART.PAINT[c])));
  }
}
const layerTimes = {};
for (const [sid, set] of Object.entries(SETTINGS)) {
  for (const time of KIT.settings[sid].times) {
    for (const layer of ['far', 'mid']) {
      let body = ART.backdrop(set, layer, time); // includes what only this time of day has (byTime)
      if (set.windowGlow) body = body.replace(/(class="window"[^>]*?)fill="[^"]*"/, `$1fill="${time === 'night' ? '#FFE27A' : '#FFD56B'}"`);
      add(`setting_${id(sid)}_${time}_${layer}`, `<svg viewBox="0 0 1180 820" width="1180" height="820">${body}</svg>`);
    }
  }
}
// The front grass (task 1966): two rows per setting, each its own item so SCENE can shadow and tint them.
// Only the strip the grass fills (stage y 750 to 820): a stage-sized vector costs about 16 MB of bitmap on a tablet.
const GRASS_TOP = 750;
for (const [sid, rows] of Object.entries(inKit(ART.GRASS, 'settings'))) {
  for (const row of ['back', 'front']) add(`grass_${id(sid)}_${row}`, `<svg viewBox="0 0 1180 ${820 - GRASS_TOP}" width="1180" height="${820 - GRASS_TOP}"><g transform="translate(0 ${-GRASS_TOP})">${rows[row]}</g></svg>`);
}
add('sun', removeGroup(ART.SUN, 'eh'));
add('moon', removeGroup(ART.MOON, 'eh'));
// The sun's happy face (`.celestial.bliss`), and the rays apart from the disc so the rays can turn (player.css `.rays`).
add('sun_bliss', removeGroup(ART.SUN, 'eo'));
add('sun_rays', ART.SUN.replace(/(<\/g>)<circle[\s\S]*$/, '$1</svg>'));
add('sun_disc', removeGroup(removeGroup(ART.SUN, 'eh'), 'rays'));
add('sun_disc_bliss', removeGroup(removeGroup(ART.SUN, 'eo'), 'rays'));
add('cloud', `<svg viewBox="-80 -60 160 100" width="160" height="100">${ART.cloud(0, 0, 1)}</svg>`);
add('hand', ART.HAND);

fs.rmSync(OUT, { recursive: true, force: true });
fs.mkdirSync(OUT, { recursive: true });
for (const [n, s] of Object.entries(items)) fs.writeFileSync(path.join(OUT, `${n}.svg`), s + '\n');
fs.writeFileSync(path.join(OUT, 'manifest.json'), JSON.stringify(Object.keys(items), null, 1) + '\n');

// ---------- ArtGeometry.kt
const num = (n) => { const s = String(+n); return (s.includes('.') ? s : s + '.0') + 'f'; };
const str = (s) => JSON.stringify(s).replace(/\$/g, '\\$');
const argb = (hex) => `0xFF${hex.slice(1).toUpperCase()}`;
const pt = (p) => `Pt(${num(p[0])}, ${num(p[1])})`;
const ptList = (l) => (l && l.length ? `listOf(${l.map(pt).join(', ')})` : 'emptyList()');
const svgSize = (s) => [+s.match(/width="([\d.]+)"/)[1], +s.match(/height="([\d.]+)"/)[1]];

const lines = [];
const w = (s = '') => lines.push(s);
w('// GENERATED by tools/art_export/export_art.mjs from prototype/src/art.js. Do not edit; run tools/art_export/run.sh.');
w('@file:Suppress("ALL")');
w();
w('package com.code7.kidsstories.art.generated');
w();
w('/** A point in stage units (the 1180 x 820 stage). */');
w('data class Pt(val x: Float, val y: Float)');
w();
w('/** Sun or moon: kind is "sun" or "moon"; (x, y) is the centre; size is the drawn width and height in stage units. */');
w('data class CelestialGeo(val kind: String, val x: Float, val y: Float, val size: Float)');
w();
w('/** Everything the scene needs to know about one setting. Sky colours are ARGB, top then bottom. */');
w('data class SettingGeo(');
w('    val spots: Map<String, Pt>,');
w('    val zones: Map<String, List<Pt>>,');
w('    val prefer: Map<String, List<Pt>>,');
w('    val windowGlow: Pt?,');
w('    val clouds: Boolean,');
w('    val snow: Boolean,');
w('    val indoors: Boolean,');
w('    val sky: Map<String, List<Long>>,');
w('    val celestial: Map<String, CelestialGeo>,');
w(')');
w();
w('/** Prop size in stage units, origin bottom-centre (the drawing has [ArtGeometry.PROP_PAD] extra on every side). */');
w('data class PropGeo(val w: Float, val h: Float, val zone: String, val colorable: Boolean, val peek: PeekGeo? = null)');
w();
w('/** A hiding prop (task 2424): the x a hidden friend\'s eyes are centred on, the top edge there and the cut-off height. */');
w('data class PeekGeo(val dx: Float, val edge: Float, val floor: Float)');
w();
w('/** Friend scale on the stage, which way the drawing faces ("left", "right" or null), its moves and its eyes\' middle. */');
w('data class FriendGeo(val scale: Float, val faces: String?, val moves: List<String>, val portraitViewBox: List<Float>?, val eye: Pt)');
w();
w('object ArtGeometry {');
w(`    const val STAGE_W = ${KIT.stage.width}`);
w(`    const val STAGE_H = ${KIT.stage.height}`);
w(`    const val PROP_PAD = ${num(40)}`);
const css = fs.readFileSync(path.join(ROOT, 'prototype/src/player.css'), 'utf8');
const box = css.match(/\.friend\{[^}]*?width:(\d+)px;height:(\d+)px/);
const inTree = css.match(/\.friend\.in-tree\{--k:([\d.]+)\}/);
w('    /** A friend is drawn into a box of this size (stage units) times its scale, feet at the bottom-centre of the view box. */');
w(`    const val FRIEND_BOX_W = ${num(box[1])}`);
w(`    const val FRIEND_BOX_H = ${num(box[2])}`);
w(`    /** Extra scale for a friend sitting in the tree spot (player.css .friend.in-tree). */`);
w(`    const val IN_TREE_SCALE = ${num(inTree[1])}`);
const fvb = ART.friendSVG('pip').match(/viewBox="([^"]+)"/)[1].split(/\s+/).map(Number);
w(`    /** Friend drawing viewBox: x, y, width, height. The feet are at (0, 0), so the origin is bottom-centre. */`);
w(`    val FRIEND_VIEW_BOX = listOf(${fvb.map(num).join(', ')})`);
w();
w('    val PAINT: Map<String, Long> = mapOf(');
for (const [k, v] of Object.entries(ART.PAINT)) w(`        ${str(k)} to ${argb(v)},`);
w('    )');
w();
w('    val ZONE_OF: Map<String, String> = mapOf(');
for (const [k, v] of Object.entries(ART.ZONE_OF).filter(([k]) => PROPS[k])) w(`        ${str(k)} to ${str(v)},`);
w('    )');
w();
w('    val PROPS: Map<String, PropGeo> = mapOf(');
for (const [k, p] of Object.entries(PROPS)) w(`        ${str(k)} to PropGeo(${num(p.w)}, ${num(p.h)}, ${str(ART.ZONE_OF[k])}, ${!!(KIT.props[k] && KIT.props[k].colorable)}${p.peek ? `, PeekGeo(${p.peek.map(num).join(', ')})` : ''}),`);
w('    )');
w();
w('    val FRIENDS: Map<String, FriendGeo> = mapOf(');
for (const [k, f] of Object.entries(FRIENDS)) {
  const pv = f.pv ? `listOf(${f.pv.split(/\s+/).map(num).join(', ')})` : 'null';
  w(`        ${str(k)} to FriendGeo(${num(f.scale)}, ${f.faces ? str(f.faces) : 'null'}, listOf(${f.moves.map(str).join(', ')}), ${pv}, Pt(${f.eye.map(num).join(', ')})),`);
}
w('    )');
w();
w('    val SETTINGS: Map<String, SettingGeo> = mapOf(');
for (const [sid, s] of Object.entries(SETTINGS)) {
  w(`        ${str(sid)} to SettingGeo(`);
  w(`            spots = mapOf(${Object.entries(s.spots).map(([k, v]) => `${str(k)} to ${pt(v)}`).join(', ')}),`);
  w('            zones = mapOf(');
  for (const [z, l] of Object.entries(s.zones)) w(`                ${str(z)} to ${ptList(l)},`);
  w('            ),');
  w('            prefer = mapOf(');
  for (const [z, l] of Object.entries(s.prefer || {})) w(`                ${str(z)} to ${ptList(l)},`);
  w('            ),');
  w(`            windowGlow = ${s.windowGlow ? pt(s.windowGlow) : 'null'},`);
  w(`            clouds = ${!!s.clouds},`);
  w(`            snow = ${!!s.snow},`);
  w(`            indoors = ${!!s.indoors},`);
  w('            sky = mapOf(');
  for (const [t, [a, b]] of Object.entries(s.sky)) w(`                ${str(t)} to listOf(${argb(a)}, ${argb(b)}),`);
  w('            ),');
  w('            celestial = mapOf(');
  for (const [t, [kind, x, y]] of Object.entries(s.celestial)) {
    w(`                ${str(t)} to CelestialGeo(${str(kind)}, ${num(x)}, ${num(y)}, ${num(svgSize(kind === 'sun' ? ART.SUN : ART.MOON)[0])}),`);
  }
  w('            ),');
  w('        ),');
}
w('    )');
w('}');
fs.mkdirSync(path.dirname(GEO), { recursive: true });
fs.writeFileSync(GEO, lines.join('\n') + '\n');
console.log(`exported ${Object.keys(items).length} svgs and ${path.relative(ROOT, GEO)}`);
