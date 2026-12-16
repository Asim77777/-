import React from 'react';
import {AbsoluteFill, OffthreadVideo, staticFile, useCurrentFrame, spring, interpolate, Easing} from 'remotion';
import WORDS from './words.json';

export const FPS = 30;
const CYAN = '#7DF9FF';
const ORANGE = '#B8460B';
const RED = '#FF1A1A';
const f = (s) => Math.round(s * FPS);
const clamp = {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'};

// ---------- themes ----------
const THEMES = {
  light: {bg: '#F2EFE8', ink: '#121212', sub: 'rgba(18,18,18,.55)', chip: '#FFFFFF', chipInk: '#121212', line: 'rgba(18,18,18,.12)', accent: ORANGE, glow: false, punch: 0.035},
  dark: {bg: '#070B10', ink: '#F4F7F8', sub: 'rgba(244,247,248,.55)', chip: '#0F1922', chipInk: '#F4F7F8', line: 'rgba(125,249,255,.14)', accent: CYAN, glow: true, punch: 0.06},
  overlay: {bg: '#000', ink: '#FFFFFF', sub: 'rgba(255,255,255,.75)', chip: 'rgba(8,14,20,.78)', chipInk: '#FFFFFF', line: 'rgba(125,249,255,.2)', accent: CYAN, glow: true, punch: 0.1},
};

// caption look (matches the channel's burned-in subtitles)
const cap = (size, emph = false) => ({
  fontFamily: 'Karantina', fontWeight: 700, fontSize: size, lineHeight: 0.95,
  color: emph ? '#0A0A0A' : CYAN,
  WebkitTextStroke: `${Math.round(size * 0.1)}px ${ORANGE}`,
  paintOrder: 'stroke fill',
  textShadow: `0 0 ${Math.round(size * 0.22)}px rgba(125,249,255,.85)`,
});

const useSpring = (frame, at, cfg = {}) =>
  spring({frame: frame - at, fps: FPS, config: {damping: 13, stiffness: 170, mass: 0.7, ...cfg}});

const win = (frame, a, b, fade = 6) =>
  interpolate(frame, [f(a), f(a) + fade, f(b) - fade, f(b)], [0, 1, 1, 0], clamp);

// ---------- video layout ----------
const MODES = {
  full: {s: 1, x: 540, y: 960, r: 0},
  cardLow: {s: 0.56, x: 540, y: 1110, r: 44},
  cardHigh: {s: 0.56, x: 540, y: 790, r: 44},
  cardMid: {s: 0.46, x: 540, y: 1135, r: 44},
  cardStamp: {s: 0.52, x: 540, y: 830, r: 44},
  pip: {s: 0.22, x: 220, y: 1290, r: 26},
};
const EDITORIAL_KEYS = [
  [0, 'full'], [6.25, 'cardLow'], [10.95, 'cardHigh'], [18.75, 'pip'], [28.62, 'cardMid'],
  [34.02, 'cardStamp'], [38.6, 'pip'], [41.74, 'cardLow'], [48.72, 'pip'],
];
const PUNCH = [4.2, 9.66, 13.7, 16.54, 20.04, 23.36, 29.78, 31.74, 33.44, 34.5, 42.14, 44.44, 50.0, 51.42];
const SHAKE = [29.78, 31.74, 34.5, 37.16, 37.6, 37.94, 38.14];

const layoutAt = (frame, variant) => {
  if (variant === 'overlay') return MODES.full;
  let i = 0;
  for (let k = 0; k < EDITORIAL_KEYS.length; k++) if (frame >= f(EDITORIAL_KEYS[k][0])) i = k;
  const cur = MODES[EDITORIAL_KEYS[i][1]];
  const prev = i > 0 ? MODES[EDITORIAL_KEYS[i - 1][1]] : cur;
  const p = spring({frame: frame - f(EDITORIAL_KEYS[i][0]), fps: FPS, config: {damping: 18, stiffness: 140, mass: 0.8}});
  const L = (a, b) => a + (b - a) * p;
  return {s: L(prev.s, cur.s), x: L(prev.x, cur.x), y: L(prev.y, cur.y), r: L(prev.r, cur.r)};
};

const punchAt = (frame, amt) => {
  let z = 0;
  for (const t of PUNCH) {
    const d = frame - f(t);
    if (d >= 0 && d < 22) z = Math.max(z, d < 4 ? (d / 4) * amt : amt * Math.exp(-(d - 4) / 6));
  }
  return z;
};
const shakeAt = (frame, amt) => {
  let x = 0, y = 0, r = 0;
  for (const t of SHAKE) {
    const d = frame - f(t);
    if (d >= 0 && d < 9) {
      const k = (1 - d / 9) * amt;
      x += Math.sin(d * 2.7 + t) * 14 * k; y += Math.cos(d * 3.1 + t) * 10 * k; r += Math.sin(d * 2.2) * 0.8 * k;
    }
  }
  return {x, y, r};
};

const Video = ({frame, variant, th}) => {
  const L = layoutAt(frame, variant);
  const z = punchAt(frame, th.punch);
  const sh = shakeAt(frame, variant === 'light' ? 0.5 : 1);
  const w = 1080 * L.s, h = 1920 * L.s;
  const framed = variant !== 'overlay' && frame >= f(10.95) && frame < f(18.75); // polaroid look in "picture" scene
  const pol = framed ? interpolate(frame, [f(10.95), f(11.4)], [0, 1], clamp) : 0;
  return (
    <div style={{position: 'absolute', left: L.x - w / 2 + sh.x, top: L.y - h / 2 + sh.y, width: w, height: h,
      transform: `scale(${1 + (variant === 'overlay' ? 0 : z * 0.5)}) rotate(${sh.r}deg)`,
      borderRadius: L.r, overflow: 'hidden',
      boxShadow: L.s < 1 ? `0 30px 80px rgba(0,0,0,${th === THEMES.dark ? 0.6 : 0.25})${th.glow ? ', 0 0 0 2px rgba(125,249,255,.35)' : ''}` : 'none',
      outline: pol ? `${16 * pol}px solid ${th === THEMES.dark ? '#E9F3F4' : '#FFFFFF'}` : 'none'}}>
      <div style={{position: 'absolute', inset: 0, transform: `scale(${1 + (variant === 'overlay' ? z : z * 0.5)})`}}>
        <OffthreadVideo src={staticFile('src.mp4')} style={{width: w, height: h}} />
      </div>
    </div>
  );
};

// ---------- small building blocks ----------
const Label = ({children, th, style}) => (
  <div style={{fontFamily: 'Heebo', fontWeight: 600, fontSize: 24, letterSpacing: '0.14em', color: th.sub, direction: 'rtl', ...style}}>{children}</div>
);

const Chip = ({frame, at, num, text, th, style, rot = 0}) => {
  const p = useSpring(frame, f(at));
  if (frame < f(at)) return null;
  return (
    <div style={{position: 'absolute', direction: 'rtl', background: th.chip, color: th.chipInk, borderRadius: 14,
      padding: '12px 18px', boxShadow: '0 10px 30px rgba(0,0,0,.18)', border: th.glow ? '1.5px solid rgba(125,249,255,.5)' : 'none',
      transform: `translateY(${(1 - p) * 30}px) scale(${0.7 + 0.3 * p}) rotate(${rot}deg)`, opacity: p, ...style}}>
      <div style={{fontFamily: 'Heebo', fontWeight: 700, fontSize: 18, letterSpacing: '0.12em', color: ORANGE}}>{num}</div>
      <div style={{fontFamily: 'Heebo', fontWeight: 800, fontSize: 30}}>{text}</div>
    </div>
  );
};

// word reveal for headlines
const Word = ({frame, at, children, style}) => {
  const p = useSpring(frame, f(at), {damping: 14});
  return (
    <span style={{display: 'inline-block', opacity: frame < f(at) ? 0 : p, transform: `translateY(${(1 - p) * 40}px)`, ...style}}>{children}</span>
  );
};
const headInk = (th, size) => ({fontFamily: 'Karantina', fontWeight: 700, fontSize: size, color: th.ink, lineHeight: 0.92});
const headAcc = (th, size) => th.glow ? cap(size) : {fontFamily: 'Karantina', fontWeight: 700, fontSize: size, color: ORANGE, lineHeight: 0.92};

// own captions, shown when the video is small (pip)
const KEYWORDS = new Set(['טוב,', 'מקבל', 'מהמעשה', 'תדבר', 'המעשה', 'טובה', 'רעה', 'אתם,', 'אתם.']);
const PHRASES = (() => {
  const out = []; let cur = [];
  WORDS.forEach((w, i) => {
    cur.push({...w, i});
    if (/[,.?]$/.test(w.w) || cur.length >= 3) { out.push(cur); cur = []; }
  });
  if (cur.length) out.push(cur);
  return out.map((ws, k) => ({ws, a: ws[0].s, b: k + 1 < out.length ? Math.min(out[k + 1][0].s, ws[ws.length - 1].e + 0.6) : ws[ws.length - 1].e + 0.6}));
})();
const Captions = ({frame, y = 1000}) => {
  const t = frame / FPS;
  const ph = PHRASES.find((p) => t >= p.a && t < p.b);
  if (!ph) return null;
  return (
    <div style={{position: 'absolute', top: y, left: 40, right: 40, textAlign: 'center', direction: 'rtl'}}>
      {ph.ws.map((w) => {
        const p = useSpring(frame, f(w.s), {damping: 11, stiffness: 220});
        const shown = t >= w.s - 0.02;
        const active = t >= w.s && t < w.e + 0.1;
        return (
          <span key={w.i} style={{display: 'inline-block', margin: '0 10px', opacity: shown ? 1 : 0.0,
            transform: `scale(${shown ? 0.6 + 0.4 * p + (active ? 0.08 : 0) : 0.6})`, ...cap(118, KEYWORDS.has(w.w))}}>{w.w}</span>
        );
      })}
    </div>
  );
};

// ---------- scenes ----------
const S0 = ({frame, th}) => {
  const o = win(frame, 0, 6.3);
  const sec = Math.floor(frame / FPS);
  const B = (st) => <div style={{position: 'absolute', width: 70, height: 70, borderColor: '#fff', borderStyle: 'solid', borderWidth: 0, ...st}} />;
  return (
    <AbsoluteFill style={{opacity: o}}>
      {B({top: 200, right: 60, borderTopWidth: 6, borderRightWidth: 6})}
      {B({top: 200, left: 60, borderTopWidth: 6, borderLeftWidth: 6})}
      {B({top: 1450, right: 60, borderBottomWidth: 6, borderRightWidth: 6})}
      {B({top: 1450, left: 60, borderBottomWidth: 6, borderLeftWidth: 6})}
      <div style={{position: 'absolute', top: 290, right: 90, display: 'flex', gap: 12, alignItems: 'center', direction: 'rtl', fontFamily: 'Heebo', fontWeight: 700, fontSize: 28, color: '#fff', textShadow: '0 2px 8px rgba(0,0,0,.6)'}}>
        <div style={{width: 18, height: 18, borderRadius: 9, background: frame % 30 < 18 ? '#FF3B30' : 'transparent'}} />REC · שיעור מקורי
      </div>
      <div style={{position: 'absolute', top: 290, left: 90, fontFamily: 'Heebo', fontWeight: 600, fontSize: 26, color: '#fff', letterSpacing: '0.1em', textShadow: '0 2px 8px rgba(0,0,0,.6)'}}>00:00:0{sec}</div>
      <Chip frame={frame} at={4.2} num="01 · עוצמה" text="בצורה קיצונית" th={th} style={{top: 400, right: 80}} rot={-3} />
    </AbsoluteFill>
  );
};

const S1 = ({frame, th}) => {
  const o = win(frame, 6.25, 10.95);
  return (
    <AbsoluteFill style={{opacity: o, direction: 'rtl'}}>
      <Label th={th} style={{position: 'absolute', top: 215, right: 80}}>01 · מתן תורה</Label>
      <div style={{position: 'absolute', top: 260, right: 80, left: 80}}>
        <div><Word frame={frame} at={6.46} style={headInk(th, 170)}>ברגע&nbsp;</Word><Word frame={frame} at={7.24} style={headInk(th, 170)}>שהשם</Word></div>
        <div><Word frame={frame} at={8.4} style={headInk(th, 170)}>נתן&nbsp;</Word><Word frame={frame} at={9.16} style={headInk(th, 170)}>לנו&nbsp;</Word><Word frame={frame} at={9.66} style={headAcc(th, 170)}>תורה.</Word></div>
      </div>
      <Chip frame={frame} at={8.4} num="01 · נתינה" text="השם נותן" th={th} style={{top: 690, left: 50}} rot={-4} />
      <Chip frame={frame} at={9.66} num="02 · קבלה" text="לנו — תורה" th={th} style={{top: 900, right: 40}} rot={3} />
    </AbsoluteFill>
  );
};

const Particles = ({frame, at, th, n = 10}) => {
  const d = frame - f(at);
  if (d < 0 || d > 45) return null;
  return [...Array(n)].map((_, i) => {
    const a = (i / n) * Math.PI - Math.PI * 0.9;
    const dist = d * (9 + (i % 3) * 4);
    const o = interpolate(d, [0, 6, 45], [0, 1, 0], clamp);
    return <div key={i} style={{position: 'absolute', left: 820 + Math.cos(a) * dist * 0.4, top: 280 + Math.sin(a) * dist - d * 6,
      width: 16 - (i % 3) * 4, height: 16 - (i % 3) * 4, borderRadius: 20, background: i % 2 ? CYAN : ORANGE, opacity: o,
      boxShadow: `0 0 18px ${i % 2 ? CYAN : ORANGE}`}} />;
  });
};

const S2 = ({frame, th}) => {
  const o = win(frame, 10.95, 18.75);
  // the "figure" that leaves the picture
  const leave = (at) => {
    const d = frame - f(at);
    if (d < 0 || d > 40) return null;
    const p = interpolate(d, [0, 40], [0, 1], {...clamp, easing: Easing.in(Easing.cubic)});
    return <div style={{position: 'absolute', left: 700 + p * 420, top: 330 - p * 260, width: 120, height: 120, borderRadius: 60,
      border: `6px solid ${CYAN}`, boxShadow: `0 0 40px ${CYAN}`, opacity: 1 - p * 0.6, transform: `scale(${1 - p * 0.4})`}} />;
  };
  return (
    <AbsoluteFill style={{opacity: o, direction: 'rtl'}}>
      <Chip frame={frame} at={11.14} num="תמונה" text="20261216_הבחירה.mp4" th={th} style={{top: 215, right: 60}} rot={-3} />
      {leave(13.32)}{leave(16.22)}
      <Particles frame={frame} at={13.7} th={th} />
      <Particles frame={frame} at={16.54} th={th} n={14} />
      <Label th={th} style={{position: 'absolute', top: 1345, right: 80}}>02 · כביכול</Label>
      <div style={{position: 'absolute', top: 1385, right: 80, left: 80}}>
        <Word frame={frame} at={13.16} style={headInk(th, 150)}>הוא יצא&nbsp;</Word><Word frame={frame} at={13.7} style={headAcc(th, 150)}>מהתמונה.</Word>
      </div>
    </AbsoluteFill>
  );
};

const Check = ({frame, at, text, th, y, icon = '✓'}) => {
  const p = useSpring(frame, f(at));
  if (frame < f(at)) return null;
  return (
    <div style={{position: 'absolute', top: y, right: 80, display: 'flex', alignItems: 'center', gap: 22, direction: 'rtl',
      opacity: p, transform: `translateX(${(1 - p) * -40}px)`}}>
      <div style={{width: 58, height: 58, borderRadius: 29, background: ORANGE, color: '#fff', display: 'flex', alignItems: 'center', justifyContent: 'center',
        fontSize: 34, fontWeight: 800, fontFamily: 'Heebo', transform: `scale(${p})`, boxShadow: th.glow ? `0 0 20px ${CYAN}` : 'none'}}>{icon}</div>
      <div style={{fontFamily: 'Heebo', fontWeight: 800, fontSize: 52, color: th.ink}}>{text}</div>
    </div>
  );
};

const S3 = ({frame, th}) => {
  const o = win(frame, 18.75, 28.62);
  const line = interpolate(frame, [f(27.2), f(28.3)], [0, 1], clamp);
  return (
    <AbsoluteFill style={{opacity: o, direction: 'rtl'}}>
      <Label th={th} style={{position: 'absolute', top: 215, right: 80}}>03 · חשבון פשוט · מעשה ותוצאה</Label>
      <div style={{position: 'absolute', top: 255, right: 80}}>
        <Word frame={frame} at={19.02} style={headInk(th, 140)}>אתה עושה,&nbsp;</Word>
        <div><Word frame={frame} at={22.2} style={headAcc(th, 140)}>אתה מקבל.</Word></div>
      </div>
      <Check frame={frame} at={20.04} text="עושה טוב" th={th} y={560} />
      <Check frame={frame} at={23.36} text="מקבל טוב" th={th} y={650} />
      <Check frame={frame} at={27.2} text="כתוצאה מהמעשה שלך" th={th} y={740} icon="←" />
      <div style={{position: 'absolute', top: 845, right: 80, height: 6, width: 920 * line, background: `linear-gradient(270deg, ${ORANGE}, ${CYAN})`, borderRadius: 3}} />
      <Captions frame={frame} y={900} />
    </AbsoluteFill>
  );
};

const Giant = ({frame, at, text, color, size = 400, top = 270}) => {
  const p = useSpring(frame, f(at), {damping: 10, stiffness: 260});
  if (frame < f(at)) return null;
  return <div style={{position: 'absolute', top, left: 0, right: 0, textAlign: 'center', direction: 'rtl',
    transform: `scale(${1.8 - 0.8 * p})`, opacity: Math.min(1, p * 1.4), ...cap(size, color === 'ink'),
    ...(color === 'red' ? {color: RED, WebkitTextStroke: `${Math.round(size * 0.06)}px #4A0000`, textShadow: `0 0 ${Math.round(size * 0.18)}px rgba(255,26,26,.85)`} : {})}}>{text}</div>;
};

const S4 = ({frame, th}) => {
  const o = win(frame, 28.62, 34.02, 4);
  const showA = frame < f(31.6);
  const flash = interpolate(frame - f(29.78), [0, 2, 10], [0, 0.55, 0], clamp);
  return (
    <AbsoluteFill style={{opacity: o}}>
      <AbsoluteFill style={{background: '#06090D'}} />
      {showA ? <Giant frame={frame} at={29.78} text="רע?" color="red" /> : <Giant frame={frame} at={31.74} text="אתה." color="cyan" />}
      {frame >= f(33.44) && <Giant frame={frame} at={33.44} text="אתה." color="cyan" size={440} top={250} />}
      <Label th={THEMES.dark} style={{position: 'absolute', top: 215, right: 80}}>04 · מי אחראי?</Label>
      <AbsoluteFill style={{background: ORANGE, opacity: flash, mixBlendMode: 'screen'}} />
    </AbsoluteFill>
  );
};

const Stamp = ({frame, at, text, style, size = 120, rot = -8, color = ORANGE}) => {
  const d = frame - f(at);
  if (d < 0) return null;
  const s = interpolate(d, [0, 5, 8], [2.2, 0.94, 1], clamp);
  const o = interpolate(d, [0, 3], [0, 1], clamp);
  return <div style={{position: 'absolute', direction: 'rtl', border: `7px solid ${color}`, borderRadius: 14, padding: '6px 26px',
    fontFamily: 'Karantina', fontWeight: 700, fontSize: size, color, lineHeight: 1, background: 'rgba(255,255,255,.06)',
    boxShadow: color === RED ? `0 0 28px rgba(255,26,26,.55), inset 0 0 18px rgba(255,26,26,.35)` : 'none', textShadow: color === RED ? '0 0 18px rgba(255,26,26,.8)' : 'none',
    transform: `rotate(${rot}deg) scale(${s})`, opacity: o * 0.95, ...style}}>{text}</div>;
};

const NO = [37.16, 37.6, 37.94, 38.14];
const S5 = ({frame, th, variant}) => {
  const o = win(frame, 34.02, 38.6, 4);
  const n = NO.filter((t) => frame >= f(t)).length;
  const last = n ? NO[n - 1] : 0;
  const p = n ? useSpring(frame, f(last), {damping: 9, stiffness: 300}) : 0;
  const pos = [{top: 380, left: 60, rot: -12}, {top: 560, right: 40, rot: 9}, {top: 760, left: 40, rot: 6}, {top: 980, right: 60, rot: -7}];
  const over = variant === 'overlay';
  return (
    <AbsoluteFill style={{opacity: o}}>
      <Stamp frame={frame} at={34.5} text="אל תאשים אותי" style={over ? {top: 240, left: 40} : {top: 250, right: 40}} size={over ? 95 : 120} color={RED} />
      {NO.map((t, i) => <Stamp key={i} frame={frame} at={t} text="לא" size={90} rot={pos[i].rot} style={pos[i]} color={RED} />)}
      {n > 0 && (
        <div style={{position: 'absolute', top: over ? 1420 : 1395, left: 0, right: 0, textAlign: 'center', direction: 'rtl'}}>
          <span style={{...(over ? cap(110) : headInk(th, 150)), color: RED, WebkitTextStroke: '0', textShadow: '0 0 24px rgba(255,26,26,.8)'}}>לא&nbsp;</span>
          <span style={{display: 'inline-block', transform: `scale(${0.6 + 0.4 * p})`, ...cap(150, false), color: RED, WebkitTextStroke: '10px #4A0000', textShadow: '0 0 30px rgba(255,26,26,.9)'}}>×{n}</span>
        </div>
      )}
    </AbsoluteFill>
  );
};

const Bubble = ({frame, at, text, side, th, y}) => {
  const p = useSpring(frame, f(at));
  if (frame < f(at)) return null;
  const me = side === 'me';
  return <div style={{position: 'absolute', top: y, [me ? 'right' : 'left']: 80, maxWidth: 760, direction: 'rtl',
    background: me ? CYAN : th.chip, color: me ? '#071015' : th.chipInk, borderRadius: 34,
    [me ? 'borderBottomRightRadius' : 'borderBottomLeftRadius']: 8, padding: '22px 36px',
    fontFamily: 'Heebo', fontWeight: 800, fontSize: 54, boxShadow: '0 12px 30px rgba(0,0,0,.18)',
    border: me ? `4px solid ${ORANGE}` : 'none', transform: `scale(${0.6 + 0.4 * p})`, transformOrigin: me ? 'right bottom' : 'left bottom', opacity: p}}>{text}</div>;
};

const S6 = ({frame, th}) => {
  const o = win(frame, 38.6, 41.74);
  const typing = frame >= f(39.0) && frame < f(39.82);
  return (
    <AbsoluteFill style={{opacity: o}}>
      <Label th={th} style={{position: 'absolute', top: 215, right: 80}}>05 · שיחה · אתה והמעשה שלך</Label>
      <Bubble frame={frame} at={38.76} text="תדבר..." side="me" th={th} y={300} />
      {typing && <div style={{position: 'absolute', top: 450, left: 80, background: th.chip, borderRadius: 30, padding: '22px 30px', display: 'flex', gap: 12}}>
        {[0, 1, 2].map((i) => <div key={i} style={{width: 18, height: 18, borderRadius: 9, background: th.sub, opacity: 0.4 + 0.6 * Math.abs(Math.sin((frame + i * 6) / 6))}} />)}
      </div>}
      <Bubble frame={frame} at={39.82} text="עם המעשה שלך." side="them" th={th} y={450} />
      <Bubble frame={frame} at={41.24} text="זהו." side="me" th={th} y={610} />
      <Captions frame={frame} y={900} />
    </AbsoluteFill>
  );
};

const S7 = ({frame, th, variant}) => {
  const o = win(frame, 41.74, 48.72);
  const pct = Math.round(interpolate(frame, [f(44.44), f(48.14)], [0, 100], {...clamp, easing: Easing.out(Easing.cubic)}));
  const over = variant === 'overlay';
  const barTop = over ? 1445 : 465;
  return (
    <AbsoluteFill style={{opacity: o, direction: 'rtl'}}>
      {!over && <>
        <Label th={th} style={{position: 'absolute', top: 215, right: 80}}>06 · מי מחזיק את ההגה</Label>
        <div style={{position: 'absolute', top: 250, right: 80}}>
          <Word frame={frame} at={41.8} style={headInk(th, 170)}>אתם&nbsp;</Word><Word frame={frame} at={42.14} style={headAcc(th, 170)}>השליטה.</Word>
        </div>
      </>}
      {over && <Stamp frame={frame} at={42.14} text="אתם השליטה" style={{top: 240, left: 40}} size={95} rot={-6} />}
      {frame >= f(44.0) && <div style={{position: 'absolute', top: barTop, right: 80, left: 80}}>
        <div style={{display: 'flex', justifyContent: 'space-between', fontFamily: 'Heebo', fontWeight: 700, fontSize: 26, letterSpacing: '0.12em', color: over ? '#fff' : th.sub}}>
          <span>שליטה · בכל מה שקורה לכם</span><span style={{fontFamily: 'Heebo'}}>{pct}%</span>
        </div>
        <div style={{marginTop: 14, height: 22, borderRadius: 11, background: over ? 'rgba(255,255,255,.25)' : th.line, overflow: 'hidden'}}>
          <div style={{height: '100%', width: `${pct}%`, background: `linear-gradient(270deg, ${CYAN}, ${ORANGE})`, borderRadius: 11, boxShadow: `0 0 20px ${CYAN}`}} />
        </div>
      </div>}
    </AbsoluteFill>
  );
};

const S8 = ({frame, th, variant}) => {
  const o = win(frame, 48.72, 52.2, 3);
  const over = variant === 'overlay';
  const size = over ? 120 : 230;
  const row = (y, a, b, w1) => (
    <div style={{position: 'absolute', top: y, right: 80, left: 80, direction: 'rtl'}}>
      <Word frame={frame} at={a} style={over ? cap(size, true) : headInk(th, size)}>{w1}&nbsp;</Word>
      <Word frame={frame} at={b} style={cap(size)}>= אתם.</Word>
    </div>
  );
  return (
    <AbsoluteFill style={{opacity: o}}>
      {!over && <Label th={th} style={{position: 'absolute', top: 215, right: 80}}>07 · השורה התחתונה</Label>}
      {!over && row(270, 48.9, 50.0, 'טובה')}
      {!over && row(520, 50.74, 51.42, 'רעה')}
      {over && <Stamp frame={frame} at={50.0} text="טובה = אתם" style={{top: 240, left: 40}} size={90} rot={-6} />}
      {over && <Stamp frame={frame} at={51.42} text="רעה = אתם" style={{top: 420, left: 60}} size={90} rot={5} />}
      <div style={{position: 'absolute', top: over ? 230 : 1240, [over ? 'right' : 'left']: over ? 80 : 400, direction: 'rtl',
        fontFamily: 'Heebo', fontWeight: 800, fontSize: 34, color: over ? '#fff' : th.ink, textShadow: over ? '0 2px 10px rgba(0,0,0,.7)' : 'none',
        opacity: interpolate(frame, [f(49.2), f(49.6)], [0, 1], clamp)}}>
        הרב חיים דרעי שליט״א<div style={{fontWeight: 600, fontSize: 24, color: ORANGE, letterSpacing: '0.1em'}}>@orhatorah</div>
      </div>
    </AbsoluteFill>
  );
};

// light sweep on scene changes (dark / overlay variants)
const CUTS = [6.25, 10.95, 18.75, 28.62, 34.02, 38.6, 41.74, 48.72];
const Sweep = ({frame}) => {
  const c = CUTS.find((t) => frame >= f(t) - 2 && frame < f(t) + 12);
  if (c === undefined) return null;
  const p = (frame - (f(c) - 2)) / 14;
  return <AbsoluteFill style={{background: `linear-gradient(115deg, transparent ${p * 140 - 40}%, rgba(125,249,255,.35) ${p * 140 - 25}%, rgba(255,255,255,.6) ${p * 140 - 20}%, rgba(184,70,11,.25) ${p * 140 - 14}%, transparent ${p * 140}%)`, mixBlendMode: 'screen'}} />;
};

// ---------- root composition ----------
export const Short = ({variant}) => {
  const frame = useCurrentFrame();
  const th = THEMES[variant];
  const editorialBg = variant === 'overlay' ? null : (
    <AbsoluteFill style={{background: th.bg}}>
      {th.glow && <AbsoluteFill style={{background: 'radial-gradient(ellipse at 50% 30%, rgba(125,249,255,.10), transparent 60%)'}} />}
      <AbsoluteFill style={{backgroundImage: `linear-gradient(${th.line} 1px, transparent 1px), linear-gradient(90deg, ${th.line} 1px, transparent 1px)`, backgroundSize: '90px 90px', opacity: 0.5}} />
    </AbsoluteFill>
  );
  const inS4 = frame >= f(28.62) && frame < f(34.02);
  return (
    <AbsoluteFill style={{background: '#000'}}>
      <style>{`
        @font-face { font-family: 'Karantina'; font-weight: 700; src: url(${staticFile('Karantina-Bold.ttf')}); }
        @font-face { font-family: 'Heebo'; font-weight: 100 900; src: url(${staticFile('Heebo.ttf')}); }
      `}</style>
      {editorialBg}
      {variant !== 'overlay' && inS4 && <S4 frame={frame} th={th} />}
      <Video frame={frame} variant={variant} th={th} />
      {variant === 'overlay' && inS4 && <AbsoluteFill style={{background: 'radial-gradient(ellipse at center, transparent 45%, rgba(0,0,0,.65))'}} />}
      {variant === 'overlay' && <OverlayLayer frame={frame} th={th} />}
      {variant !== 'overlay' && <>
        <S0 frame={frame} th={th} />
        <S1 frame={frame} th={th} />
        <S2 frame={frame} th={th} />
        <S3 frame={frame} th={th} />
        <S5 frame={frame} th={th} variant={variant} />
        <S6 frame={frame} th={th} />
        <S7 frame={frame} th={th} variant={variant} />
        <S8 frame={frame} th={th} variant={variant} />
      </>}
      {variant !== 'light' && <Sweep frame={frame} />}
    </AbsoluteFill>
  );
};

// V3: full-screen video, motion graphics placed around the burned-in captions
const OverlayLayer = ({frame, th}) => {
  const flash = interpolate(frame - f(29.78), [0, 2, 10], [0, 0.45, 0], clamp);
  return (
    <>
      <S0 frame={frame} th={th} />
      <AbsoluteFill style={{opacity: win(frame, 6.25, 10.95)}}>
        <Chip frame={frame} at={8.4} num="01 · נתינה" text="השם נותן" th={th} style={{top: 1430, right: 90}} rot={-3} />
        <Chip frame={frame} at={9.66} num="02 · קבלה" text="לנו — תורה" th={th} style={{top: 1430, left: 90}} rot={3} />
      </AbsoluteFill>
      <AbsoluteFill style={{opacity: win(frame, 10.95, 18.75)}}>
        <Particles frame={frame} at={13.7} th={th} n={14} />
        <Particles frame={frame} at={16.54} th={th} n={18} />
        <Chip frame={frame} at={13.7} num="02 · כביכול" text="יצא מהתמונה" th={th} style={{top: 1430, right: 90}} rot={-3} />
      </AbsoluteFill>
      <AbsoluteFill style={{opacity: win(frame, 18.75, 28.62)}}>
        <div style={{position: 'absolute', top: 1440, left: 70, right: 70, display: 'flex', gap: 16, justifyContent: 'center', direction: 'rtl'}}>
          {[[20.04, 'עושה טוב ✓'], [23.36, 'מקבל טוב ✓'], [27.2, '← כתוצאה מהמעשה']].map(([t, s], i) => {
            const p = useSpring(frame, f(t));
            return frame < f(t) ? null : <div key={i} style={{background: th.chip, color: '#fff', border: `2px solid ${CYAN}`, borderRadius: 16, padding: '14px 20px', fontFamily: 'Heebo', fontWeight: 800, fontSize: 32, opacity: p, transform: `scale(${0.6 + 0.4 * p})`}}>{s}</div>;
          })}
        </div>
      </AbsoluteFill>
      <AbsoluteFill style={{background: ORANGE, opacity: flash, mixBlendMode: 'screen'}} />
      <S5 frame={frame} th={th} variant="overlay" />
      <AbsoluteFill style={{opacity: win(frame, 38.6, 41.74)}}>
        <Bubble frame={frame} at={38.76} text="תדבר..." side="me" th={th} y={1425} />
        <Bubble frame={frame} at={39.82} text="עם המעשה שלך." side="them" th={th} y={1425} />
      </AbsoluteFill>
      <S7 frame={frame} th={th} variant="overlay" />
      <S8 frame={frame} th={th} variant="overlay" />
    </>
  );
};
export {cap, CYAN, ORANGE, RED};
