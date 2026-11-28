/**
 * relief.js - the WebGL relief of the land, built from real elevation data.
 *
 * Data: data/relief.bin, Int16 little-endian, row-major, metres above sea
 * level, 180 x 469 samples over 34.15-35.95 E, 29.40-33.40 N. Derived from
 * the AWS Terrain Tiles public dataset (terrarium, SRTM-based).
 *
 * The scroll position drives one number - altitude - and that number drives
 * the camera, the page's ground colour and the rail. Nothing here animates
 * on a timer: everything follows the scroll directly, so it cannot lag
 * behind the input.
 */

import * as THREE from '../vendor/three.module.min.js';

/* Stated on the page, because an exaggerated relief that does not say so is
   a misleading map. 14 was tried first and turned the central hills into
   alps; 7 keeps the rift and the ridges readable without inventing a
   mountain range. */
const VERTICAL_EXAGGERATION = 7;
const DEG_LAT_KM = 111.0;
const SEA_COLOUR = [0.16, 0.30, 0.33];      // matches --water, lit as a surface
const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;

/* ---------- elevation -> terrain colour ------------------------------- */
/* Rock and vegetation read north to south. These are lit 3D surfaces, so
   they sit more saturated than the page's ground tokens. */
const RAMP = [
  { m: -440, c: [0.29, 0.40, 0.42] },   // mineral water, Dead Sea
  { m: -100, c: [0.85, 0.84, 0.78] },   // salt flats
  { m: 10, c: [0.80, 0.72, 0.56] },     // coastal sand
  { m: 250, c: [0.74, 0.62, 0.38] },    // loess, Negev
  { m: 700, c: [0.80, 0.76, 0.62] },    // limestone, central hills
  { m: 1200, c: [0.42, 0.52, 0.38] },   // oak and pine
  { m: 1800, c: [0.30, 0.40, 0.31] },   // upper slopes
  { m: 2500, c: [0.88, 0.91, 0.93] },   // bare rock and snow
];

function rampColour(m, out) {
  let i = 0;
  while (i < RAMP.length - 2 && m > RAMP[i + 1].m) i++;
  const a = RAMP[i];
  const b = RAMP[i + 1];
  const t = Math.min(1, Math.max(0, (m - a.m) / (b.m - a.m)));
  out[0] = a.c[0] + (b.c[0] - a.c[0]) * t;
  out[1] = a.c[1] + (b.c[1] - a.c[1]) * t;
  out[2] = a.c[2] + (b.c[2] - a.c[2]) * t;
  return out;
}

/* ---------- load ------------------------------------------------------ */
/**
 * The elevations travel as base64 Int16 inside the manifest.
 *
 * A 16-bit PNG loses precision through canvas (8 bits per channel, which
 * would quantise the range into 11 m steps and band the mesh), and a raw
 * .bin is refused by static hosts that allowlist file types by extension.
 * base64 in the JSON is exact, costs one request, and is served anywhere.
 */
async function loadRelief(base) {
  const man = await (await fetch(`${base}/relief.json`)).json();
  const bin = atob(man.data);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  const data = new Int16Array(bytes.buffer);
  if (data.length !== man.width * man.height) {
    throw new Error(`relief data has ${data.length} values, manifest says `
      + `${man.width * man.height}`);
  }
  delete man.data;                    // the grid is in `data`; free the string
  return { man, data };
}

/* ---------- mesh ----------------------------------------------------- */
const yieldToMain = () => new Promise((r) => setTimeout(r, 0));

/** True when WebGL is being rasterised on the CPU (SwiftShader, llvmpipe). */
function isSoftwareRenderer(renderer) {
  try {
    const gl = renderer.getContext();
    const info = gl.getExtension('WEBGL_debug_renderer_info');
    const name = String(
      gl.getParameter(info ? info.UNMASKED_RENDERER_WEBGL : gl.RENDERER),
    ).toLowerCase();
    return /swiftshader|llvmpipe|software|basic render|microsoft basic/.test(name);
  } catch {
    return false;
  }
}

