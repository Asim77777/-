/* The space scene: starfield, a planet, and every shoe in orbit around it.
   Uses the global THREE (vendor/three.min.js). */
import { svgMarkup } from './shoe.js';

export function createSpace(canvas, models, { reduce = false, onFocus = () => {}, onPick = () => {} } = {}) {
  const T = window.THREE;
  if (!T) return null;
  let renderer;
  try { renderer = new T.WebGLRenderer({ canvas, antialias: true, alpha: false, powerPreference: 'high-performance' }); }
  catch { return null; }
  renderer.setPixelRatio(Math.min(devicePixelRatio || 1, 1.75));
  const css = getComputedStyle(document.documentElement);
  const col = (v) => new T.Color(css.getPropertyValue(v).trim() || '#000');
  renderer.setClearColor(col('--space'), 1);

  const scene = new T.Scene();
  const camera = new T.PerspectiveCamera(42, 1, 0.1, 600);
  camera.position.set(0, 0, 15);

  /* ---------- textures made on the fly ---------- */
  function radial(stops, size = 128) {
    const c = document.createElement('canvas'); c.width = c.height = size;
    const x = c.getContext('2d'); const g = x.createRadialGradient(size / 2, size / 2, 0, size / 2, size / 2, size / 2);
    stops.forEach(([o, s]) => g.addColorStop(o, s)); x.fillStyle = g; x.fillRect(0, 0, size, size);
    const t = new T.CanvasTexture(c); t.colorSpace = T.SRGBColorSpace; return t;
  }
  const dot = radial([[0, 'rgba(255,255,255,1)'], [0.25, 'rgba(255,255,255,.85)'], [1, 'rgba(255,255,255,0)']], 64);
  const glow = radial([[0, 'rgba(255,255,255,.9)'], [0.35, 'rgba(255,255,255,.25)'], [1, 'rgba(255,255,255,0)']], 256);

  /* ---------- stars: three depths ---------- */
  const starLayers = [];
  [[3000, 80, 220, 0.55], [1000, 40, 90, 0.38], [220, 22, 50, 0.3]].forEach(([n, rMin, rMax, size], li) => {
    const pos = new Float32Array(n * 3), colr = new Float32Array(n * 3);
    for (let i = 0; i < n; i++) {
      const r = rMin + Math.random() * (rMax - rMin), th = Math.random() * Math.PI * 2, ph = Math.acos(2 * Math.random() - 1);
      pos[i * 3] = r * Math.sin(ph) * Math.cos(th); pos[i * 3 + 1] = r * Math.sin(ph) * Math.sin(th); pos[i * 3 + 2] = r * Math.cos(ph) - 20;
      const tint = Math.random();
      const c = tint < 0.15 ? [1, 0.86, 0.72] : tint < 0.35 ? [0.75, 0.85, 1] : [1, 1, 1];
      colr.set(c, i * 3);
    }
    const geo = new T.BufferGeometry();
    geo.setAttribute('position', new T.BufferAttribute(pos, 3)); geo.setAttribute('color', new T.BufferAttribute(colr, 3));
    const mat = new T.PointsMaterial({ size, map: dot, vertexColors: true, transparent: true, depthWrite: false, opacity: 0.7 + li * 0.1, blending: T.AdditiveBlending, sizeAttenuation: true });
    const pts = new T.Points(geo, mat); scene.add(pts); starLayers.push(pts);
  });

  /* ---------- nebula clouds tinted by the brand accent ---------- */
  const nebula = new T.Group(); scene.add(nebula);
  const nebMats = [];
  [[-26, 10, -70, 70, 0.22], [30, -14, -90, 90, 0.18], [6, 26, -120, 110, 0.12], [-34, -30, -60, 60, 0.1]].forEach(([x, y, z, s, o], i) => {
    const m = new T.SpriteMaterial({ map: glow, color: i % 2 ? col('--dust') : col('--nike'), transparent: true, opacity: o, depthWrite: false, blending: T.AdditiveBlending });
    const sp = new T.Sprite(m); sp.position.set(x, y, z); sp.scale.set(s, s, 1); nebula.add(sp); if (i % 2 === 0) nebMats.push(m);
  });

  /* ---------- planet ---------- */
  const world = new T.Group(); scene.add(world);
  const accent = col('--nike');
  const planetMat = new T.ShaderMaterial({
    uniforms: { uTime: { value: 0 }, uAccent: { value: accent.clone() }, uLight: { value: new T.Vector3(-0.6, 0.5, 0.65).normalize() } },
    vertexShader: `varying vec3 vN; varying vec3 vP; void main(){ vN = normalize(normalMatrix*normal); vP = position; gl_Position = projectionMatrix*modelViewMatrix*vec4(position,1.); }`,
    fragmentShader: `uniform float uTime; uniform vec3 uAccent; uniform vec3 uLight; varying vec3 vN; varying vec3 vP;
      float h(vec3 p){ return fract(sin(dot(p, vec3(12.9898,78.233,37.719)))*43758.5453); }
      float n3(vec3 p){ vec3 i=floor(p), f=fract(p); f=f*f*(3.-2.*f);
        return mix(mix(mix(h(i),h(i+vec3(1,0,0)),f.x),mix(h(i+vec3(0,1,0)),h(i+vec3(1,1,0)),f.x),f.y),
                   mix(mix(h(i+vec3(0,0,1)),h(i+vec3(1,0,1)),f.x),mix(h(i+vec3(0,1,1)),h(i+vec3(1,1,1)),f.x),f.y),f.z); }
      void main(){
        vec3 p = normalize(vP);
        float t = uTime*.02;
        float bands = sin(p.y*14. + n3(p*3.+t)*4.)*.5+.5;
        float storms = n3(p*7. + vec3(t,0.,0.));
        vec3 deep = vec3(.05,.07,.13), mid = vec3(.16,.19,.28);
        vec3 c = mix(deep, mid, bands*.8 + storms*.3);
        c = mix(c, uAccent*.5, smoothstep(.8,.98,bands)*.35);
        float d = max(dot(vN, uLight), 0.);
        float rim = pow(1.-max(dot(vN, vec3(0,0,1)),0.), 2.5);
        c = c*(.1 + d*1.1) + uAccent*rim*.22;
        gl_FragColor = vec4(c,1.);
      }`,
  });
  const planet = new T.Mesh(new T.SphereGeometry(2.1, 96, 96), planetMat);
  world.add(planet);
  const atmoMat = new T.ShaderMaterial({
    uniforms: { uAccent: { value: accent.clone() } }, transparent: true, side: T.BackSide, blending: T.AdditiveBlending, depthWrite: false,
    vertexShader: `varying vec3 vN; void main(){ vN = normalize(normalMatrix*normal); gl_Position = projectionMatrix*modelViewMatrix*vec4(position,1.); }`,
    fragmentShader: `uniform vec3 uAccent; varying vec3 vN; void main(){ float i = pow(max(0., .62 - dot(vN, vec3(0,0,1.))), 2.6); gl_FragColor = vec4(uAccent, 1.)*i*.9; }`,
  });
  world.add(new T.Mesh(new T.SphereGeometry(2.55, 64, 64), atmoMat));

  /* ---------- orbit: dust ring + the shoes ---------- */
  const orbit = new T.Group(); orbit.rotation.set(0.48, 0, -0.16); world.add(orbit);
  const R = 5.3;
  {
    const n = 1400, pos = new Float32Array(n * 3);
    for (let i = 0; i < n; i++) { const a = Math.random() * Math.PI * 2, r = R + (Math.random() - 0.5) * 1.6; pos.set([Math.cos(a) * r, (Math.random() - 0.5) * 0.15, Math.sin(a) * r], i * 3); }
    const g = new T.BufferGeometry(); g.setAttribute('position', new T.BufferAttribute(pos, 3));
    orbit.add(new T.Points(g, new T.PointsMaterial({ size: 0.06, map: dot, color: 0xc9d2e8, transparent: true, opacity: 0.55, depthWrite: false, blending: T.AdditiveBlending })));
  }
  const spin = new T.Group(); orbit.add(spin);
  const shoes = models.map((m, i) => {
    const c = document.createElement('canvas'); c.width = 1024; c.height = 546;
    const tex = new T.CanvasTexture(c); tex.colorSpace = T.SRGBColorSpace; tex.anisotropy = 4;
    const img = new Image();
    img.onload = () => { c.getContext('2d').drawImage(img, 0, 0, c.width, c.height); tex.needsUpdate = true; };
    img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svgMarkup(m));
    const mat = new T.MeshBasicMaterial({ map: tex, transparent: true, depthWrite: false, side: T.DoubleSide });
    const mesh = new T.Mesh(new T.PlaneGeometry(2.5, 1.33), mat);
    const halo = new T.Sprite(new T.SpriteMaterial({ map: glow, color: 0xffffff, transparent: true, opacity: 0, depthWrite: false, blending: T.AdditiveBlending }));
    halo.scale.set(4.2, 2.6, 1);
    const holder = new T.Group(); holder.add(halo, mesh);
    const a = (i / models.length) * Math.PI * 2;
    holder.position.set(Math.sin(a) * R, 0, Math.cos(a) * R);
    holder.userData = { i, a, mesh, halo };
    spin.add(holder);
    return holder;
  });

  /* ---------- state ---------- */
  let rot = 0, target = 0, focus = 0, dragging = false, lastX = 0, vel = 0, auto = !reduce;
  let scrollP = 0, mx = 0, my = 0, accentNow = accent.clone(), accentTo = accent.clone();
  const step = (Math.PI * 2) / models.length;
  const norm = (a) => Math.atan2(Math.sin(a), Math.cos(a));
  const focusOf = (r) => ((Math.round(-r / step) % models.length) + models.length) % models.length;

  function layout() {
    const w = canvas.clientWidth, h = canvas.clientHeight;
    renderer.setSize(w, h, false); camera.aspect = w / h; camera.updateProjectionMatrix();
    const narrow = w < 900;
    world.userData.base = narrow ? new T.Vector3(0, -4.4, -7) : new T.Vector3(5.2, 1.1, -5);
    world.scale.setScalar(narrow ? 0.8 : 1);
  }
  layout(); addEventListener('resize', layout);

  /* ---------- loop ---------- */
  const clock = new T.Clock(); let raf = 0, running = true;
  const wp = new T.Vector3(), pq = new T.Quaternion();
  function frame() {
    raf = requestAnimationFrame(frame);
    const dt = Math.min(clock.getDelta(), 0.05), t = clock.elapsedTime;
    if (!dragging) {
      if (auto && Math.abs(vel) < 0.0005) target -= dt * 0.12;
      target += vel; vel *= 0.92;
      rot += (target - rot) * (reduce ? 1 : Math.min(1, dt * 4));
    }
    spin.rotation.y = rot;
    const f = focusOf(rot);
    if (f !== focus) { focus = f; onFocus(f); }
    shoes.forEach((s) => {
      spin.getWorldQuaternion(pq); s.quaternion.copy(pq).invert().multiply(camera.quaternion); // face the viewer
      s.getWorldPosition(wp);
      const front = norm(s.userData.a + rot);
      const near = Math.max(0, 1 - Math.abs(front) / (step * 1.2));
      const sc = 1 + near * 0.25;
      s.userData.mesh.scale.setScalar(sc);
      s.userData.halo.material.opacity = near * 0.22;
      s.userData.mesh.material.opacity = 0.55 + 0.45 * Math.max(0, Math.cos(front) * 0.5 + 0.5);
      s.position.y = Math.sin(t * 0.8 + s.userData.i) * (reduce ? 0 : 0.08);
    });
    planet.rotation.y += dt * 0.03; planetMat.uniforms.uTime.value = t;
    accentNow.lerp(accentTo, Math.min(1, dt * 2.5));
    planetMat.uniforms.uAccent.value.copy(accentNow); atmoMat.uniforms.uAccent.value.copy(accentNow);
    nebMats.forEach((m) => m.color.copy(accentNow));
    const base = world.userData.base;
    world.position.set(base.x, base.y + scrollP * 13, base.z - scrollP * 8);
    starLayers.forEach((l, i) => { l.position.y = scrollP * (4 + i * 8); l.rotation.y = t * 0.004 * (i + 1); });
    camera.position.x += (mx * 0.6 - camera.position.x) * 0.04;
    camera.position.y += (-my * 0.4 - camera.position.y) * 0.04;
    camera.position.z = 15 + scrollP * 4;
    camera.lookAt(0, 0, -10);
    renderer.render(scene, camera);
  }
  frame();
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) { cancelAnimationFrame(raf); running = false; } else if (!running) { running = true; clock.getDelta(); frame(); }
  });

  /* ---------- input ---------- */
  addEventListener('scroll', () => { scrollP = Math.min(1.6, scrollY / innerHeight); }, { passive: true });
  addEventListener('pointermove', (e) => { mx = e.clientX / innerWidth - 0.5; my = e.clientY / innerHeight - 0.5; }, { passive: true });

  const ray = new T.Raycaster(), ndc = new T.Vector2();
  function bindStage(el) {
    let downX = 0, moved = 0, pid = null;
    el.addEventListener('pointerdown', (e) => {
      if (dragging || e.target.closest('button, a, .label')) return; // ignore extra fingers and controls
      pid = e.pointerId; dragging = true; lastX = downX = e.clientX; moved = 0; vel = 0; el.setPointerCapture(e.pointerId); });
    el.addEventListener('pointermove', (e) => {
      if (!dragging || e.pointerId !== pid) return; const dx = e.clientX - lastX; lastX = e.clientX; moved += Math.abs(dx);
      rot += dx * 0.006; target = rot; vel = dx * 0.006 * 0.6;
    });
    const up = (e) => {
      if (!dragging || e.pointerId !== pid) return; dragging = false; pid = null;
      target = Math.round((rot + vel * 8) / step) * step; vel = 0;
      if (moved < 6) {
        const r = canvas.getBoundingClientRect();
        ndc.set(((e.clientX - r.left) / r.width) * 2 - 1, -((e.clientY - r.top) / r.height) * 2 + 1);
        ray.setFromCamera(ndc, camera);
        const hit = ray.intersectObjects(shoes.map((s) => s.userData.mesh))[0];
        if (hit) { const s = hit.object.parent.userData.i; goTo(s); onPick(s); }
      }
    };
    el.addEventListener('pointerup', up); el.addEventListener('pointercancel', up);
  }
  function goTo(i) {
    const want = -i * step; let d = norm(want - target); target += d; vel = 0;
  }
  return {
    bindStage, goTo,
    next() { goTo((focus + 1) % models.length); },
    prev() { goTo((focus - 1 + models.length) % models.length); },
    setAuto(v) { auto = v && !reduce; },
    setAccent(hex) { accentTo = new T.Color(hex); },
    get focus() { return focus; },
  };
}
