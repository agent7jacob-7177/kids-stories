/* Review page: storyboard per story, approve or flag. Scenes are drawn with the prototype's art (prototype/src/art.js). */
(function () {
  'use strict';
  const KIT = JSON.parse(document.getElementById('kit').textContent);
  document.body.insertAdjacentHTML('afterbegin', ART.DEFS);
  const $ = (s, el = document) => el.querySelector(s);
  const esc = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const fname = id => (KIT.friends[id] && KIT.friends[id].name) || id;
  const nice = s => String(s).replace(/\{child\}/g, '[child’s name]').replace(/\{color\}/g, '[colour]');
  const by = $('#by');
  try { by.value = localStorage.getItem('review-by') || ''; } catch (e) { /* ignore */ }
  by.addEventListener('change', () => { try { localStorage.setItem('review-by', by.value); } catch (e) { /* ignore */ } });

  // ---- one scene as one SVG, 1180x820, the same layout rules as the player
  function scene(sc, uid, given) {
    given = given || { things: [], limits: {} };
    const set = ART.SETTINGS[sc.setting], time = sc.time;
    const [top, bot] = set.sky[time] || Object.values(set.sky)[0];
    let o = `<svg class="pic rs" viewBox="0 0 1180 820" role="img" aria-label="Picture of this page"><defs><linearGradient id="sky${uid}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${top}"/><stop offset=".6" stop-color="${bot}"/></linearGradient>` +
      `<clipPath id="wt${uid}"><rect x="-300" y="-300" width="1780" height="1120"/></clipPath></defs><rect width="1180" height="820" fill="url(#sky${uid})"/>`;
    if (set.clouds && time === 'day') o += `<g transform="translate(470 186) scale(.85)">${ART.cloud(0, 0, 1)}</g><g transform="translate(770 262) scale(.6)">${ART.cloud(0, 0, 1)}</g>`;
    const cel = set.celestial[time];
    if (cel) o += `<g transform="translate(${cel[1] - 75} ${cel[2] - 75})">${cel[0] === 'sun' ? ART.SUN : ART.MOON}</g>`;
    if (time === 'night') for (let i = 0; i < 28; i++) o += `<circle cx="${(i * 137 + 40) % 1180}" cy="${16 + (i * 71) % 300}" r="2.5" fill="#fff"/>`;
    o += set.far + set.mid;
    const taken = new Set(), props = [], air = [];
    const hideKinds = (sc.props || []).map(p => p.kind).find(k => KIT.props[k] && KIT.props[k].hide);
    const placed = {};
    for (const pr of sc.props || []) {
      const zone = ART.ZONE_OF[pr.kind];
      const zs = (set.zones[zone] && set.zones[zone].length ? set.zones[zone] : set.zones.ground);
      const slots = [...((set.prefer || {})[pr.kind] || []), ...zs];
      placed[pr.kind] = [];
      for (let i = 0; i < (pr.count || 1); i++) {
        const slot = slots.find(sl => !taken.has(sl.join())) || zs[i % zs.length]; taken.add(slot.join());
        const p = ART.PROPS[pr.kind], [x, y] = slot;
        if (i >= (given.limits[pr.kind] ?? Infinity)) continue; // given away: off the ground (the slot stays taken)
        const g = `<g class="${pr.kind === 'snowman' ? 'snowman' : ''}" transform="translate(${x - (p.w + 80) / 2} ${y - p.h - 40})">${ART.propSVG(pr.kind)}</g>`;
        placed[pr.kind].push([x, y]);
        (zone === 'sky' || zone === 'air' ? air : props).push(g);
      }
    }
    const hex = c => (c && ART.PAINT[c]) || undefined;
    const itemAt = (kind, color, x, y, k) => { const p = ART.PROPS[kind]; return `<g transform="translate(${x - (p.w + 80) / 2 * k} ${y - (p.h + 40) * k}) scale(${k})">${ART.propSVG(kind, hex(color))}</g>`; };
    for (const t of given.things.filter(t => t.look === 'stays')) {
      const at = (placed[t.holder] || [])[0]; if (!at) continue;
      (ART.ZONE_OF[t.holder] === 'sky' || ART.ZONE_OF[t.holder] === 'air' ? air : props).push(itemAt(t.kind, t.color, at[0], at[1] - ART.PROPS[t.holder].h * GIVEN.STAYS_LIFT, 1));
    }
    const wornBy = id => given.things.filter(t => t.holder === id && ['worn', 'over', 'held'].includes(t.look));
    const friend = (fr, x, y, hiding, peek) => {
      const f = ART.FRIENDS[fr.who], s = f.scale * (fr.spot === 'tree' ? 0.72 : 1);
      const mirror = peek ? peek.mirror : (f.faces === 'left' && x < 560) || (f.faces === 'right' && x > 620);
      const scarf = wornBy(fr.who).find(t => t.look === 'worn');
      const drawing = scarf ? GIVEN.dress(ART.friendSVG(fr.who), fr.who, hex(scarf.color) || ART.PAINT.red) : ART.friendSVG(fr.who);
      const inner = `<svg x="${x - 90 * s}" y="${y - 178 * s}" width="${180 * s}" height="${187 * s}" overflow="visible" viewBox="-100 -198 200 208" class="pose-${fr.pose || 'happy'}">${drawing.replace(/^<svg[^>]*>/, '').replace(/<\/svg>$/, '').replace(/<ellipse class="shadow"[^>]*>/, fr.spot === 'water' || fr.spot === 'tree' || hiding ? '' : '$&')}</svg>`;
      const clip = fr.spot === 'water' ? ` clip-path="inset(0 0 15% 0)"` : '';
      const drawn = `<g class="pose-${fr.pose || 'happy'}"${clip} ${mirror ? `transform="translate(${2 * x} 0) scale(-1 1)"` : ''}>${inner}</g>`;
      // A hidden friend is cut off at its prop's base.
      return peek ? `<svg x="0" y="0" width="1180" height="${peek.base}" viewBox="0 0 1180 ${peek.base}" overflow="hidden">${drawn}</svg>` : drawn;
    };
    const hidden = [], front = [];
    for (const fr of sc.friends || []) {
      if (fr.spot === 'hidden') {
        const hp = (placed[hideKinds] || [])[0];
        const peek = hp && ART.peekAt(hideKinds, fr.who, hp[0], hp[1]);
        const [hx, hy] = peek ? [peek.x, peek.y] : [set.spots.middle[0] + 10, set.spots.middle[1] + 32];
        hidden.push(friend(fr, hx, hy, true, peek));
      } else {
        const [x, y] = set.spots[fr.spot] || set.spots.middle; front.push(friend(fr, x, y, false));
        for (const t of wornBy(fr.who).filter(t => t.look !== 'worn')) front.push(itemAt(t.kind, t.color, x, y + 6, t.look === 'over' ? GIVEN.OVER_SCALE : GIVEN.HELD_SCALE));
      }
    }
    o += hidden.join('') + props.join('') + air.join('') + front.join('');
    if (time === 'night') o += '<rect width="1180" height="820" fill="rgba(24,30,96,.5)" style="mix-blend-mode:multiply"/>';
    if (time === 'sunset') o += '<rect width="1180" height="820" fill="rgba(255,128,70,.15)" style="mix-blend-mode:multiply"/>';
    return o + '</svg>';
  }

  // ---- reading order: rows by longest path from the start; the two sides of a choice sit in the same row
  function rows(story) {
    const by = Object.fromEntries(story.pages.map(p => [p.id, p]));
    const nexts = p => p.help && p.help.type === 'choose' ? p.help.options.map(o => o.next) : (p.next ? [p.next] : []);
    const depth = {}, order = [];
    (function walk(id, d, seen) {
      if (!by[id] || seen.has(id)) return;
      if (!(id in depth)) order.push(id);
      depth[id] = Math.max(depth[id] ?? 0, d);
      nexts(by[id]).forEach(n => walk(n, d + 1, new Set([...seen, id])));
    })(story.start, 0, new Set());
    story.pages.forEach(p => { if (!(p.id in depth)) { depth[p.id] = 99; order.push(p.id); } });
    const out = [];
    order.forEach(id => (out[depth[id]] = out[depth[id]] || []).push(by[id]));
    return out.filter(Boolean);
  }

  function helpLine(p) {
    const h = p.help || {};
    if (h.type === 'choose') return `<div class="help"><b>Choice:</b> who? ${esc(nice(h.prompt || ''))}</div>`;
    return `<div class="help"><b>Help (${esc(h.type)}):</b> ${esc(nice(h.prompt || ''))}</div>` + (h.after ? `<div class="reply"><b>Reply:</b> ${esc(nice(h.after))}</div>` : '');
  }

  function card(p, story, uid, note) {
    const h = p.help || {};
    const opts = h.type === 'choose' ? `<div class="opts">${h.options.map(o => `<div class="opt">${ART.friendSVG(o.who, true)}<b>${esc(nice(o.label))}</b><div class="next">→ page ${esc(o.next)}</div></div>`).join('')}</div>` : '';
    const nx = h.type === 'choose' ? '' : `<div class="next">${p.end ? 'The end' : '→ page ' + esc(p.next)}</div>`;
    // What the child sees: the given things of the shortest path to this page (the page itself has none of its own yet).
    const given = GIVEN.stateFor(story, GIVEN.trailTo(story, p.id), p, fname);
    return `<div class="card" data-page="${esc(p.id)}">${scene(p.scene, uid + p.id, given)}<div class="cap"><div class="pg">Page ${esc(p.id)}</div>` +
      `<div class="text">${esc(nice(p.text))}</div>${helpLine(p)}${opts}${nx}` +
      `<textarea class="note" rows="2" maxlength="600" placeholder="Note on this page (optional)" aria-label="Note on page ${esc(p.id)}">${esc(note)}</textarea></div></div>`;
  }

  function render(snap) {
    const list = $('#list');
    const open = new Set([...list.querySelectorAll('details[open]')].map(d => d.dataset.id));
    const first = !list.children.length;
    const done = snap.stories.filter(s => s.status === 'approved' || s.status === 'flagged').length;
    $('#sub').textContent = `Batch “${snap.batch}” · ${snap.stories.length} stories · ${done} decided. Aim: 2–3 minutes a story.`;
    list.innerHTML = '';
    snap.stories.forEach((it, idx) => {
      if (it.broken) { list.insertAdjacentHTML('beforeend', `<div class="warns bad">${esc(it.broken)}</div>`); return; }
      const s = it.story, d = it.decision;
      const notes = Object.fromEntries(((d && d.sha256 === it.sha256 && d.notes) || (d && d.notes) || []).map(n => [n.page, n.note]));
      const label = { approved: 'Approved', flagged: 'Flagged', stale: 'Edited since review: review again', unreviewed: 'Not reviewed' }[it.status];
      const w = it.errors.length ? `<div class="warns bad"><b>Checker FAIL (${it.errors.length})</b><ul>${it.errors.map(e => `<li>${esc(e)}</li>`).join('')}</ul></div>` : '';
      const ww = it.warnings.length ? `<div class="warns"><b>Checker warnings (${it.warnings.length})</b><ul>${it.warnings.map(e => `<li>${esc(e)}</li>`).join('')}</ul></div>` : (it.errors.length ? '' : '<div class="warns ok">Checker: no warnings.</div>');
      const el = document.createElement('details');
      el.className = 'story'; el.dataset.id = s.id; el.open = open.has(s.id) || (first && idx === 0);
      el.innerHTML = `<summary><h2>${esc(nice(s.title))}</h2><span class="meta">${esc(s.pack)} · ${esc(s.mode)} · ${s.pages.length} pages</span><span class="chip ${it.status}">${label}</span></summary>` +
        `<div class="body">${w}${ww}${rows(s).map(r => `<div class="row">${r.map(p => card(p, s, idx + '_', notes[p.id] || '')).join('')}</div>`).join('')}` +
        `<div class="bar"><a class="btn play" href="/play/${esc(s.id)}" target="_blank" rel="noopener">Play</a><span class="msg" role="status"></span>` +
        `<button class="flag">Flag</button><button class="approve">Approve</button></div></div>`;
      list.append(el);
      const msg = $('.msg', el);
      const send = async decision => {
        const ns = [...el.querySelectorAll('.card')].map(c => ({ page: c.dataset.page, note: $('.note', c).value })).filter(n => n.note.trim());
        if (decision === 'flagged' && !ns.length) { msg.className = 'msg err'; msg.textContent = 'To flag, write a note on at least one page.'; return; }
        msg.className = 'msg'; msg.textContent = 'Saving…';
        try {
          const r = await fetch('/api/decision', { method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ story: s.id, sha256: it.sha256, decision, notes: ns, by: by.value }) });
          const j = await r.json();
          if (!r.ok) throw new Error(j.error || r.status);
          const again = await (await fetch('/api/batch')).json();
          render(again);
        } catch (e) { msg.className = 'msg err'; msg.textContent = 'Not saved: ' + e.message; }
      };
      $('.approve', el).onclick = () => send('approved');
      $('.flag', el).onclick = () => send('flagged');
      el.querySelectorAll('.note').forEach(t => t.addEventListener('input', () => t.closest('.card').classList.toggle('noted', !!t.value.trim())));
      el.querySelectorAll('.note').forEach(t => t.closest('.card').classList.toggle('noted', !!t.value.trim()));
      if (d) { const when = (d.time || '').replace('T', ' ').replace('Z', ' UTC'); msg.textContent = `${d.decision}${d.by ? ' by ' + d.by : ''} · ${when}`; }
    });
  }

  fetch('/api/batch').then(r => r.json()).then(render).catch(e => { $('#sub').textContent = 'Could not load the batch: ' + e.message; });
})();
