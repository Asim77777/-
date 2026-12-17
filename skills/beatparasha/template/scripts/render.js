// Usage:
//   node render.js stills <theme> <outdir> t1 t2 ...
//   node render.js video <theme> <out.mp4> <startFrame> <endFrame>   (video-only chunk)
const { chromium } = require('playwright');
const { spawn } = require('child_process');
const path = require('path');
const fs = require('fs');
const FPS = 30;
const PORTRAIT = process.env.PORTRAIT === '1';  // 1080x1920 for shorts
(async () => {
  const [mode, theme, out, ...rest] = process.argv.slice(2);
  const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--disable-web-security', '--allow-file-access-from-files', '--force-color-profile=srgb'] });
  const page = await browser.newPage({ viewport: PORTRAIT ? { width: 1080, height: 1920 } : { width: 1920, height: 1080 }, deviceScaleFactor: 1 });
  page.on('pageerror', e => console.error('PAGEERR', e.message));
  page.on('console', m => { if (m.type() === 'error') console.error('CONSOLE', m.text()); });
  const SUNSET = ['bold', 'collage', 'explosive', 'sunset3d', 'minimal', 'fusion12'];
  const page_ = SUNSET.includes(theme) ? 'sunset.html' : theme.startsWith('fusion') ? 'fusion.html' : 'index.html';
  const url = 'file://' + path.resolve(__dirname, '../engine/' + page_) + '?theme=' + theme + (PORTRAIT ? '&portrait=1' : '');
  await page.goto(url);
  await page.evaluate(() => window.engineReady);
  const grab = async (t, q) => {
    const b64 = await page.evaluate(([t, q]) => { renderFrame(t); return document.getElementById('c').toDataURL('image/jpeg', q).split(',')[1]; }, [t, q]);
    return Buffer.from(b64, 'base64');
  };
  if (mode === 'stills') {
    fs.mkdirSync(out, { recursive: true });
    for (const ts of rest) fs.writeFileSync(path.join(out, `${theme}_${ts}.jpg`), await grab(parseFloat(ts), 0.9));
  } else {
    const [f0, f1] = rest.map(Number);
    const ff = spawn('ffmpeg', ['-v', 'error', '-y', '-f', 'image2pipe', '-framerate', String(FPS), '-c:v', 'mjpeg', '-i', '-',
      '-c:v', 'libx264', '-preset', 'medium', '-crf', '17', '-pix_fmt', 'yuv420p', '-r', String(FPS), out], { stdio: ['pipe', 'inherit', 'inherit'] });
    const t0 = Date.now();
    for (let f = f0; f < f1; f++) {
      const buf = await grab(f / FPS, 0.94);
      if (!ff.stdin.write(buf)) await new Promise(r => ff.stdin.once('drain', r));
      if ((f - f0) % 300 === 0) console.log(`${theme} ${f}/${f1} ${((Date.now() - t0) / 1000).toFixed(0)}s`);
    }
    ff.stdin.end(); await new Promise(r => ff.on('close', r));
  }
  await browser.close();
})();
