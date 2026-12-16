import React from 'react';
import {AbsoluteFill, OffthreadVideo, Sequence, Freeze, staticFile, useCurrentFrame, interpolate, spring} from 'remotion';
import {Short, FPS, cap, CYAN, ORANGE, RED} from './Main';

// Hook = cold open: the punchline "טובה זה אתם, רעה זה אתם" (48.85s–51.95s of the source),
// with a question headline, then a rewind into the short itself.
export const HOOK_FROM = 48.92;
export const HOOK_LEN = 93; // 3.1 s
const clamp = {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'};
const at = (s) => Math.round((s - HOOK_FROM) * FPS); // source second -> hook frame
const PUNCH = [48.9, 50.0, 50.74, 51.42];

const Hook = () => {
  const frame = useCurrentFrame();
  let z = 0;
  for (const t of PUNCH) {
    const d = frame - at(t);
    if (d >= 0 && d < 20) z = Math.max(z, d < 3 ? (d / 3) * 0.12 : 0.12 * Math.exp(-(d - 3) / 6));
  }
  const shake = [50.0, 51.42].reduce((acc, t) => {
    const d = frame - at(t);
    return d >= 0 && d < 8 ? acc + Math.sin(d * 2.9) * 16 * (1 - d / 8) : acc;
  }, 0);
  // rewind transition in the last 12 frames
  const rw = interpolate(frame, [HOOK_LEN - 12, HOOK_LEN], [0, 1], clamp);
  const flash = interpolate(frame, [HOOK_LEN - 4, HOOK_LEN - 1, HOOK_LEN], [0, 0.9, 0.9], clamp);
  // headline: visible from frame 0 (no blank first frame), slams in
  const p = spring({frame, fps: FPS, config: {damping: 11, stiffness: 240, mass: 0.6}});
  const q = spring({frame: frame - 8, fps: FPS, config: {damping: 10, stiffness: 260, mass: 0.6}});
  const blink = Math.floor(frame / 4) % 2 === 0;
  return (
    <AbsoluteFill style={{background: '#000', overflow: 'hidden'}}>
      <AbsoluteFill style={{transform: `translateX(${shake + rw * -60}px) scale(${1 + z + rw * 0.08})`,
        filter: rw ? `blur(${rw * 6}px) saturate(${1 + rw}) hue-rotate(${rw * -25}deg)` : 'none'}}>
        <OffthreadVideo src={staticFile('src.mp4')} startFrom={Math.round(HOOK_FROM * FPS)} />
        {/* first frames: hold the first clean frame (the previous burned-in caption is still on screen there) */}
        {frame < 9 && <AbsoluteFill><Freeze frame={Math.round(49.22 * FPS)}><OffthreadVideo muted src={staticFile('src.mp4')} /></Freeze></AbsoluteFill>}
      </AbsoluteFill>
      {/* RGB split ghosts during rewind */}
      {rw > 0 && <>
        <AbsoluteFill style={{background: CYAN, mixBlendMode: 'screen', opacity: rw * 0.25, transform: `translateX(${rw * 40}px)`}} />
        <AbsoluteFill style={{background: RED, mixBlendMode: 'screen', opacity: rw * 0.2, transform: `translateX(${-rw * 40}px)`}} />
      </>}
      {/* top dark band so the headline reads */}
      <AbsoluteFill style={{background: 'linear-gradient(180deg, rgba(0,0,0,.85) 0%, rgba(0,0,0,.6) 28%, transparent 40%)'}} />
      <AbsoluteFill style={{boxShadow: `inset 0 0 0 ${blink ? 10 : 6}px ${RED}`, opacity: 1 - rw}} />
      <div style={{position: 'absolute', top: 205, left: 40, right: 40, textAlign: 'center', direction: 'rtl', opacity: 1 - rw}}>
        <div style={{display: 'block', transform: `scale(${1.35 - 0.35 * p})`, ...cap(200)}}>מי <span style={{color: RED, WebkitTextStroke: '16px #4A0000', textShadow: '0 0 30px rgba(255,26,26,.9)'}}>אשם</span></div>
        <div style={{display: 'block', marginTop: 10, transform: `scale(${frame < 8 ? 0 : 1.35 - 0.35 * q})`, ...cap(170)}}>במה שקורה לך?</div>
      </div>
      {rw > 0 && <div style={{position: 'absolute', top: 820, left: 0, right: 0, textAlign: 'center', direction: 'rtl', opacity: rw,
        fontFamily: 'Heebo', fontWeight: 900, fontSize: 96, color: '#fff', letterSpacing: '0.06em'}}><span style={{background: 'rgba(0,0,0,.7)', padding: '10px 40px', borderRadius: 24, border: `4px solid ${CYAN}`, boxShadow: `0 0 30px ${CYAN}`}}>◀◀ מההתחלה</span></div>}
      <AbsoluteFill style={{background: '#fff', opacity: flash}} />
    </AbsoluteFill>
  );
};

export const WithHook = ({variant}) => (
  <AbsoluteFill style={{background: '#000'}}>
    <style>{`@font-face { font-family: 'Karantina'; font-weight: 700; src: url(${staticFile('Karantina-Bold.ttf')}); }
      @font-face { font-family: 'Heebo'; font-weight: 100 900; src: url(${staticFile('Heebo.ttf')}); }`}</style>
    <Sequence durationInFrames={HOOK_LEN}><Hook /></Sequence>
    <Sequence from={HOOK_LEN}><Short variant={variant} /></Sequence>
  </AbsoluteFill>
);
