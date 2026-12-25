/* Given things (task 2190): who has what, from the path the child took. The same rule as the app's GivenRules
   (shared/.../engine/GivenThings.kt) and docs/STORY_FORMAT.md "Given things". Pure: no drawing except the scarf markup. */
const GIVEN = (() => {
  const FOOD = ['apple', 'cookie', 'acorn', 'carrot', 'berry'];
  const LOOKS = { worn: 'worn', over: 'over', held: 'held', stays: 'stays', gone: 'gone' };

  function stateFor(story, trail, page, nameOf) {
    const by = Object.fromEntries(story.pages.map(p => [p.id, p]));
    const things = [], limits = {}, picked = {};
    const give = (pg, thing) => {
      const onGround = (pg.scene.props || []).filter(p => p.kind === thing.kind).reduce((n, p) => n + Math.max(1, p.count || 1), 0);
      limits[thing.kind] = Math.max(0, Math.min(limits[thing.kind] ?? onGround, onGround) - 1);
      const i = things.findIndex(t => t.kind === thing.kind && t.holder === thing.holder);
      if (i >= 0) things.splice(i, 1);
      things.push(Object.assign({}, thing, { color: picked[thing.kind] || null }));
    };
    for (const step of trail) {
      const pg = by[step.id]; if (!pg) continue;
      const h = pg.help || {};
      if (h.type === 'drag') {
        const toFriend = (pg.scene.friends || []).some(f => f.who === h.to);
        const look = h.to === 'snowman' && (h.item === 'carrot' || h.item === 'scarf') ? LOOKS.gone
          : !toFriend ? LOOKS.stays : FOOD.includes(h.item) ? LOOKS.gone
          : h.item === 'scarf' ? LOOKS.worn : h.item === 'blanket' ? LOOKS.over : LOOKS.held;
        give(pg, { kind: h.item, holder: h.to, look });
      } else if (h.type === 'color') {
        const color = (h.options || []).includes(step.color) ? step.color : null;
        if (!color) continue;
        picked[h.target] = color;
        things.forEach(t => { if (t.kind === h.target && !t.color) t.color = color; });
        if (h.target === 'scarf') {
          const who = [...new Set((pg.scene.friends || []).map(f => f.who))].find(w => new RegExp(`\\b${nameOf(w)}['’]s ${h.target}\\b`, 'i').test(h.prompt || ''));
          if (who) give(pg, { kind: 'scarf', holder: who, look: LOOKS.worn });
        }
      }
    }
    const hp = page.help || {};
    const need = new Set([hp.type === 'count' ? hp.kind : hp.type === 'drag' ? hp.item : hp.type === 'choose' ? null : hp.target]);
    return { things: things.filter(t => !need.has(t.kind)), limits: Object.fromEntries(Object.entries(limits).filter(([k]) => !need.has(k))) };
  }

  // The pages before `pageId` on the shortest way from the start (the review page draws single pages), first colour at each colour moment.
  function trailTo(story, pageId) {
    const by = Object.fromEntries(story.pages.map(p => [p.id, p]));
    const nexts = p => p.help && p.help.type === 'choose' ? p.help.options.map(o => o.next) : (p.next ? [p.next] : []);
    const prev = { [story.start]: null }, queue = [story.start];
    while (queue.length) {
      const id = queue.shift(); if (id === pageId) break;
      for (const n of nexts(by[id] || {})) if (by[n] && !(n in prev)) { prev[n] = id; queue.push(n); }
    }
    if (!(pageId in prev)) return [];
    const ids = []; for (let id = prev[pageId]; id != null; id = prev[id]) ids.unshift(id);
    return ids.map(id => ({ id, color: by[id].help.type === 'color' ? by[id].help.options[0] : null }));
  }

  // Where a scarf sits, in the friend drawing's units: band centre, width, height, angle, end of the scarf.
  const NECKS = {
    bo: [0, -56, 66, 16, 0, 14, -46], pip: [-14, -62, 76, 16, 0, 14, -52], fern: [0, -44, 104, 16, 0, 30, -38],
    tully: [60, -52, 38, 16, 30, 56, -38], olive: [0, -66, 100, 16, 0, 22, -58], hazel: [-28, -48, 42, 16, 85, -34, -34],
    luna: [0, -76, 70, 16, 0, 16, -68], otto: [-2, -80, 76, 16, 0, 16, -72], skip: [0, -45, 92, 16, 0, 22, -40],
    finn: [0, -80, 76, 16, 0, 20, -72], pebble: [0, -69, 60, 16, 0, 14, -62],
    dot: [0, -71, 70, 16, 0, 16, -63], nell: [0, -72, 70, 16, 0, 18, -64], maple: [-8, -76, 62, 16, 0, 8, -68], clover: [0, -73, 68, 16, 0, 16, -65],
    ember: [0, -78, 62, 16, 0, 16, -70], gus: [47, -48, 48, 16, 0, 60, -42], bramble: [0, -80, 84, 16, 0, 22, -72], willow: [0, -76, 44, 16, 0, 10, -68], matt: [0, -92, 66, 16, 0, 16, -82], misha: [0, -92, 62, 16, 0, 16, -82],
  };
  function darker(hex) { const n = parseInt(String(hex).slice(1), 16); const f = c => Math.round(c * 0.72); return `rgb(${f(n >> 16 & 255)},${f(n >> 8 & 255)},${f(n & 255)})`; }
  function scarfSVG(id, hex) {
    const n = NECKS[id]; if (!n) return '';
    const [cx, cy, w, h, ang, ex, ey] = n, d = darker(hex), stripes = [];
    for (let x = -w / 2 + 10; x < w / 2 - 6; x += 14) stripes.push(`M${x} ${-h / 2 + 3} l3 ${h - 6}`);
    return `<g class="given-scarf"><g transform="translate(${cx} ${cy}) rotate(${ang})"><rect x="${-w / 2 - 1.5}" y="${-h / 2 - 1.5}" width="${w + 3}" height="${h + 3}" rx="${h / 2 + 1.5}" fill="${d}"/>` +
      `<rect x="${-w / 2}" y="${-h / 2}" width="${w}" height="${h}" rx="${h / 2}" fill="${hex}"/><path d="${stripes.join(' ')}" stroke="#fff" stroke-width="3" stroke-linecap="round" opacity=".75" fill="none"/></g>` +
      `<rect x="${ex - 8.5}" y="${ey - 5.5}" width="17" height="34" rx="6" fill="${d}"/><rect x="${ex - 7}" y="${ey - 4}" width="14" height="31" rx="5" fill="${hex}"/>` +
      `<path d="M${ex - 4} ${ey + 6} l8 2 M${ex - 4} ${ey + 16} l8 2" stroke="#fff" stroke-width="3" stroke-linecap="round" opacity=".75"/></g>`;
  }
  // Puts the scarf on a friend drawing (the svg string): before the head group, so the head covers its top edge; the
  // turtle's head is drawn before its shell, and the snail's
  // neck is part of its head group, so their scarves go on last.
  function dress(svg, id, hex) {
    const s = scarfSVG(id, hex); if (!s) return svg;
    if (id === 'tully' || id === 'gus') return svg.replace(/<\/g>\s*<\/svg>\s*$/, s + '</g></svg>');
    return svg.replace('<g class="head">', s + '<g class="head">');
  }

  // Props after what was given: copies beyond the limit leave the ground, a thing at a place is added on it.
  const STAYS_LIFT = 0.55, HELD_SCALE = 0.72, OVER_SCALE = 0.7;
  return { stateFor, trailTo, dress, scarfSVG, FOOD, STAYS_LIFT, HELD_SCALE, OVER_SCALE };
})();