async function buildMesh(man, data, step, sea) {
  const W = Math.floor((man.width - 1) / step) + 1;
  const H = Math.floor((man.height - 1) / step) + 1;

  // Real-world extent, so the plan view is not distorted.
  const latSpan = man.bbox.latMax - man.bbox.latMin;
  const lonSpan = man.bbox.lonMax - man.bbox.lonMin;
  const midLat = (man.bbox.latMax + man.bbox.latMin) / 2;
  const kmY = latSpan * DEG_LAT_KM;
  const kmX = lonSpan * DEG_LAT_KM * Math.cos(midLat * Math.PI / 180);

  const geo = new THREE.PlaneGeometry(kmX, kmY, W - 1, H - 1);
  const pos = geo.attributes.position;
  const parr = pos.array;                 // write straight into the buffer:
  const col = new Float32Array(pos.count * 3);  // setZ() per vertex across
  const rgb = [0, 0, 0];                        // 84k points is pure overhead

  // Yield every few rows. Built in one pass this was a single long task and
  // Lighthouse measured 960 ms of total blocking time.
  for (let j = 0; j < H; j++) {
    if ((j & 31) === 31) await yieldToMain();
    for (let i = 0; i < W; i++) {
      const sj = Math.min(man.height - 1, j * step);
      const si = Math.min(man.width - 1, i * step);
      const raw = data[sj * man.width + si];
      const wet = raw === sea;
      const m = wet ? 0 : raw;
      const k = j * W + i;
      // PlaneGeometry row 0 is +Y; our row 0 is latMax (north). Matches.
      parr[k * 3 + 2] = (m / 1000) * VERTICAL_EXAGGERATION;
      if (wet) {
        col[k * 3] = SEA_COLOUR[0];
        col[k * 3 + 1] = SEA_COLOUR[1];
        col[k * 3 + 2] = SEA_COLOUR[2];
      } else {
        rampColour(m, rgb);
        col[k * 3] = rgb[0];
        col[k * 3 + 1] = rgb[1];
        col[k * 3 + 2] = rgb[2];
      }
    }
  }
  pos.needsUpdate = true;
  geo.setAttribute('color', new THREE.BufferAttribute(col, 3));
  await yieldToMain();
  geo.computeVertexNormals();

  // A band of the land lifts where the reader currently is. Without it the
  // relief is scenery: you read about the Negev while looking at the Galilee
  // and nothing says where the Negev is. Injected into the standard material
  // rather than recolouring 84k vertices every frame.
  const band = {
    uBandZ: { value: 0 },        // world Z of the band centre, in km
    uBandHalf: { value: 26 },    // half-width in km
    uBandOn: { value: 0 },       // 0..1, so it can fade rather than snap
  };
  const mat = new THREE.MeshStandardMaterial({
    vertexColors: true, roughness: 0.92, metalness: 0.0, flatShading: false,
  });
  mat.onBeforeCompile = (shader) => {
    Object.assign(shader.uniforms, band);
    shader.vertexShader = shader.vertexShader
      .replace('#include <common>', '#include <common>\nvarying float vBandZ;')
      .replace(
        '#include <begin_vertex>',
        '#include <begin_vertex>\nvBandZ = (modelMatrix * vec4(position, 1.0)).z;',
      );
    shader.fragmentShader = shader.fragmentShader
      .replace(
        '#include <common>',
        '#include <common>\nvarying float vBandZ;\n'
        + 'uniform float uBandZ;\nuniform float uBandHalf;\nuniform float uBandOn;',
      )
      .replace(
        '#include <color_fragment>',
        '#include <color_fragment>\n'
        + 'float dBand = abs(vBandZ - uBandZ) / uBandHalf;\n'
        + 'float inBand = 1.0 - smoothstep(0.55, 1.15, dBand);\n'
        // Dimming everything else reads far better than lifting the band:
        // a 16% lift was invisible against varied terrain.
        + 'float dim = mix(1.0, mix(0.62, 1.0, inBand), uBandOn);\n'
        + 'diffuseColor.rgb *= dim;',
      );
  };
  const mesh = new THREE.Mesh(geo, mat);
  mesh.rotation.x = -Math.PI / 2;      // lay the plane down; +Y becomes north
  return { mesh, kmX, kmY, W, H, band };
}

