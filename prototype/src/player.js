/* Story player prototype: renders kids-stories/0.1 stories as layered, touchable scenes. */
(function () {
  'use strict';
  const DATA = JSON.parse(document.getElementById('ks-data').textContent);
  const KIT = DATA.kit, CHILD = DATA.child || 'friend';
  let STORIES = DATA.stories, BYID = Object.fromEntries(STORIES.map(s => [s.id, s]));
  const Q = new URLSearchParams(location.search);
  const DEMO = Q.get('demo'), SHOT = Q.has('shot');
  const CHOICES = (Q.get('choices') || '').split(',').filter(Boolean).map(Number);
  const SPEED = parseFloat(Q.get('speed') || '1');
  const W = 1180, H = 820;
  const $ = (s, el = document) => el.querySelector(s);
  const $$ = (s, el = document) => [...el.querySelectorAll(s)];
  const sleep = ms => new Promise(r => setTimeout(r, ms / SPEED));
  const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
  const fill = s => String(s || '').split('{child}').join(CHILD);
  const stage = $('#stage');
  const L = {};
  ['sky', 'far', 'mid', 'props', 'tint', 'emit', 'friends', 'fx'].forEach(n => (L[n] = $('#scene .' + n)));
  const S = { look: 'paper', muted: Q.get('mute') === '1', story: null, page: null, path: [], pick: {}, choices: [], mem: {}, help: null, token: 0, refs: null };
  let scale = 1;
  if (Q.get('frame') === '0') document.body.classList.add('noframe');
  document.body.insertAdjacentHTML('afterbegin', ART.DEFS);

  // ---------------------------------------------------------------- layout
  function fit() {
    const bar = document.body.classList.contains('noframe') ? 0 : 50;
    const pad = document.body.classList.contains('noframe') ? 0 : 28;
    scale = Math.min((innerWidth - pad) / W, (innerHeight - bar - pad) / H);
    stage.style.top = `calc(50% + ${bar / 2}px)`;
    stage.style.transform = `translate(-50%,-50%) scale(${scale})`;
  }
  addEventListener('resize', fit); fit();
  function toStage(cx, cy) { const r = stage.getBoundingClientRect(); return [(cx - r.left) / scale, (cy - r.top) / scale]; }
  function centerOf(el) {
    const t = el.querySelector('.pp svg, .flook svg') || el;
    const r = t.getBoundingClientRect(), s = stage.getBoundingClientRect();
    let cx = (r.left + r.width / 2 - s.left) / scale, cy = (r.top + r.height / 2 - s.top) / scale;
    if (el.classList.contains('prop')) { const p = ART.PROPS[el.dataset.kind]; cy = parseFloat(el.dataset.y) - p.h / 2; cx = parseFloat(el.dataset.x); const sh = layerShift(el); cx += sh[0]; cy += sh[1]; }
    return [cx, cy];
  }
  function layerShift(el) { // parallax/scale of the layer the element sits in
    const layer = el.closest('.layer'); if (!layer) return [0, 0];
    const r = layer.getBoundingClientRect(), s = stage.getBoundingClientRect();
    const k = r.width / scale / W; // layer scale
    const ox = (r.left - s.left) / scale, oy = (r.top - s.top) / scale;
    const x = parseFloat(el.dataset.x), y = parseFloat(el.dataset.y);
    return [ox + x * k - x, oy + y * k - y];
  }
  function isOver(el, x, y) { const [cx, cy] = centerOf(el); const r = el.getBoundingClientRect(); const w = r.width / scale / 2 + 20, h = r.height / scale / 2 + 20; return Math.abs(x - cx) < w && Math.abs(y - cy) < h; }
  function div(cls, html = '') { const d = document.createElement('div'); d.className = cls; d.innerHTML = html; return d; }
  function place(el, x, y) { el.style.left = x + 'px'; el.style.top = y + 'px'; el.dataset.x = x; el.dataset.y = y; }

  // ---------------------------------------------------------------- sound
  const SFX = (() => {
    let ctx = null, master = null;
    function ac() {
      if (!ctx) { const C = window.AudioContext || window.webkitAudioContext; if (!C) return null; ctx = new C(); master = ctx.createGain(); master.gain.value = 0.5; master.connect(ctx.destination); }
      if (ctx.state === 'suspended') ctx.resume();
      return ctx;
    }
    function env(g, t, a, d, peak) { g.gain.setValueAtTime(0.0001, t); g.gain.exponentialRampToValueAtTime(peak, t + a); g.gain.exponentialRampToValueAtTime(0.0001, t + a + d); }
    function tone({ type = 'sine', f0 = 440, f1 = null, t = 0, dur = 0.2, peak = 0.3, filter = null, q = 1, vib = 0, vibf = 6 }) {
      const c = ac(); if (!c || S.muted) return; const t0 = c.currentTime + t;
      const o = c.createOscillator(); o.type = type; o.frequency.setValueAtTime(f0, t0); if (f1) o.frequency.exponentialRampToValueAtTime(f1, t0 + dur);
      const g = c.createGain(); env(g, t0, Math.min(0.03, dur / 4), dur, peak);
      let node = o;
      if (filter) { const fl = c.createBiquadFilter(); fl.type = filter[0]; fl.frequency.value = filter[1]; fl.Q.value = q; o.connect(fl); node = fl; }
      if (vib) { const l = c.createOscillator(); l.frequency.value = vibf; const lg = c.createGain(); lg.gain.value = vib; l.connect(lg); lg.connect(o.frequency); l.start(t0); l.stop(t0 + dur + 0.1); }
      node.connect(g); g.connect(master); o.start(t0); o.stop(t0 + dur + 0.1);
    }
    function noise({ t = 0, dur = 0.2, peak = 0.2, filter = ['bandpass', 1500], q = 1, f1 = null }) {
      const c = ac(); if (!c || S.muted) return; const t0 = c.currentTime + t;
      const len = Math.ceil(c.sampleRate * (dur + 0.05)); const b = c.createBuffer(1, len, c.sampleRate); const d = b.getChannelData(0);
      for (let i = 0; i < len; i++) d[i] = Math.random() * 2 - 1;
      const s = c.createBufferSource(); s.buffer = b; const fl = c.createBiquadFilter(); fl.type = filter[0]; fl.frequency.setValueAtTime(filter[1], t0);
      if (f1) fl.frequency.exponentialRampToValueAtTime(f1, t0 + dur); fl.Q.value = q;
      const g = c.createGain(); env(g, t0, 0.01, dur, peak); s.connect(fl); fl.connect(g); g.connect(master); s.start(t0); s.stop(t0 + dur + 0.05);
    }
    const api = {
      ac,
      jingle() { [0, 0.07, 0.14, 0.24, 0.31].forEach((t, i) => { tone({ f0: 2093 + (i % 3) * 310, dur: 0.18, t, peak: 0.08 }); noise({ t, dur: 0.08, peak: 0.05, filter: ['highpass', 6000] }); }); },
      pop() { tone({ f0: 300, f1: 900, dur: 0.09, peak: 0.25 }); },
      sparkle() { [0, 0.06, 0.12, 0.18].forEach((t, i) => tone({ f0: 1400 + i * 300, dur: 0.12, t, peak: 0.07 })); },
      chime(n) { const notes = [523, 587, 659, 784, 880, 1047]; tone({ f0: notes[Math.min(n, 5)], dur: 0.35, peak: 0.18, type: 'triangle' }); },
      yay() { [523, 659, 784, 1047].forEach((f, i) => tone({ f0: f, dur: 0.25, t: i * 0.09, peak: 0.14, type: 'triangle' })); },
      boing() { tone({ f0: 200, f1: 520, dur: 0.18, peak: 0.2 }); tone({ f0: 520, f1: 260, t: 0.18, dur: 0.2, peak: 0.16 }); },
      whoosh() { noise({ dur: 0.35, peak: 0.1, filter: ['bandpass', 400], q: 0.8, f1: 2400 }); },
      crunch() { [0, 0.07, 0.14].forEach(t => noise({ t, dur: 0.05, peak: 0.2, filter: ['bandpass', 1800], q: 1.5 })); },
      splash() { noise({ dur: 0.4, peak: 0.18, filter: ['lowpass', 3000], f1: 400 }); },
      purr() { [0, 0.25, 0.5].forEach(t => tone({ type: 'sawtooth', f0: 70, dur: 0.2, t, peak: 0.07, filter: ['lowpass', 300] })); },
      brush() { noise({ dur: 0.12, peak: 0.05, filter: ['bandpass', 3000], q: 0.7 }); },
      voice(id) {
        const v = {
          pip() { tone({ type: 'sawtooth', f0: 520, f1: 360, dur: 0.14, peak: 0.22, filter: ['bandpass', 1100], q: 3 }); tone({ type: 'sawtooth', f0: 500, f1: 340, t: 0.18, dur: 0.16, peak: 0.22, filter: ['bandpass', 1100], q: 3 }); },
          fern() { [0, 0.2].forEach((t, i) => tone({ type: 'square', f0: 170 - i * 25, dur: 0.13, t, peak: 0.16, filter: ['lowpass', 900], vib: 60, vibf: 38 })); },
          tully() { [0, 0.1, 0.2].forEach((t, i) => tone({ f0: 260 + i * 60, f1: 640 + i * 80, t, dur: 0.07, peak: 0.25 })); },
          olive() { tone({ f0: 420, f1: 400, dur: 0.3, peak: 0.3, vib: 7, vibf: 5 }); tone({ f0: 370, f1: 350, t: 0.42, dur: 0.38, peak: 0.3, vib: 7, vibf: 5 }); },
          bo() { [0, 0.18].forEach(t => { tone({ f0: 110, f1: 55, t, dur: 0.12, peak: 0.5 }); noise({ t, dur: 0.06, peak: 0.12, filter: ['lowpass', 500] }); }); },
          hazel() { [0, 0.12, 0.24, 0.36].forEach(t => noise({ t, dur: 0.06, peak: 0.18, filter: ['bandpass', 2200], q: 2 })); },
          luna() { tone({ type: 'triangle', f0: 480, f1: 820, dur: 0.45, peak: 0.25, vib: 10, vibf: 6, filter: ['lowpass', 2000] }); tone({ type: 'triangle', f0: 820, f1: 560, t: 0.45, dur: 0.5, peak: 0.22, vib: 10, vibf: 6, filter: ['lowpass', 2000] }); },
          dot() { tone({ type: 'triangle', f0: 240, f1: 260, dur: 0.2, peak: 0.12, filter: ['lowpass', 900], vib: 30, vibf: 34 }); tone({ type: 'triangle', f0: 240, f1: 260, t: 0.26, dur: 0.2, peak: 0.12, filter: ['lowpass', 900], vib: 30, vibf: 34 }); },
          pebble() { tone({ f0: 1150, f1: 1600, dur: 0.08, peak: 0.11 }); tone({ f0: 1150, f1: 1600, t: 0.15, dur: 0.08, peak: 0.11 }); },
          otto() { tone({ f0: 560, f1: 1050, dur: 0.11, peak: 0.16 }); tone({ f0: 700, f1: 1280, t: 0.15, dur: 0.12, peak: 0.16 }); },
          ember() { tone({ type: 'triangle', f0: 620, f1: 900, dur: 0.09, peak: 0.18, filter: ['lowpass', 2400] }); tone({ type: 'triangle', f0: 620, f1: 900, t: 0.18, dur: 0.09, peak: 0.18, filter: ['lowpass', 2400] }); },
          nell() { tone({ f0: 1800, f1: 2300, dur: 0.1, peak: 0.09 }); tone({ f0: 2100, t: 0.16, dur: 0.06, peak: 0.09 }); tone({ f0: 1900, t: 0.24, dur: 0.06, peak: 0.09 }); tone({ f0: 2200, t: 0.32, dur: 0.06, peak: 0.09 }); },
          clover() { tone({ type: 'sawtooth', f0: 340, f1: 319.6, dur: 0.18, peak: 0.14, filter: ['lowpass', 1100], vib: 18, vibf: 9 }); tone({ type: 'sawtooth', f0: 320, f1: 300.8, t: 0.26, dur: 0.36, peak: 0.14, filter: ['lowpass', 1100], vib: 18, vibf: 9 }); },
          bramble() { tone({ type: 'triangle', f0: 150, f1: 140, dur: 0.22, peak: 0.2, filter: ['lowpass', 600], vib: 7, vibf: 8 }); tone({ type: 'triangle', f0: 150, f1: 215, t: 0.26, dur: 0.34, peak: 0.2, filter: ['lowpass', 600], vib: 7, vibf: 8 }); },
          skip() { noise({ dur: 0.03, peak: 0.16, filter: ['bandpass', 2600], q: 4 }); tone({ f0: 1300, dur: 0.05, peak: 0.08 }); noise({ t: 0.17, dur: 0.03, peak: 0.16, filter: ['bandpass', 1900], q: 4 }); tone({ f0: 950, t: 0.17, dur: 0.05, peak: 0.08 }); },
          gus() { noise({ dur: 0.26, peak: 0.4, filter: ['lowpass', 500], f1: 1500 }); noise({ t: 0.34, dur: 0.26, peak: 0.4, filter: ['lowpass', 500], f1: 1500 }); },
          finn() { tone({ type: 'triangle', f0: 430, f1: 300, dur: 0.12, peak: 0.2, filter: ['lowpass', 1500] }); tone({ type: 'triangle', f0: 430, f1: 300, t: 0.24, dur: 0.12, peak: 0.2, filter: ['lowpass', 1500] }); },
          maple() { tone({ type: 'triangle', f0: 1050, dur: 0.04, peak: 0.11 }); tone({ type: 'triangle', f0: 1250, t: 0.085, dur: 0.04, peak: 0.11 }); tone({ type: 'triangle', f0: 1050, t: 0.17, dur: 0.04, peak: 0.11 }); tone({ type: 'triangle', f0: 1250, t: 0.255, dur: 0.04, peak: 0.11 }); tone({ type: 'triangle', f0: 1050, t: 0.34, dur: 0.04, peak: 0.11 }); tone({ type: 'triangle', f0: 1250, t: 0.425, dur: 0.04, peak: 0.11 }); },
          willow() { noise({ dur: 0.09, peak: 0.12, filter: ['lowpass', 900] }); tone({ f0: 230, f1: 170, dur: 0.09, peak: 0.12 }); noise({ t: 0.22, dur: 0.09, peak: 0.12, filter: ['lowpass', 900] }); tone({ f0: 230, f1: 170, t: 0.22, dur: 0.09, peak: 0.12 }); },
          matt() { api.jingle(); }, misha() { api.jingle(); },
        }[id];
        v && v();
      },
      volume(v) { if (master) master.gain.value = v; },
    };
    return api;
  })();

  // ---------------------------------------------------------------- voice (read-aloud with word timing)
  const VOICE = (() => {
    let voice = null;
    function pick() {
      const vs = ('speechSynthesis' in window && speechSynthesis.getVoices()) || [];
      voice = vs.find(v => /Samantha|Karen|Moira|Tessa|Ava/i.test(v.name) && /^en/i.test(v.lang)) ||
        vs.find(v => /^en[-_]US/i.test(v.lang) && /Google|Natural|Enhanced|Premium/i.test(v.name)) || vs.find(v => /^en/i.test(v.lang)) || null;
    }
    if ('speechSynthesis' in window) { pick(); speechSynthesis.onvoiceschanged = pick; }

    // Fetch the pre-rendered clip manifest once at startup; missing/invalid JSON means no clips.
    const clipsP = (typeof fetch === 'function' ? fetch('voice/manifest.json') : Promise.resolve(null))
      .then(r => (r && r.ok ? r.json() : null))
      .then(m => (m && m.clips && typeof m.clips === 'object' ? m.clips : {}))
      .catch(() => ({}));

    // Single Audio element so one tap unlocks all subsequent clips on iPad Safari.
    const audio = typeof Audio === 'function' ? new Audio() : null;
    if (audio) {
      document.addEventListener('pointerdown', () => {
        try {
          if (audio.paused) {
            const p = audio.play();
            if (p && p.catch) p.catch(() => {});
            audio.pause();
          }
        } catch (e) { /* ignore */ }
      }, { once: true, capture: true });
    }

    let seq = 0, cancelCurrent = null;

    function stop() {
      seq++;
      if ('speechSynthesis' in window) speechSynthesis.cancel();
      if (audio) audio.pause();
      if (cancelCurrent) cancelCurrent();
    }

    function say(text, { onWord = null, token = S.token } = {}) {
      if (token !== S.token) return Promise.resolve();
      stop();
      const mySeq = ++seq;
      const isCurrent = () => mySeq === seq && token === S.token;
      return new Promise(resolve => {
        const words = text.split(/\s+/).filter(Boolean);
        const rate = S.story && S.story.mode === 'bedtime' ? 0.82 : 1;
        let done = false, cleanup = null;
        const finish = () => {
          if (done) return;
          done = true;
          if (cleanup) { const fn = cleanup; cleanup = null; fn(); }
          if (cancelCurrent === finish) cancelCurrent = null;
          onWord && onWord(-1);
          resolve();
        };
        cancelCurrent = finish;

        const timed = () => {
          let i = 0;
          const step = () => {
            if (done) return; if (!isCurrent()) return finish();
            if (i < words.length) { onWord && onWord(i); const w = words[i++]; setTimeout(step, (250 + w.length * 22) / rate / SPEED * (DEMO ? 0.85 : 1)); }
            else setTimeout(finish, 200 / SPEED);
          };
          step();
        };

        const sayNoClip = () => {
          if (done || !isCurrent()) return finish();
          if (!voice || S.muted || DEMO || SHOT) return timed();
          speechSynthesis.cancel();
          const u = new SpeechSynthesisUtterance(text);
          u.voice = voice; u.lang = voice.lang; u.rate = 0.9 * rate; u.pitch = 1.1;
          const starts = []; let pos = 0;
          for (const w of words) { const i = text.indexOf(w, pos); starts.push(i); pos = i + w.length; }
          let boundary = false;
          u.onboundary = e => { if (e.name && e.name !== 'word') return; boundary = true; let wi = 0; for (let k = 0; k < starts.length; k++) if (starts[k] <= e.charIndex) wi = k; onWord && onWord(wi); };
          u.onend = finish; u.onerror = finish;
          speechSynthesis.speak(u);
          setTimeout(() => { if (!boundary && !done && isCurrent()) { let i = 0; const st = () => { if (done || !isCurrent()) return; if (i < words.length) { onWord && onWord(i++); setTimeout(st, 380 / rate); } }; st(); } }, 700);
          setTimeout(finish, 2500 + words.length * 650 / rate);
        };

        const playClip = entry => {
          const timings = Array.isArray(entry.words) ? entry.words : [];
          const bedtime = S.story && S.story.mode === 'bedtime';
          const clipRate = bedtime && String(entry.file).startsWith('common/') ? 0.85 : 1.0;
          let active = true, rafId = 0, lastWord = -1;
          const cleanupClip = () => {
            active = false;
            if (rafId) { cancelAnimationFrame(rafId); rafId = 0; }
            audio.removeEventListener('ended', onEnded);
            audio.removeEventListener('error', onError);
          };
          const fallback = () => {
            if (!active || done || !isCurrent()) return;
            cleanupClip();
            cleanup = null;
            sayNoClip();
          };
          const onEnded = () => { if (active && !done) finish(); };
          const onError = () => fallback();
          const tick = () => {
            if (!active || done) return;
            if (!isCurrent()) { audio.pause(); return finish(); }
            const t = audio.currentTime;
            for (let i = 0; i < timings.length; i++) {
              const w = timings[i];
              if (t >= w[0] && t < w[1]) {
                if (i !== lastWord) { lastWord = i; onWord && onWord(i); }
                break;
              }
            }
            rafId = requestAnimationFrame(tick);
          };
          cleanup = () => { cleanupClip(); audio.pause(); };
          audio.addEventListener('ended', onEnded);
          audio.addEventListener('error', onError);
          audio.defaultPlaybackRate = clipRate;
          audio.src = 'voice/' + entry.file;
          audio.playbackRate = clipRate;
          const p = audio.play();
          if (p && p.catch) p.catch(() => fallback());
          rafId = requestAnimationFrame(tick);
        };

        if (S.muted || DEMO || SHOT) return sayNoClip();
        clipsP.then(clips => {
          if (done || !isCurrent()) return finish();
          const entry = clips[String(text || '').trim().replace(/\s+/g, ' ')];
          if (!entry || !entry.file || !audio) return sayNoClip();
          playClip(entry);
        });
      });
    }

    return { say, stop };
  })();

  // ---------------------------------------------------------------- scene
  function makeFriend(id, pose, x, y, scarf) {
    const svg = scarf ? GIVEN.dress(ART.friendSVG(id), id, ART.PAINT[scarf.color] || ART.PAINT.red) : ART.friendSVG(id);
    const el = div(`friend f-${id} pose-${pose}`, `<div class="fpop"><div class="fwrap"><div class="flook">${svg}</div></div></div>`);
    el.dataset.who = id; el._pose = pose; el.style.setProperty('--s', ART.FRIENDS[id].scale);
    if (x != null) { place(el, x, y); face(el, id, x); }
    el.addEventListener('pointerdown', e => onDown(e, el, 'friend', id));
    return el;
  }
  function face(el, id, x) { const f = ART.FRIENDS[id].faces; el.classList.toggle('mirror', (f === 'left' && x < 560) || (f === 'right' && x > 620)); }
  function setPose(el, pose, temporary) { el.classList.remove('pose-happy', 'pose-sleepy', 'pose-worried'); el.classList.add('pose-' + pose); if (!temporary) el._pose = pose; }
  function makeProp(kind, x, y) {
    const c = S.mem.color && S.mem.color[kind];
    const el = div(`prop p-${kind}`, `<div class="pp">${ART.propSVG(kind, c ? ART.PAINT[c] : undefined)}</div>`);
    el.dataset.kind = kind; place(el, x, y);
    if (kind === 'snowman') {
      const m = S.mem.snowman || {};
      el.classList.toggle('has-nose', !!m.nose); el.classList.toggle('has-scarf', !!m.scarf);
      if (m.scarfColor) paint(el, m.scarfColor, '.sm-scarf');
    }
    if (kind === 'lantern' && S.mem.lanternDim) el.classList.add('dim');
    el.addEventListener('pointerdown', e => onDown(e, el, 'prop', kind));
    return el;
  }
  function paint(el, color, sel = '.paint') { $$(sel, el).forEach(p => p.setAttribute('fill', ART.PAINT[color] || color)); }

  function renderScene(page) {
    const sc = page.scene, set = ART.SETTINGS[sc.setting], time = sc.time, h = page.help || {};
    stage.dataset.time = time; stage.classList.toggle('indoors', !!ART.SETTINGS[sc.setting].indoors);
    const [top, bot] = set.sky[time] || Object.values(set.sky)[0];
    L.sky.style.background = `linear-gradient(${top}, ${bot} 60%)`;
    for (const n of ['sky', 'props', 'emit', 'friends', 'fx']) L[n].innerHTML = '';
    if (set.clouds && time === 'day') {
      [[470, 186, 0.85, 64], [770, 262, 0.6, 80]].forEach(([x, y, s, d]) => {
        const c = div('cloud', `<svg viewBox="-80 -60 160 100" width="${160 * s}" height="${100 * s}">${ART.cloud(0, 0, 1)}</svg>`); place(c, x, y); c.style.animationDuration = d + 's'; L.sky.append(c);
      });
    }
    const cel = set.celestial[time];
    if (cel) {
      const el = div('celestial ' + cel[0], cel[0] === 'sun' ? ART.SUN : ART.MOON); place(el, cel[1], cel[2]);
      el.addEventListener('pointerdown', e => { e.preventDefault(); SFX.ac(); el.classList.add('bliss'); SFX.sparkle(); sparkleAt(cel[1], cel[2], 5); setTimeout(() => el.classList.remove('bliss'), 1500); });
      (time === 'night' ? L.emit : L.sky).append(el);
    }
    if (time === 'night' && !set.indoors) for (let i = 0; i < 28; i++) { const t = div('twinkle'); place(t, (i * 137 + 40) % 1180, 16 + (i * 71) % 300); t.style.animationDelay = (i % 7) * 0.4 + 's'; L.sky.append(t); }
    const rnd = (i, k) => { const v = Math.sin(i * 12.9898 + k * 78.233) * 43758.5453; return v - Math.floor(v); };
    if (set.snow) for (let i = 0; i < 34; i++) { const f = div('flake'); f.style.left = (rnd(i, 1) * 1180).toFixed(0) + 'px'; f.style.animationDuration = (7 + rnd(i, 2) * 5).toFixed(1) + 's'; f.style.animationDelay = -(rnd(i, 3) * 12).toFixed(1) + 's'; f.style.width = f.style.height = (5 + rnd(i, 4) * 6).toFixed(0) + 'px'; L.emit.prepend(f); }
    L.far.innerHTML = `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${ART.backdrop(set, 'far', time)}</svg>`;
    L.mid.innerHTML = `<svg class="bg" viewBox="0 0 1180 820" width="1180" height="820">${ART.backdrop(set, 'mid', time)}</svg>`;
    if (set.windowGlow) $$('.window', L.mid).forEach(w => w.setAttribute('fill', time === 'night' ? '#FFE27A' : '#FFD56B'));
    L.tint.className = 'layer tint t-' + (set.indoors ? 'indoors' : time); // indoors (the burrow): the art is already lamp-lit

    const refs = { friends: {}, props: {} };
    const taken = new Set();
    // Given things (task 2190): what the path so far gave away is not on the ground; it is on the friend, or at its place.
    const given = GIVEN.stateFor(S.story, S.path.slice(0, -1).map(id => ({ id, color: S.pick[id] || null })), page, id => KIT.friends[id].name);
    const wornBy = id => given.things.filter(t => t.holder === id && ['worn', 'over', 'held'].includes(t.look));
    for (const pr of sc.props || []) {
      const zone = ART.ZONE_OF[pr.kind]; const zs = (set.zones[zone] && set.zones[zone].length ? set.zones[zone] : set.zones.ground);
      const slots = [...((set.prefer || {})[pr.kind] || []), ...zs];
      refs.props[pr.kind] = [];
      for (let i = 0; i < (pr.count || 1); i++) {
        const slot = slots.find(sl => !taken.has(sl.join())) || zs[i % zs.length]; taken.add(slot.join());
        const [x, y] = slot;
        if (i >= (given.limits[pr.kind] ?? Infinity)) continue; // the slot stays taken, so nothing else moves
        const el = makeProp(pr.kind, x, y);
        (zone === 'sky' || zone === 'air' ? L.emit : L.props).append(el);
        refs.props[pr.kind].push(el);
      }
    }
    for (const t of given.things.filter(t => t.look === 'stays')) {
      const place = (refs.props[t.holder] || [])[0]; if (!place) continue;
      const el = makeProp(t.kind, +place.dataset.x, +place.dataset.y - ART.PROPS[t.holder].h * GIVEN.STAYS_LIFT);
      if (t.color) paint(el, t.color);
      (ART.ZONE_OF[t.holder] === 'sky' || ART.ZONE_OF[t.holder] === 'air' ? L.emit : L.props).append(el);
      el.style.pointerEvents = 'none'; (refs.props[t.kind] = refs.props[t.kind] || []).push(el);
    }
    // A thing held in front of a friend, or lying over its feet.
    const withFriend = (el, id, x, y) => {
      for (const t of wornBy(id).filter(t => t.look !== 'worn')) {
        const item = makeProp(t.kind, x, y + 6); if (t.color) paint(item, t.color);
        const svg = $('svg', item); svg.style.transform = `scale(${t.look === 'over' ? GIVEN.OVER_SCALE : GIVEN.HELD_SCALE})`; svg.style.transformOrigin = '50% calc(100% - 40px)';
        item.style.pointerEvents = 'none'; item.classList.add('given-thing'); L.friends.append(item);
      }
    };
    for (const fr of sc.friends || []) {
      if (fr.spot === 'hidden') {
        const hideKind = (h.type === 'find' && h.target === fr.who && h.hide_in) || (sc.props || []).map(p => p.kind).find(k => KIT.props[k] && KIT.props[k].hide);
        const hp = refs.props[hideKind] && refs.props[hideKind][0];
        const [x, y] = hp ? [+hp.dataset.x, +hp.dataset.y] : set.spots.middle;
        const at = hp ? ART.peekAt(hideKind, fr.who, x, y) : { x: x + 10, y: y + 32 };
        const el = makeFriend(fr.who, fr.pose || 'happy', at.x, at.y, wornBy(fr.who).find(t => t.look === 'worn')); el.classList.add('hiding');
        el.dataset.hx = x + 10; // where `reveal` measures from
        if (hp) { // nothing of the friend shows below the prop's base (the box's feet line is 178 of 187)
          el.classList.toggle('mirror', at.mirror);
          el.style.clipPath = `inset(-100% -100% ${187 - 178 - (at.base - at.y) / ART.FRIENDS[fr.who].scale}px -100%)`;
        }
        L.props.insertBefore(el, hp || null); refs.friends[fr.who] = el; continue;
      }
      const [x, y] = set.spots[fr.spot] || set.spots.middle;
      const el = makeFriend(fr.who, fr.pose || 'happy', x, y, wornBy(fr.who).find(t => t.look === 'worn'));
      if (fr.spot === 'water') el.classList.add('in-water');
      if (fr.spot === 'tree') el.classList.add('in-tree');
      L.friends.append(el); refs.friends[fr.who] = el; withFriend(el, fr.who, x, y);
    }
    if (time === 'night' && set.windowGlow) { const g = div('halo'); place(g, set.windowGlow[0], set.windowGlow[1]); g.style.setProperty('--r', '230px'); L.emit.append(g); }
    for (const el of refs.props.lantern || []) { const g = div('halo'); place(g, +el.dataset.x, +el.dataset.y - 48); g.style.setProperty('--r', '230px'); if (S.mem.lanternDim) g.classList.add('dim'); L.emit.append(g); el._halo = g; }
    return refs;
  }

  // ---------------------------------------------------------------- parallax (pointer on desktop, tilt on tablets)
  let px = 0, py = 0;
  const DEPTH = { sky: 4, far: 10, mid: 17, props: 22, tint: 0, emit: 24, friends: 28, fx: 28 };
  function parallax() { for (const n in DEPTH) L[n].style.transform = `translate(${(-px * DEPTH[n]).toFixed(1)}px, ${(-py * DEPTH[n] * 0.35).toFixed(1)}px) scale(1.04)`; }
  stage.addEventListener('pointermove', e => { if (DEMO || SHOT || G) return; const [x, y] = toStage(e.clientX, e.clientY); px = x / W - 0.5; py = y / H - 0.5; parallax(); });
  addEventListener('deviceorientation', e => { if (e.gamma == null || DEMO) return; px = Math.max(-1, Math.min(1, e.gamma / 25)) * 0.5; py = Math.max(-1, Math.min(1, (e.beta - 45) / 25)) * 0.3; parallax(); });

  // ---------------------------------------------------------------- touch
  let G = null;
  function onDown(e, el, kind, id) {
    if (G) return; e.preventDefault(); e.stopPropagation(); SFX.ac();
    const [x, y] = toStage(e.clientX, e.clientY);
    G = { el, kind, id, x0: x, y0: y, x, y, lx: x, ly: y, moved: 0, held: false };
    G.holdTimer = setTimeout(() => { if (G && G.moved < 14 && G.kind === 'friend') { G.held = true; pet(G.el, G.id); } }, 520);
    if (S.help && S.help.onDown) S.help.onDown(G);
  }
  addEventListener('pointermove', e => {
    if (!G) return; const [x, y] = toStage(e.clientX, e.clientY);
    const d = Math.hypot(x - G.lx, y - G.ly); G.moved += d; G.x = x; G.y = y;
    if (G.moved > 14) clearTimeout(G.holdTimer);
    if (S.help && S.help.onMove) S.help.onMove(G, d);
    G.lx = x; G.ly = y;
  });
  addEventListener('pointerup', () => {
    if (!G) return; clearTimeout(G.holdTimer); const g = G; G = null;
    if (S.help && S.help.onUp && S.help.onUp(g)) return;
    if (g.held) { g.el.classList.remove('bliss'); return; }
    if (g.moved < 16) {
      if (S.help && S.help.onTap && S.help.onTap(g)) return;
      if (g.kind === 'friend') react(g.el, g.id); else poke(g.el, g.id);
    }
  });

  // ---------------------------------------------------------------- reactions
  const MOVES = {
    hop: [[0, 0, 1, 1], [0, 0, 1.1, 0.88, 0.15], [0, -70, 0.93, 1.08, 0.45], [0, 0, 1.08, 0.92, 0.8], [0, 0, 1, 1]],
    bighop: [[0, 0, 1, 1], [0, 0, 1.15, 0.85, 0.15], [0, -120, 0.9, 1.12, 0.45], [0, 0, 1.12, 0.88, 0.8], [0, 0, 1, 1]],
    hop2: [[0, 0, 1, 1], [0, -55, 0.95, 1.06, 0.22], [0, 0, 1.06, 0.94, 0.42], [0, -45, 0.95, 1.06, 0.66], [0, 0, 1.05, 0.95, 0.86], [0, 0, 1, 1]],
    jump: [[0, 0, 1, 1], [0, 0, 1.1, 0.9, 0.15], [0, -90, 0.95, 1.06, 0.45], [0, 0, 1.06, 0.94, 0.8], [0, 0, 1, 1]],
    bob: [[0, 0, 1, 1], [0, -16, 1, 1, 0.25], [0, 0, 1, 1, 0.5], [0, -12, 1, 1, 0.75], [0, 0, 1, 1]],
  };
  function animMove(el, name) {
    const w = $('.fwrap', el);
    if (MOVES[name]) return w.animate(MOVES[name].map(([x, y, sx, sy, o]) => Object.assign({ transform: `translate(${x}px,${y}px) scale(${sx},${sy})` }, o != null ? { offset: o } : {})), { duration: 700, easing: 'ease-out' });
    if (name === 'waddle' || name === 'wiggle') return w.animate([{ transform: 'rotate(0)' }, { transform: 'rotate(-9deg)' }, { transform: 'rotate(9deg)' }, { transform: 'rotate(-7deg)' }, { transform: 'rotate(5deg)' }, { transform: 'rotate(0)' }], { duration: 700 });
    if (name === 'roll') return w.animate([{ transform: 'translateY(0) rotate(0)' }, { transform: 'translateY(-40px) rotate(-180deg)', offset: 0.5 }, { transform: 'translateY(0) rotate(-360deg)' }], { duration: 800, easing: 'ease-in-out' });
    if (name === 'headspin') { const hd = $('.head', el); hd && hd.animate([{ transform: 'rotate(0)' }, { transform: 'rotate(360deg)' }], { duration: 900, easing: 'ease-in-out' }); return animMove(el, 'flap'); }
    if (name === 'flap') { ['.wing-l, .flipper-l', '.wing-r, .flipper-r'].forEach((s, i) => { const wg = $(s, el); wg && wg.animate([{ transform: 'rotate(0)' }, { transform: `rotate(${i ? -40 : 40}deg)` }, { transform: 'rotate(0)' }], { duration: 230, iterations: 3 }); }); return animMove(el, 'hop'); }
    if (name === 'howl') { const hd = $('.head', el); hd && hd.animate([{ transform: 'rotate(0)' }, { transform: 'rotate(-16deg) translateY(-6px)', offset: 0.25 }, { transform: 'rotate(-16deg) translateY(-6px)', offset: 0.8 }, { transform: 'rotate(0)' }], { duration: 1100 }); return animMove(el, 'wag'); }
    if (name === 'wag') { const t = $('.tail', el); t && t.animate([{ transform: 'rotate(0)' }, { transform: 'rotate(18deg)' }, { transform: 'rotate(-10deg)' }, { transform: 'rotate(0)' }], { duration: 300, iterations: 4 }); return w.animate([{ transform: 'translateY(0)' }, { transform: 'translateY(-10px)' }, { transform: 'translateY(0)' }], { duration: 500 }); }
    return animMove(el, 'hop');
  }
  function react(el, id, big, word) {
    const now = Date.now(); el._taps = (el._taps || []).filter(t => now - t < 8000);
    if (el._resting) { zzz(el); return; }
    el._taps.push(now);
    if (el._taps.length > 5 && !big) { // never a noise button: a little rest after lots of taps
      el._resting = true; el._taps = []; setPose(el, 'sleepy', true); zzz(el); SFX.purr();
      setTimeout(() => { el._resting = false; setPose(el, el._pose || 'happy'); }, 2600); return;
    }
    SFX.voice(id); bubble(el, word || KIT.friends[id].sound, big);
    if (el._pose === 'worried' && big) setPose(el, 'happy');
    const moves = ART.FRIENDS[id].moves; animMove(el, moves[el._taps.length % moves.length]);
    if (id === 'matt' || id === 'misha') sparkleAround(el, 5);
  }
  function pet(el, id) { el.classList.add('bliss'); hearts(el, 4); SFX.purr(); setTimeout(() => el.classList.remove('bliss'), 1500); }
  function poke(el, kind, strong) {
    const pp = $('.pp', el); SFX[{ bell: 'jingle', cookie: 'crunch', apple: 'pop', berry: 'pop', stone: 'splash', 'lily-pad': 'splash', puddle: 'splash', shell: 'sparkle', lamp: 'sparkle', kite: 'whoosh', gift: 'sparkle', star: 'sparkle', lantern: 'sparkle', snowman: 'boing', firefly: 'sparkle' }[kind] || 'boing']();
    pp.animate([{ transform: 'scale(1) rotate(0)' }, { transform: 'scale(1.15,.88) rotate(-6deg)' }, { transform: 'scale(.95,1.08) rotate(5deg)' }, { transform: 'scale(1) rotate(0)' }], { duration: 520, easing: 'ease-out' });
    if (kind === 'lantern' && strong) { const dim = !el.classList.contains('dim'); el.classList.toggle('dim', dim); el._halo && el._halo.classList.toggle('dim', dim); S.mem.lanternDim = dim; }
    if (strong) sparkleAround(el, 6);
  }

  // ---------------------------------------------------------------- fx
  function fxAt(el, x, y) { place(el, x, y); L.fx.append(el); setTimeout(() => el.remove(), 1700); return el; }
  function topOf(el) { const r = el.getBoundingClientRect(), s = stage.getBoundingClientRect(); return [(r.left + r.width / 2 - s.left) / scale, (r.top - s.top) / scale + 30]; }
  function bubble(el, text, big) { const [x, y] = topOf(el); fxAt(div('bubble' + (big ? ' big' : ''), esc(text)), x, y); }
  const HEART = '<svg viewBox="0 0 32 30" width="34" height="32"><path d="M16 29 C4 20 0 13 0 8 C0 3 4 0 8.5 0 C12 0 14.5 2 16 5 C17.5 2 20 0 23.5 0 C28 0 32 3 32 8 C32 13 28 20 16 29Z" fill="#FF5C8A" stroke="#fff" stroke-width="2.5"/></svg>';
  const SPARK = '<svg viewBox="-13 -13 26 26" width="26" height="26"><path d="M0 -13 L3 -3 L13 0 L3 3 L0 13 L-3 3 L-13 0 L-3 -3Z" fill="#FFE45C" stroke="#fff" stroke-width="1.5"/></svg>';
  function hearts(el, n) { const [x, y] = topOf(el); for (let i = 0; i < n; i++) { const h = fxAt(div('heart', HEART), x - 40 + i * 26, y + 10 - (i % 2) * 14); h.style.setProperty('--dx', (i - n / 2) * 14 + 'px'); h.style.animationDelay = i * 0.12 + 's'; } }
  function sparkleAt(x, y, n = 1) { for (let i = 0; i < n; i++) { const s = fxAt(div('spark', SPARK), x + (Math.random() - 0.5) * 60, y + (Math.random() - 0.5) * 50); s.style.setProperty('--dx', (Math.random() - 0.5) * 60 + 'px'); } }
  function sparkleAround(el, n) { const [x, y] = centerOf(el); sparkleAt(x, y, n); }
  function zzz(el) { const [x, y] = topOf(el); ['z', 'Z', 'Z'].forEach((z, i) => { const d = fxAt(div('zz', z), x + 20 + i * 18, y + 10 - i * 12); d.style.animationDelay = i * 0.25 + 's'; d.style.fontSize = 24 + i * 8 + 'px'; }); }
  function numberAt(el, n) { const [x, y] = topOf(el); const d = div('num', String(n)); place(d, x, y - 26); L.fx.append(d); return d; }

  // ---------------------------------------------------------------- finger (hints, auto-help, demo)
  const finger = $('#finger'); finger.innerHTML = ART.HAND;
  function fingerTo(x, y, ms = 600) {
    return new Promise(res => {
      const x0 = parseFloat(finger.style.left), y0 = parseFloat(finger.style.top);
      const sx = isFinite(x0) && x0 > -100 ? x0 : x + 140, sy = isFinite(y0) && y0 > -100 ? y0 : y + 160;
      finger.style.left = x + 'px'; finger.style.top = y + 'px';
      finger.animate([{ left: sx + 'px', top: sy + 'px' }, { left: x + 'px', top: y + 'px' }], { duration: ms / SPEED, easing: 'cubic-bezier(.4,.1,.3,1)' }).onfinish = res;
    });
  }
  async function fingerTap(el, keep) { const [x, y] = centerOf(el); finger.classList.add('show'); await fingerTo(x, y); finger.classList.add('press'); await sleep(170); finger.classList.remove('press'); await sleep(140); if (!keep) finger.classList.remove('show'); }
  function hideFinger() { finger.classList.remove('show', 'press'); }
  async function fingerPath(points, ms, onStep) {
    finger.classList.add('show'); await fingerTo(points[0][0], points[0][1]); finger.classList.add('press');
    const seg = ms / (points.length - 1);
    for (let i = 1; i < points.length; i++) {
      const [ax, ay] = points[i - 1], [bx, by] = points[i]; const t0 = performance.now();
      await new Promise(res => { const f = () => { const t = Math.min(1, (performance.now() - t0) / (seg / SPEED)); const x = ax + (bx - ax) * t, y = ay + (by - ay) * t; finger.style.left = x + 'px'; finger.style.top = y + 'px'; onStep && onStep(x, y); t < 1 ? requestAnimationFrame(f) : res(); }; f(); });
    }
    finger.classList.remove('press'); await sleep(150); finger.classList.remove('show');
  }

  // ---------------------------------------------------------------- help moments
  const NUMBERS = ['', 'One!', 'Two!', 'Three!', 'Four!', 'Five!'];
  const ref = (refs, x) => refs.friends[x] || (refs.props[x] && refs.props[x][0]);
  const HELPS = {
    tap(ctx) {
      const tg = ctx.h.target, el = ref(ctx.refs, tg), isF = !!ctx.refs.friends[tg];
      const doIt = () => { isF ? react(el, tg, true) : poke(el, tg, true); done(ctx); };
      return { targets: [el], onTap(g) { if (g.el === el) { doIt(); return true; } }, async auto() { await fingerTap(el); doIt(); } };
    },
    say(ctx) {
      const tg = ctx.h.target, el = ctx.refs.friends[tg];
      const doIt = () => { react(el, tg, true, ctx.h.line); done(ctx); };
      return { targets: [el], onTap(g) { if (g.el === el) { doIt(); return true; } }, async auto() { await fingerTap(el); doIt(); } };
    },
    find(ctx) {
      const who = ctx.h.target, fEl = ctx.refs.friends[who], hide = ctx.refs.props[ctx.h.hide_in][0];
      const doIt = () => { poke(hide, ctx.h.hide_in); reveal(fEl, who); done(ctx); };
      return { targets: [hide], onTap(g) { if (g.el === hide || g.el === fEl) { doIt(); return true; } }, async auto() { await fingerTap(hide); doIt(); } };
    },
    count(ctx) {
      const els = ctx.refs.props[ctx.h.kind]; let n = 0;
      const hit = el => { if (el._counted) return; el._counted = true; el.classList.add('counted'); n++; numberAt(el, n); SFX.chime(n); poke(el, ctx.h.kind); if (n === els.length) setTimeout(() => done(ctx), 600 / SPEED); };
      return { targets: els, onTap(g) { if (els.includes(g.el)) { hit(g.el); return true; } }, async auto() { for (const el of els) { if (!el._counted && !ctx.done) { await fingerTap(el, true); hit(el); await sleep(250); } } hideFinger(); } };
    },
    rub(ctx) {
      const tg = ctx.h.target, el = ref(ctx.refs, tg), isF = !!ctx.refs.friends[tg]; let dist = 0, last = 0;
      const ring = div('ring', `<svg viewBox="0 0 120 120" width="120" height="120"><circle cx="60" cy="60" r="50" fill="none" stroke="rgba(255,255,255,.6)" stroke-width="10"/><circle class="rp" cx="60" cy="60" r="50" fill="none" stroke="#FFD54A" stroke-width="10" stroke-linecap="round" stroke-dasharray="314" stroke-dashoffset="314" transform="rotate(-90 60 60)"/></svg>`);
      const progress = (d, x, y) => {
        if (ctx.done) return; dist += d;
        if (!ring.isConnected) { const [cx, cy] = topOf(el); place(ring, cx, cy - 40); L.fx.append(ring); }
        $('.rp', ring).setAttribute('stroke-dashoffset', String(314 * (1 - Math.min(1, dist / 650))));
        if (dist - last > 40) { last = dist; sparkleAt(x, y, 1); SFX.brush(); }
        if (dist >= 650) complete();
      };
      const complete = () => {
        ring.remove();
        if (isF) { el.classList.add('bliss'); hearts(el, 3); SFX.purr(); const bed = S.story.mode === 'bedtime'; setTimeout(() => { el.classList.remove('bliss'); if (bed) { setPose(el, 'sleepy'); zzz(el); } }, 1300); }
        else poke(el, tg, true);
        done(ctx);
      };
      return {
        targets: [el],
        onDown(g) { g.rub = g.el === el || isOver(el, g.x, g.y); },
        onMove(g, d) { if (g.rub || isOver(el, g.x, g.y)) { g.rub = true; progress(d, g.x, g.y); } },
        onUp(g) { return g.rub && g.moved > 16; },
        onTap(g) { if (g.el === el) { sparkleAround(el, 2); return true; } },
        async auto() { const [x, y] = centerOf(el); const pts = [[x - 55, y]]; for (let i = 0; i < 8; i++) pts.push([x + (i % 2 ? -55 : 55), y + (i % 3) * 10 - 10]); await fingerPath(pts, 1700, (() => { let lx = pts[0][0], ly = pts[0][1]; return (fx, fy) => { progress(Math.hypot(fx - lx, fy - ly), fx, fy); lx = fx; ly = fy; }; })()); if (!ctx.done) complete(); },
        cleanup() { ring.remove(); },
      };
    },
    drag(ctx) {
      const item = ctx.refs.props[ctx.h.item][0], to = ref(ctx.refs, ctx.h.to);
      const home = [+item.dataset.x, +item.dataset.y]; let off = [0, 0];
      const near = () => { const [ix, iy] = centerOf(item), [tx, ty] = centerOf(to); return Math.hypot(ix - tx, iy - ty) < 160; };
      return {
        targets: [item], extra: [to],
        onDown(g) { if (g.el === item) { g.drag = true; item.classList.add('dragging'); L.fx.append(item); off = [+item.dataset.x - g.x0, +item.dataset.y - g.y0]; SFX.pop(); } },
        onMove(g) { if (g.drag) place(item, g.x + off[0], g.y + off[1]); },
        onUp(g) {
          if (!g.drag) return false; item.classList.remove('dragging');
          if (near()) { attach(item, to, ctx); done(ctx); }
          else { item.animate([{ left: item.style.left, top: item.style.top }, { left: home[0] + 'px', top: home[1] + 'px' }], { duration: 350, easing: 'cubic-bezier(.3,1.4,.5,1)' }); place(item, ...home); }
          return true;
        },
        async auto() {
          const [sx, sy] = centerOf(item), [tx, ty] = centerOf(to); L.fx.append(item);
          const ox = +item.dataset.x - sx, oy = +item.dataset.y - sy;
          await fingerPath([[sx, sy], [(sx + tx) / 2, Math.min(sy, ty) - 80], [tx, ty]], 1300, (x, y) => place(item, x + ox, y + oy));
          if (!ctx.done) { attach(item, to, ctx); done(ctx); }
        },
      };
    },
    color(ctx) {
      const kind = ctx.h.target, el = ctx.refs.props[kind][0];
      const pal = div('palette'); const [cx, cy] = centerOf(el); place(pal, Math.min(1040, Math.max(140, cx)), Math.max(150, cy - ART.PROPS[kind].h / 2 - 66));
      ctx.h.options.forEach(c => { const d = div('dot'); d.style.background = ART.PAINT[c] || c; d.dataset.c = c; pal.append(d); });
      L.fx.append(pal);
      const pick = c => {
        if (ctx.done) return; paint(el, c); (S.mem.color = S.mem.color || {})[kind] = c; ctx.picked = c; S.pick[ctx.page.id] = c;
        if (kind === 'scarf') { S.mem.snowman = Object.assign(S.mem.snowman || {}, { scarf: true, scarfColor: c }); (ctx.refs.props.snowman || []).forEach(sm => { sm.classList.add('has-scarf'); paint(sm, c, '.sm-scarf'); }); }
        sparkleAround(el, 6); SFX.sparkle(); pal.remove(); done(ctx);
      };
      pal.addEventListener('pointerdown', e => { const d = e.target.closest('.dot'); if (d) { e.preventDefault(); e.stopPropagation(); SFX.ac(); pick(d.dataset.c); } });
      return { targets: [...pal.children], async auto() { const d = pal.children[DEMO ? 1 : 0] || pal.children[0]; await fingerTap(d); pick(d.dataset.c); }, cleanup() { pal.remove(); } };
    },
    choose(ctx) {
      const box = div('choices');
      ctx.h.options.forEach((o, i) => { const c = div('choice', `<div class="portrait">${ART.friendSVG(o.who, true)}</div><div class="clabel">${esc(fill(o.label))}</div>`); c.dataset.i = i; box.append(c); });
      stage.append(box); requestAnimationFrame(() => box.classList.add('in'));
      const pick = i => {
        if (ctx.done || box.classList.contains('chosen')) return;
        box.children[i].classList.add('picked'); box.classList.add('chosen'); SFX.yay(); SFX.voice(ctx.h.options[i].who); S.choices.push(i);
        setTimeout(() => { box.remove(); done(ctx, ctx.h.options[i].next); }, 1100 / SPEED);
      };
      box.addEventListener('pointerdown', e => { const c = e.target.closest('.choice'); if (c) { SFX.ac(); pick(+c.dataset.i); } });
      return { targets: [...box.children], async auto() { const i = DEMO ? (CHOICES[S.choices.length] ?? 0) : 0; await fingerTap(box.children[i]); pick(i); }, cleanup() { box.remove(); } };
    },
  };

  function attach(item, to, ctx) {
    const kind = item.dataset.kind, tk = to.dataset.kind, isF = to.classList.contains('friend');
    const [tx, ty] = centerOf(to);
    if (tk === 'snowman' && (kind === 'carrot' || kind === 'scarf')) {
      const m = S.mem.snowman = S.mem.snowman || {};
      if (kind === 'carrot') { m.nose = true; to.classList.add('has-nose'); }
      else { m.scarf = true; m.scarfColor = (S.mem.color && S.mem.color.scarf) || m.scarfColor || 'red'; paint(to, m.scarfColor, '.sm-scarf'); to.classList.add('has-scarf'); }
      item.remove(); SFX.boing(); sparkleAround(to, 8); return;
    }
    if (isF && GIVEN.FOOD.includes(kind)) {
      item.animate([{ transform: 'translate(-50%,calc(-100% + 40px)) scale(1)' }, { transform: 'translate(-50%,calc(-100% + 40px)) scale(0)' }], { duration: 400, fill: 'forwards' });
      setTimeout(() => item.remove(), 420); SFX.crunch(); bubble(to, 'Yum!', true); hearts(to, 3); return;
    }
    if (isF && kind === 'blanket') {
      place(item, +to.dataset.x, +to.dataset.y + 4); item.style.zIndex = 3; L.friends.append(item);
      if (S.story.mode === 'bedtime') { setPose(to, 'sleepy'); zzz(to); } hearts(to, 2); SFX.purr(); return;
    }
    // default: the item settles next to the target
    const nx = (to.dataset.x ? +to.dataset.x : tx) + (isF ? 70 : 60), ny = to.dataset.y ? +to.dataset.y : ty + 40;
    place(item, nx, ny); L.props.append(item);
    if (kind === 'lantern' && item._halo) place(item._halo, nx, ny - 48);
    SFX.sparkle(); sparkleAround(item, 6); if (isF) hearts(to, 2);
  }

  function reveal(el, who) {
    const set = ART.SETTINGS[S.page.scene.setting];
    const taken = new Set((S.page.scene.friends || []).filter(f => f.spot !== 'hidden').map(f => f.spot));
    const free = Object.keys(set.spots).filter(k => !taken.has(k) && !['water', 'tree', 'hilltop', 'rock', 'bed'].includes(k));
    const x0 = +el.dataset.x, y0 = +el.dataset.y, hx = +el.dataset.hx;
    let [x, y] = [hx + 90, y0 + 16];
    if (free.length) { free.sort((a, b) => Math.abs(set.spots[a][0] - hx) - Math.abs(set.spots[b][0] - hx)); [x, y] = set.spots[free[0]]; }
    el.classList.remove('hiding'); el.style.clipPath = ''; L.friends.append(el);
    el.animate([{ left: x0 + 'px', top: y0 + 'px' }, { left: (x0 + x) / 2 + 'px', top: Math.min(y0, y) - 110 + 'px', offset: 0.5 }, { left: x + 'px', top: y + 'px' }], { duration: 650, easing: 'ease-in-out' });
    place(el, x, y); face(el, who, x); SFX.voice(who);
    setTimeout(() => bubble(el, 'Peekaboo!', true), 300);
  }

  function done(ctx, next) {
    if (ctx.done) return; ctx.done = true; clearTimeout(ctx.hintT); clearTimeout(ctx.autoT); clearHint(); hideFinger(); S.help = null;
    afterHelp(ctx, next);
  }
  function hint(ctx) {
    if (ctx.done) return;
    const size = el => { if (el.dataset.kind) { const p = ART.PROPS[el.dataset.kind]; return [p.w + 34, p.h + 34]; } const r = el.getBoundingClientRect(); return [r.width / scale * 0.82, r.height / scale * 0.86]; };
    for (const el of [...ctx.targets, ...(ctx.extra || [])]) {
      if (el.classList.contains('choice') || el.classList.contains('dot')) { el.classList.add('hinted'); continue; }
      const [w, hh] = size(el); el.style.setProperty('--gw', Math.max(70, w) + 'px'); el.style.setProperty('--gh', Math.max(60, hh) + 'px'); el.classList.add('glow');
    }
    if (ctx.h.type === 'choose') return;
    if (!SHOT) (async () => { for (let i = 0; i < 2 && !ctx.done; i++) { const t = ctx.targets.find(e => !e._counted) || ctx.targets[0]; await fingerTap(t); await sleep(500); } })();
    else { // static hint for screenshots: the hand points at the target from the side, never over it or the text
      const t = ctx.targets[0]; const [x, yy] = centerOf(t); const [w, hh] = size(t);
      const low = yy > 520; finger.querySelector('svg').style.transform = low ? 'rotate(-62deg)' : '';
      finger.style.left = x + w * (low ? 0.5 : 0.34) + 'px'; finger.style.top = yy + (low ? -hh * 0.05 : hh * 0.22) + 'px'; finger.classList.add('show');
    }
  }
  function clearHint() { $$('.glow, .hinted').forEach(e => e.classList.remove('glow', 'hinted')); }

  // ---------------------------------------------------------------- page flow
  function setCard(text) { $('#card .text').innerHTML = text.split(/(\s+)/).map(w => /^\s+$/.test(w) ? w : `<span class="w">${esc(w)}</span>`).join(''); }
  function hilite(i) { $$('#card .w').forEach((w, k) => w.classList.toggle('on', k === i)); }
  function banner(text, mode) {
    const b = $('#banner');
    if (!text) { b.className = 'hidden'; return; }
    b.className = mode; $('.btext', b).textContent = text;
    $('.bicon', b).innerHTML = mode === 'after' ? SPARK.replace('width="26" height="26"', 'width="34" height="34"') : ART.HAND;
  }
  function showNext(on) { $('#card .next').classList.toggle('show', !!on); }

  async function startStory(id) {
    const story = BYID[id]; S.story = story; S.path = []; S.pick = {}; S.choices = []; S.mem = {};
    S.mem.snowman = snowmanStart(story);
    stage.classList.toggle('bedtime', story.mode === 'bedtime');
    stage.classList.toggle('family', story.pack === 'family');
    $('#card .badge').textContent = 'Family pack · ' + CHILD;
    SFX.volume(story.mode === 'bedtime' ? 0.3 : 0.5);
    showScreen(null);
    await goTo(story.start);
  }
  async function goTo(pid) {
    const tok = ++S.token; VOICE.stop(); clearHint(); hideFinger(); showNext(false);
    if (S.help) { S.help.cleanup && S.help.cleanup(); clearTimeout(S.help.hintT); clearTimeout(S.help.autoT); S.help = null; }
    const page = S.story.pages.find(p => p.id === pid); S.page = page; S.path.push(pid);
    if (!SHOT && $('#scene').classList.contains('live')) { $('#scene').classList.add('out'); SFX.whoosh(); await sleep(300); $('#scene').classList.remove('out'); }
    if (tok !== S.token) return;
    banner(''); setCard(fill(page.text)); $('#card').classList.remove('away');
    S.refs = renderScene(page);
    const sc = $('#scene'); sc.classList.add('live'); sc.classList.remove('pop');
    if (!SHOT) { void sc.offsetWidth; sc.classList.add('pop'); await sleep(800); }
    if (tok !== S.token) return;
    if (SHOT) { banner(fill(page.help.prompt), 'prompt'); const ctx = beginHelp(page); if (Q.get('hint') !== '0') hint(ctx); return; }
    await VOICE.say(fill(page.text), { onWord: hilite, token: tok });
    if (tok !== S.token) return;
    await sleep(250);
    banner(fill(page.help.prompt), 'prompt');
    const ctx = beginHelp(page);
    await VOICE.say(fill(page.help.prompt), { token: tok });
    if (DEMO && tok === S.token && !ctx.done) { await sleep(600); if (!ctx.done) ctx.auto(); }
  }
  function beginHelp(page) {
    const ctx = { h: page.help, page, refs: S.refs, done: false, targets: [] };
    Object.assign(ctx, HELPS[page.help.type](ctx));
    S.help = ctx;
    if (!DEMO && !SHOT) {
      ctx.hintT = setTimeout(() => hint(ctx), 5500);
      ctx.autoT = setTimeout(async () => { if (ctx.done) return; banner("Let's do it together!", 'prompt'); await VOICE.say("Let's do it together!"); if (!ctx.done) ctx.auto(); }, 16000);
    }
    return ctx;
  }
  async function afterHelp(ctx, next) {
    const tok = S.token;
    if (ctx.h.type === 'choose') return goTo(next);
    const after = fill(ctx.h.after).split('{color}').join(ctx.picked || '');
    banner(after, 'after');
    await VOICE.say(after, { token: tok });
    if (tok !== S.token) return;
    if (ctx.page.end) { await sleep(900); if (tok === S.token) showEnd(); return; }
    showNext(true);
    if (DEMO) { await sleep(700); if (tok === S.token) goTo(ctx.page.next); }
  }

  // ---------------------------------------------------------------- screens
  function showScreen(id) {
    $$('.screen').forEach(s => s.classList.toggle('show', s.id === id));
    stage.classList.toggle('in-home', id === 'home' || id === 'friends' || id === 'end');
    if (id) { VOICE.stop(); S.token++; banner(''); hideFinger(); }
  }
  function allPaths(story) {
    const by = Object.fromEntries(story.pages.map(p => [p.id, p])); const out = [];
    const walk = (id, sig) => { const p = by[id]; if (p.help.type === 'choose') p.help.options.forEach((o, i) => walk(o.next, sig + i)); else if (p.end) out.push(sig); else walk(p.next, sig); };
    walk(story.start, ''); return out;
  }
  function snowmanStart(story) { // the nose / scarf appear when the child adds them, if the story has that moment
    const hs = story.pages.map(p => p.help || {});
    return { nose: !hs.some(h => h.type === 'drag' && h.item === 'carrot' && h.to === 'snowman'),
      scarf: !hs.some(h => (h.type === 'drag' && h.item === 'scarf' && h.to === 'snowman') || (h.type === 'color' && h.target === 'scarf')) };
  }
  function useText(mode) {
    STORIES = mode === 'draft' && DATA.drafts ? DATA.drafts : DATA.stories; BYID = Object.fromEntries(STORIES.map(s => [s.id, s]));
    $$('#proto [data-text]').forEach(b => b.classList.toggle('on', b.dataset.text === mode)); buildHome();
  }
  function tomorrowFriend(story) { return ['luna', 'hazel', 'olive', 'pip', 'bo', 'fern', 'tully'].find(f => !story.cast.includes(f)) || 'pip'; }
  function showEnd() {
    const story = S.story, sig = S.choices.join(''), paths = allPaths(story);
    let found = [sig];
    if (!DEMO && !SHOT) { try { const k = 'ks-found-' + story.id; found = [...new Set([...(JSON.parse(localStorage.getItem(k) || '[]')), sig])]; localStorage.setItem(k, JSON.stringify(found)); } catch (e) { /* storage off */ } }
    const bed = story.mode === 'bedtime';
    const cast = story.cast.slice(0, 4);
    const e = $('#end'); e.classList.remove('sleep');
    $('.theend', e).textContent = bed ? `Good night, ${KIT.friends[cast[0]].name}!` : (story.pack === 'family' ? `The End · Merry Christmas, ${CHILD}!` : 'The End');
    const row = $('.row', e); row.innerHTML = ''; cast.forEach(id => { const f = makeFriend(id, bed && id === cast[0] ? 'sleepy' : 'happy'); row.append(f); });
    $('.paths', e).innerHTML = `You found ${found.length} of ${paths.length} ways this story can go <span class="paws">${paths.map(p => `<i class="${found.includes(p) ? 'on' : ''}"></i>`).join('')}</span>`;
    const tf = tomorrowFriend(story);
    $('.tomorrow .silhouette', e).innerHTML = ART.friendSVG(tf) + '<div class="qm">?</div>';
    showScreen('end'); $('#card').classList.add('away'); SFX.yay();
    if (bed && !SHOT) setTimeout(() => e.classList.add('sleep'), 3500 / SPEED);
  }
  function buildHome() {
    const h = $('#home');
    $('.title', h).innerHTML = 'Pop-Up Pals'.split('').map((c, i) => `<span style="animation-delay:${-i * 0.15}s">${c === ' ' ? '&nbsp;' : esc(c)}</span>`).join('');
    $('.hills', h).innerHTML = `<svg viewBox="0 0 1180 820" width="1180" height="820"><path d="M0 560 C200 500 380 520 560 548 C760 578 940 500 1180 520 L1180 820 L0 820Z" fill="#A9DB8E"/><path d="M0 640 C220 600 420 620 620 640 C820 660 1000 610 1180 630 L1180 820 L0 820Z" fill="#8BD06F"/>${ART.cloud(150, 130, 0.8)}${ART.cloud(980, 120, 0.7)}${ART.cloud(400, 210, 0.45)}</svg>`;
    const today = STORIES[0];
    const gift = $('.gift', h);
    gift.innerHTML = `<svg class="box" viewBox="-130 -230 260 250" width="260" height="250" overflow="visible">
      <rect x="-90" y="-120" width="180" height="130" rx="14" fill="#FF6B6B"/><rect x="-18" y="-120" width="36" height="130" fill="#FFD54A"/>
      <g class="lid"><rect x="-104" y="-150" width="208" height="40" rx="12" fill="#FF8787"/><rect x="-18" y="-150" width="36" height="40" fill="#FFD54A"/>
      <path d="M0 -150 C-40 -200 -86 -176 -52 -150Z M0 -150 C40 -200 86 -176 52 -150Z" fill="#FFD54A"/><circle cx="0" cy="-152" r="12" fill="#F4B400"/></g></svg><div class="glabel">Today's story</div>`;
    gift.onpointerdown = async e => {
      e.preventDefault(); SFX.ac(); if (gift.classList.contains('open')) return; gift.classList.add('open'); SFX.yay();
      const [x, y] = [590, 250]; for (let i = 0; i < 14; i++) { const s = div('spark', SPARK); place(s, x + (Math.random() - 0.5) * 240, y + (Math.random() - 0.5) * 120); s.style.setProperty('--dx', (Math.random() - 0.5) * 120 + 'px'); s.style.position = 'absolute'; s.style.animation = 'rise 1.3s ease-out forwards'; h.append(s); setTimeout(() => s.remove(), 1500); }
      await sleep(900); gift.classList.remove('open'); startStory(today.id);
    };
    $('.books', h).innerHTML = STORIES.slice(1).map((s, i) => `<div class="book" data-id="${s.id}" style="background:${s.pack === 'family' ? '#2A9D8F' : s.mode === 'bedtime' ? '#6A5ACD' : '#4D96FF'}">
        ${s.pack === 'family' ? '<span class="tag" style="background:#E63946">Family</span>' : s.mode === 'bedtime' ? '<span class="tag" style="background:#FFB703;color:#3b2f2f">Bedtime</span>' : ''}
        <div class="bp">${ART.friendSVG(s.cast[0], true)}</div><div class="bt">${esc(fill(s.title))}</div></div>`).join('');
    $$('.book', h).forEach(b => b.onpointerdown = e => { e.preventDefault(); SFX.ac(); SFX.pop(); startStory(b.dataset.id); });
    $('.tomorrow', h).innerHTML = `<div class="silhouette" style="width:170px;height:176px;margin:0 auto;position:relative">${ART.friendSVG(tomorrowFriend(today))}<div class="qm">?</div></div><div class="tlabel">Who's coming<br>tomorrow?</div>`;
    $('.friendsbtn', h).innerHTML = `<svg viewBox="0 0 170 150" width="170" height="150"><path d="M10 30 Q85 10 85 30 Q85 10 160 30 L160 135 Q85 115 85 135 Q85 115 10 135Z" fill="#FFD54A" stroke="#E8A317" stroke-width="5"/><path d="M85 30 V135" stroke="#E8A317" stroke-width="4"/>
      <g transform="translate(48 120) scale(.34)">${ART.FRIENDS.bo.draw()}</g><g transform="translate(122 120) scale(.32)">${ART.FRIENDS.luna.draw()}</g></svg><div class="flabel">Animal Friends</div>`;
    $('.friendsbtn', h).onpointerdown = e => { e.preventDefault(); SFX.ac(); SFX.pop(); showScreen('friends'); };
    const grid = $('#friends .grid');
    grid.innerHTML = '';
    Object.keys(KIT.friends).forEach(id => {
      const cell = div('cell'); const f = makeFriend(id, 'happy'); cell.append(f);
      cell.insertAdjacentHTML('beforeend', `<div class="nm">${esc(KIT.friends[id].name)}</div>${(KIT.friends[id].packs || []).includes('public') ? '' : '<div class="fam">Family</div>'}`);
      grid.append(cell);
    });
    grid.insertAdjacentHTML('beforeend', '<div class="cell more"><div class="q">?</div><div class="nm">New friends<br>coming soon</div></div>');
  }

  // ---------------------------------------------------------------- controls
  function setLook(l) {
    S.look = l; stage.classList.remove('look-paper', 'look-flat', 'look-water'); stage.classList.add('look-' + l);
    $$('#proto [data-look]').forEach(b => b.classList.toggle('on', b.dataset.look === l));
    try { localStorage.setItem('ks-look', l); } catch (e) { /* ignore */ }
  }
  $$('#proto [data-look]').forEach(b => b.onclick = () => setLook(b.dataset.look));
  $$('#proto [data-text]').forEach(b => b.onclick = () => { useText(b.dataset.text); if (S.story && BYID[S.story.id] && $('#scene').classList.contains('live') && !$('.screen.show')) startStory(S.story.id); });
  $('#proto .mute').onclick = () => { S.muted = !S.muted; $('#proto .mute').textContent = S.muted ? 'Sound off' : 'Sound on'; if (S.muted) VOICE.stop(); };
  $('#hud .home').onpointerdown = e => { e.preventDefault(); showScreen('home'); };
  $('#hud .lock').onpointerdown = e => { e.preventDefault(); const b = $('#banner'); banner('Grown-ups: hold for 3 seconds', 'prompt'); setTimeout(() => { if ($('.btext', b).textContent.startsWith('Grown-ups')) banner(''); }, 2200); };
  $('#card .next').onpointerdown = e => { e.preventDefault(); SFX.ac(); if (S.page && S.page.next && $('#card .next').classList.contains('show')) goTo(S.page.next); };
  $('#card .speak').onpointerdown = e => { e.preventDefault(); SFX.ac(); if (S.page) VOICE.say(fill(S.page.text), { onWord: hilite }); };
  $('#friends .back').onpointerdown = e => { e.preventDefault(); showScreen('home'); };
  $('#end .again').onpointerdown = e => { e.preventDefault(); startStory(S.story.id); };
  $('#end .home').onpointerdown = e => { e.preventDefault(); showScreen('home'); };

  // ---------------------------------------------------------------- boot
  let saved = null; try { saved = localStorage.getItem('ks-look'); } catch (e) { /* ignore */ }
  setLook(Q.get('look') || saved || 'paper');
  useText(Q.get('text') === 'draft' ? 'draft' : 'edited');
  if (SHOT) {
    stage.classList.add('noanim');
    const scr = Q.get('screen');
    if (scr === 'home' || scr === 'friends') showScreen(scr);
    else {
      const story = BYID[Q.get('story')] || STORIES[0];
      S.story = story; S.mem = {}; S.pick = {}; stage.classList.toggle('bedtime', story.mode === 'bedtime'); stage.classList.toggle('family', story.pack === 'family');
      $('#card .badge').textContent = 'Family pack · ' + CHILD;
      S.mem.snowman = snowmanStart(story); if (Q.has('nose')) S.mem.snowman.nose = Q.get('nose') === '1'; if (Q.has('scarf')) { S.mem.snowman.scarf = true; S.mem.snowman.scarfColor = Q.get('scarf'); }
      if (scr === 'end') { S.choices = [0, 0]; S.page = story.pages[story.pages.length - 1]; S.refs = renderScene(S.page); $('#scene').classList.add('live'); setCard(fill(S.page.text)); showEnd(); }
      else { // a single page, as the child would see it after the shortest way here (given things included)
        const pid = Q.get('page') || story.start, tr = GIVEN.trailTo(story, pid);
        S.path = tr.map(t => t.id); tr.forEach(t => { if (t.color) S.pick[t.id] = t.color; }); goTo(pid);
      }
    }
  } else if (DEMO) {
    showScreen('home');
    (async () => {
      await sleep(1500);
      if (DEMO === STORIES[0].id) { await fingerTap($('#home .gift svg')); $('#home .gift').dispatchEvent(new PointerEvent('pointerdown')); }
      else { const b = $(`#home .book[data-id="${DEMO}"]`); await fingerTap(b); startStory(DEMO); }
    })();
  } else showScreen('home');
  window.KS = { startStory, goTo, S, setLook };
})();