/* ---------- scene ----------------------------------------------------- */
export async function mountRelief({ canvas, base, onAltitude, statusEl }) {
  let renderer;
  try {
    renderer = new THREE.WebGLRenderer({
      canvas, antialias: true, alpha: true, powerPreference: 'high-performance',
    });
  } catch (e) {
    throw new Error('WebGL unavailable');
  }
  renderer.setPixelRatio(Math.min(devicePixelRatio || 1, 2));
  renderer.setClearAlpha(0);

  const { man, data } = await loadRelief(base);

  // Fewer vertices on a small screen, and fewer again without a GPU.
  //
  // Measured here, where Chromium falls back to SwiftShader: 84k vertices
  // cost about 250 ms a frame, 21k about 67 ms, while cutting the pixel
  // count alone changed little. So the mesh size is what hurts a software
  // rasteriser. A real GPU draws 84k without noticing, which is why this
  // halves the mesh only when there is no hardware renderer rather than
  // taking the detail away from everyone.
  const step = innerWidth < 760 || isSoftwareRenderer(renderer) ? 2 : 1;
  const { mesh, kmX, kmY, band } = await buildMesh(man, data, step, man.seaSentinel ?? -32768);

  const scene = new THREE.Scene();
  scene.add(mesh);

  // One low sun from the east, as the land is lit at morning, plus a cool
  // sky fill so the shaded slopes do not go black.
  const sun = new THREE.DirectionalLight(0xfff4e2, 2.1);
  sun.position.set(kmX * 1.2, kmY * 0.35, kmY * 0.5);
  scene.add(sun);
  scene.add(new THREE.HemisphereLight(0xcfe3ef, 0x6b5f4a, 0.85));

  const camera = new THREE.PerspectiveCamera(38, 1, 1, 4000);
  const target = new THREE.Vector3();

  /* scroll progress 0 (north, high) -> 1 (south, low) */
  let progress = 0;
  let yaw = 0.14;                     // barely off-axis: a map first, a scene second
  let dragYaw = 0;
  let pitch = reduceMotion ? 0.62 : 0.52;

  // Integer sizes, and only when they actually change. Feeding a fractional
  // getBoundingClientRect back into setSize makes the canvas creep a pixel
  // per render - measured growing 901 -> 905 across five scroll steps.
  let lastW = 0;
  let lastH = 0;
  function layout() {
    const w = Math.max(1, canvas.clientWidth | 0);
    const h = Math.max(1, canvas.clientHeight | 0);
    if (w === lastW && h === lastH) return;
    lastW = w;
    lastH = h;
    renderer.setSize(w, h, false);
    camera.aspect = w / h;
    camera.updateProjectionMatrix();
  }

  /**
   * Distance that fits the mesh's bounding sphere, for the current aspect.
   *
   * Hand-tuned multiples of kmY were tried twice and cropped the Negev both
   * times, because the required distance depends on the canvas aspect - and
   * this canvas is portrait on desktop and landscape on a phone. Deriving it
   * removes the guesswork and fixes both at once.
   */
  const box = new THREE.Box3().setFromObject(mesh);
  const centre = box.getCenter(new THREE.Vector3());
  const corners = [];
  for (const x of [box.min.x, box.max.x]) {
    for (const y of [box.min.y, box.max.y]) {
      for (const z of [box.min.z, box.max.z]) {
        corners.push(new THREE.Vector3(x, y, z));
      }
    }
  }
  /**
   * Fit the land's WIDTH, and let its length run off the top and bottom.
   *
   * Fitting the whole country was tried twice - once with a bounding sphere,
   * once with an exact eight-corner fit - and both left it as a thin strip
   * in the middle of a mostly empty frame. That is structural, not a bug:
   * the land is about 170 km across and 444 km long, the canvas is nearly
   * square, so fitting the length can only leave the sides empty.
   *
   * Filling the frame on width and travelling through the length is also
   * truer to the direction: the scroll is the descent, so the reader should
   * be moving through the land rather than watching all of it at once.
   */
  const _p = new THREE.Vector3();
  function fitDistance(fwd, right) {
    const vHalf = Math.tan((camera.fov * Math.PI) / 360);
    const hHalf = vHalf * camera.aspect;
    let d = 0;
    for (const c of corners) {
      _p.copy(c).sub(centre);
      const depth = _p.dot(fwd);
      const x = Math.abs(_p.dot(right));
      d = Math.max(d, x / hHalf - depth * 0.35);
    }
    return d * 1.08;                  // a little air at the coast
  }
  const _fwd = new THREE.Vector3();
  const _right = new THREE.Vector3();
  const _up = new THREE.Vector3();

  function frame() {
    layout();

    // The whole country stays in frame: this is a map, and a reader who
    // cannot see where they are has lost the thread. The scroll slides the
    // target along the land and lowers the view angle, rather than flying
    // the camera the full length and ending up inside the terrain.
    target.copy(centre);
    pitch = reduceMotion ? 0.86 : 0.98 - progress * 0.34;
    const a = yaw + dragYaw;

    // Unit basis for this orientation: the camera sits at target - fwd*dist.
    const cp = Math.cos(pitch);
    const sp = Math.sin(pitch);
    _fwd.set(-Math.sin(a) * cp, -sp, -Math.cos(a) * cp).normalize();
    _right.set(Math.cos(a), 0, -Math.sin(a)).normalize();
    _up.crossVectors(_right, _fwd).normalize();

    // Close in as the reader descends. At the width-fitting distance about
    // three quarters of the land's length is already on screen, which left
    // almost nothing for the camera to travel through and undersold the
    // whole idea of the page. Starting wide and ending close gives the
    // descent somewhere to go, and opens up a real pan range as it narrows.
    const zoom = reduceMotion ? 0.82 : 1 - progress * 0.44;
    const dist = fitDistance(_fwd, _right) * zoom;

    // Travel the length of the land, but never past its edge. A fixed pan
    // fraction was tried and swung the view off the north end, leaving a
    // third of the frame as empty background. The limit comes from how much
    // of the land axis is actually visible at this distance and tilt.
    const vHalf = Math.tan((camera.fov * Math.PI) / 360);
    const seenAlongLand = (2 * dist * vHalf) / Math.max(0.2, Math.abs(_up.z));
    const limit = Math.max(0, kmY / 2 - seenAlongLand / 2);
    target.z += reduceMotion ? 0 : (progress - 0.5) * 2 * limit;

    camera.position.copy(target).addScaledVector(_fwd, -dist);
    camera.near = Math.max(1, dist * 0.02);
    camera.far = dist * 3;
    camera.updateProjectionMatrix();
    camera.lookAt(target);
    renderer.render(scene, camera);
  }

  /* ---------- input ---------- */
  // Pointer events fire far more often than frames, so rendering straight
  // from the handler queues several full redraws per frame. Coalesce into
  // one render per animation frame.
  let pendingFrame = false;
  function requestFrame() {
    if (pendingFrame) return;
    pendingFrame = true;
    requestAnimationFrame(() => { pendingFrame = false; frame(); });
  }

  let dragging = false;
  let lastX = 0;
  canvas.addEventListener('pointerdown', (e) => {
    dragging = true;
    lastX = e.clientX;
    canvas.setPointerCapture(e.pointerId);
    canvas.style.cursor = 'grabbing';
  });
  canvas.addEventListener('pointermove', (e) => {
    if (!dragging) return;
    dragYaw += (e.clientX - lastX) * 0.006;
    lastX = e.clientX;
    requestFrame();
  });
  const endDrag = () => { dragging = false; canvas.style.cursor = 'grab'; };
  canvas.addEventListener('pointerup', endDrag);
  canvas.addEventListener('pointercancel', endDrag);

  // Keyboard equivalent, so rotation is not pointer-only.
  canvas.addEventListener('keydown', (e) => {
    const k = { ArrowLeft: -0.12, ArrowRight: 0.12 }[e.key];
    if (k === undefined) return;
    e.preventDefault();
    dragYaw += k;
    requestFrame();
  });

  addEventListener('resize', () => { lastW = 0; requestFrame(); }, { passive: true });

  layout();
  frame();
  if (statusEl) statusEl.hidden = true;

  return {
    /** Called by the page on scroll. p in 0..1, metres for the rail. */
    setProgress(p) {
      const next = Math.min(1, Math.max(0, p));
      // A scroll frame that moves the view by less than a pixel's worth of
      // camera travel still cost a full 84k-vertex redraw.
      if (Math.abs(next - progress) < 0.0015) return;
      progress = next;
      requestFrame();
      if (onAltitude) onAltitude(progress);
    },

    /**
     * Put the locator band on one section's latitude, 0 north to 1 south,
     * or hide it with null. Discrete on purpose: the band names the place
     * being read, so it must not sit between two of them while the camera
     * glides. lat 0 is the north edge, which is -Z in world space.
     */
    setBand(lat) {
      const on = lat == null ? 0 : 1;
      const z = lat == null ? band.uBandZ.value : (lat - 0.5) * kmY;
      if (band.uBandOn.value === on && band.uBandZ.value === z) return;
      band.uBandOn.value = on;
      band.uBandZ.value = z;
      requestFrame();
    },

    /**
     * Where the band sits on screen, in canvas pixels, so the page can
     * anchor its label to the land instead of parking it in a corner.
     */
    bandScreenPos() {
      if (!band.uBandOn.value) return null;
      _p.set(0, 0, band.uBandZ.value).project(camera);
      if (_p.z > 1) return null;
      return {
        x: (_p.x * 0.5 + 0.5) * canvas.clientWidth,
        y: (-_p.y * 0.5 + 0.5) * canvas.clientHeight,
      };
    },
    exaggeration: VERTICAL_EXAGGERATION,
    manifest: man,
    vertices: (man.width / step | 0) * (man.height / step | 0),
  };
}
