(() => {
  'use strict';

  const DB = window.ANTIQUARIUM_TEMPLATES;
  const $ = (id) => document.getElementById(id);

  if (!DB || !Array.isArray(DB.kinds) || !DB.kinds.length) {
    document.body.innerHTML = '<p style="padding:24px;color:#efe7d5">Не удалось загрузить data.js</p>';
    return;
  }

  const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
  const fmtSigned = (n) => (n > 0 ? `+${n}` : n < 0 ? `−${Math.abs(n)}` : '0');
  const rgbCss = (c) => `rgb(${c[0]}, ${c[1]}, ${c[2]})`;
  const escapeHtml = (s) => String(s).replace(/[&<>"']/g, (ch) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[ch]));

  // ---------------------------------------------------------------------------
  // Geometry & palette preparation
  // ---------------------------------------------------------------------------

  const FACE_LIST = [
    { name: 'top', n: [0, 1, 0], corners: [[-0.5, 0.5, -0.5], [0.5, 0.5, -0.5], [0.5, 0.5, 0.5], [-0.5, 0.5, 0.5]] },
    { name: 'bottom', n: [0, -1, 0], corners: [[-0.5, -0.5, -0.5], [-0.5, -0.5, 0.5], [0.5, -0.5, 0.5], [0.5, -0.5, -0.5]] },
    { name: 'north', n: [0, 0, -1], corners: [[-0.5, -0.5, -0.5], [0.5, -0.5, -0.5], [0.5, 0.5, -0.5], [-0.5, 0.5, -0.5]] },
    { name: 'south', n: [0, 0, 1], corners: [[-0.5, -0.5, 0.5], [-0.5, 0.5, 0.5], [0.5, 0.5, 0.5], [0.5, -0.5, 0.5]] },
    { name: 'west', n: [-1, 0, 0], corners: [[-0.5, -0.5, -0.5], [-0.5, 0.5, -0.5], [-0.5, 0.5, 0.5], [-0.5, -0.5, 0.5]] },
    { name: 'east', n: [1, 0, 0], corners: [[0.5, -0.5, -0.5], [0.5, -0.5, 0.5], [0.5, 0.5, 0.5], [0.5, 0.5, -0.5]] }
  ];
  const FACE_SHADE = { top: 1.12, bottom: 0.58, north: 0.81, south: 0.93, west: 0.76, east: 1.0 };
  // UV-углы (в пикселях текстуры 16×16) для каждого из 4 углов грани: стороны стоят
  // вертикально (v=0 — верх), верх/низ — по осям X/Z.
  const FACE_UV = {
    top: [[0, 0], [16, 0], [16, 16], [0, 16]],
    bottom: [[0, 0], [0, 16], [16, 16], [16, 0]],
    north: [[16, 16], [0, 16], [0, 0], [16, 0]],
    south: [[0, 16], [0, 0], [16, 0], [16, 16]],
    west: [[0, 16], [0, 0], [16, 0], [16, 16]],
    east: [[16, 16], [0, 16], [0, 0], [16, 0]]
  };
  // Константы аффинного наложения текстуры по углам 0, 1, 3 (параллелограмм):
  // для маленьких граней перспективное расхождение меньше пикселя, а отсечение
  // (clip) на каждый треугольник — главный тормоз Canvas 2D.
  for (const face of FACE_LIST) {
    const uv = FACE_UV[face.name];
    const u0 = uv[0][0], v0 = uv[0][1];
    const du1 = uv[1][0] - u0, dv1 = uv[1][1] - v0;
    const du2 = uv[3][0] - u0, dv2 = uv[3][1] - v0;
    face.quadUv = { u0, v0, du1, dv1, du2, dv2, det: du1 * dv2 - du2 * dv1 };
  }

  const textureCache = new Map();

  function getTexture(path) {
    if (!path) return null;
    let entry = textureCache.get(path);
    if (!entry) {
      const img = new Image();
      entry = { img, loaded: false, failed: false };
      img.onload = () => {
        entry.loaded = true;
        requestRender();
      };
      img.onerror = () => {
        entry.failed = true;
      };
      img.src = path;
      textureCache.set(path, entry);
    }
    return entry;
  }

  function makeShadedTexture(img, faceName) {
    const c = document.createElement('canvas');
    c.width = 16;
    c.height = 16;
    const g = c.getContext('2d');
    g.imageSmoothingEnabled = false;
    g.drawImage(img, 0, 0, 16, 16);
    const shade = FACE_SHADE[faceName];
    let overlay = null;
    if (shade < 0.999) {
      overlay = `rgba(6, 8, 6, ${(1 - shade).toFixed(3)})`;
    } else if (shade > 1.001) {
      overlay = `rgba(255, 250, 235, ${Math.min(0.1, (shade - 1) * 0.7).toFixed(3)})`;
    }
    if (overlay) {
      g.globalCompositeOperation = 'source-atop';
      g.fillStyle = overlay;
      g.fillRect(0, 0, 16, 16);
    }
    return c;
  }

  // Возвращает текстуру грани с уже вшитой объёмной светотенью (готовится один раз
  // при загрузке PNG; на кадр остаётся один drawImage вместо заливок и наложений).
  function faceTexture(item, faceName) {
    if (!item.textures) return null;
    const path = faceName === 'top' ? item.textures.top
      : faceName === 'bottom' ? item.textures.bottom
      : item.textures.side;
    const entry = getTexture(path);
    if (!entry || !entry.loaded || entry.failed) return null;
    if (!entry.shaded) entry.shaded = {};
    let baked = entry.shaded[faceName];
    if (!baked) {
      try {
        baked = makeShadedTexture(entry.img, faceName);
      } catch (err) {
        baked = null;
      }
      if (!baked) return entry.img;
      entry.shaded[faceName] = baked;
    }
    return baked;
  }

  function swatchStyle(item) {
    const color = rgbCss(item.color);
    if (item.textures && item.textures.side) {
      return `background-color:${color};background-image:url('${item.textures.side}')`;
    }
    return `background-color:${color}`;
  }

  function shade(c, factor) {
    return [
      clamp(Math.round(c[0] * factor), 0, 255),
      clamp(Math.round(c[1] * factor), 0, 255),
      clamp(Math.round(c[2] * factor), 0, 255)
    ];
  }

  function mix(c1, c2, t) {
    return [
      Math.round(c1[0] + (c2[0] - c1[0]) * t),
      Math.round(c1[1] + (c2[1] - c1[1]) * t),
      Math.round(c1[2] + (c2[2] - c1[2]) * t)
    ];
  }

  const HIGHLIGHT_TINT = [255, 233, 184];

  const kinds = DB.kinds.map((rawKind) => {
    const entry = Object.assign({}, rawKind);
    entry.variants = rawKind.variants.map((rawV, vIdx) => {
      const variant = Object.assign({}, rawV);
      variant.variantId = rawV.id;
      variant.id = rawKind.id;
      variant.index = rawKind.index;
      variant.title = rawKind.title;
      variant.biome = rawKind.biome;
      variant.idea = rawKind.idea;
      variant.shape = rawKind.shape;
      variant.variantIndex = vIdx;
      variant.anchor = rawV.anchor || [4, 2, 4];
      variant.maxLayer = Math.max(...rawV.layerCounts);
      variant.centerY = (rawV.height - 1) / 2 - variant.anchor[1];
      variant.viewDist = 21.2 * Math.max(rawV.width, rawV.length) / 9;
      variant.bySym = {};
      variant.byShort = {};
      variant.byId = {};
      variant.palette = rawV.palette.map((item) => {
        const prepared = Object.assign({}, item);
        prepared.css = {};
        prepared.hlCss = {};
        for (const face of FACE_LIST) {
          prepared.css[face.name] = rgbCss(shade(item.color, FACE_SHADE[face.name]));
          prepared.hlCss[face.name] = rgbCss(shade(mix(item.color, HIGHLIGHT_TINT, 0.28), FACE_SHADE[face.name]));
        }
        variant.bySym[prepared.sym] = prepared;
        variant.byShort[prepared.short] = prepared;
        variant.byId[prepared.id] = prepared;
        return prepared;
      });
      return variant;
    });
    return entry;
  });

  const CORE_IDS = {
    barrow: 'antiquarium:burial_core',
    sun: 'antiquarium:sun_core',
    tide: 'antiquarium:tide_core',
    jade: 'antiquarium:jade_core',
    frost: 'antiquarium:frost_core',
    ember: 'antiquarium:ember_core',
    void: 'antiquarium:void_core'
  };

  // ---------------------------------------------------------------------------
  // State
  // ---------------------------------------------------------------------------

  const DEFAULT_VIEW = { yaw: 0.69, pitch: 0.56, dist: 21.2, target: { x: 0, y: 1.0, z: 0 } };

  const state = {
    kindIndex: 0,
    variantIndex: 0,
    visibleLayers: new Set(),
    hiddenBlocks: new Set(),
    explode: 0,
    showGhosts: true,
    selected: null,
    hover: null,
    hoverPalette: null,
    autoRotate: false,
    camera: { yaw: DEFAULT_VIEW.yaw, pitch: DEFAULT_VIEW.pitch, dist: DEFAULT_VIEW.dist, target: Object.assign({}, DEFAULT_VIEW.target) },
    drag: null
  };

  function currentKind() {
    const entry = kinds[state.kindIndex];
    const idx = clamp(state.variantIndex || 0, 0, entry.variants.length - 1);
    return entry.variants[idx];
  }

  function currentVariantIndex() {
    const entry = kinds[state.kindIndex];
    return clamp(state.variantIndex || 0, 0, entry.variants.length - 1);
  }

  // ---------------------------------------------------------------------------
  // DOM
  // ---------------------------------------------------------------------------

  const stage = $('stage');
  const canvas = $('viewer');
  const ctx = canvas.getContext('2d');
  const structureList = $('structureList');
  const variantTabs = $('variantTabs');
  const layerList = $('layerList');
  const paletteList = $('paletteList');
  const blockInfo = $('blockInfo');
  const hoverChip = $('hoverChip');
  const clearSelectionBtn = $('clearSelection');
  const explodeInput = $('explode');
  const explodeOut = $('explodeOut');
  const ghostsInput = $('ghosts');

  let canvasW = 1;
  let canvasH = 1;
  let dpr = 1;
  let lastFaces = [];
  let lastView = null;
  let rafId = 0;
  let lastFrame = 0;
  const touchPointers = new Map();
  const facePool = [];
  const activeFaces = [];
  const visibleCells = [];
  const scratchPoly = [0, 0, 0, 0, 0, 0, 0, 0];
  let faceCount = 0;
  const FACE_FLAT_AREA2 = 90;
  const FACE_EXACT_AREA2 = 1800;

  function acquireFace() {
    const idx = faceCount++;
    let f = facePool[idx];
    if (!f) {
      f = { poly: [0, 0, 0, 0, 0, 0, 0, 0] };
      facePool[idx] = f;
    }
    activeFaces[idx] = f;
    return f;
  }

  function projectInto(px, py, pz, cam, out, off) {
    const vx = px - cam.pos.x;
    const vy = py - cam.pos.y;
    const vz = pz - cam.pos.z;
    const zv = vx * cam.forward.x + vy * cam.forward.y + vz * cam.forward.z;
    if (zv <= 0.16) return 0;
    const s = cam.focal / zv;
    out[off] = cam.cx + (vx * cam.right.x + vy * cam.right.y + vz * cam.right.z) * s;
    out[off + 1] = cam.cy - (vx * cam.up.x + vy * cam.up.y + vz * cam.up.z) * s;
    return zv;
  }

  // ---------------------------------------------------------------------------
  // Rendering
  // ---------------------------------------------------------------------------

  function requestRender() {
    if (!rafId) {
      rafId = requestAnimationFrame(frame);
    }
  }

  function frame(t) {
    rafId = 0;
    if (state.autoRotate && !state.drag) {
      const dt = lastFrame ? Math.min(0.05, (t - lastFrame) / 1000) : 0.016;
      state.camera.yaw += dt * 0.34;
      lastFrame = t;
      render();
      requestRender();
      return;
    }
    lastFrame = 0;
    render();
  }

  function resizeCanvas() {
    const rect = stage.getBoundingClientRect();
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvasW = Math.max(1, Math.round(rect.width));
    canvasH = Math.max(1, Math.round(rect.height));
    canvas.width = Math.round(canvasW * dpr);
    canvas.height = Math.round(canvasH * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    requestRender();
  }

  function projectPoint(px, py, pz, cam) {
    const vx = px - cam.pos.x;
    const vy = py - cam.pos.y;
    const vz = pz - cam.pos.z;
    const zv = vx * cam.forward.x + vy * cam.forward.y + vz * cam.forward.z;
    if (zv <= 0.16) {
      return null;
    }
    const xv = vx * cam.right.x + vy * cam.right.y + vz * cam.right.z;
    const yv = vx * cam.up.x + vy * cam.up.y + vz * cam.up.z;
    return [cam.cx + (xv * cam.focal) / zv, cam.cy - (yv * cam.focal) / zv, zv];
  }

  function buildCamera() {
    const cam = state.camera;
    const cp = Math.cos(cam.pitch);
    const sp = Math.sin(cam.pitch);
    const dir = { x: cp * Math.sin(cam.yaw), y: sp, z: cp * Math.cos(cam.yaw) };
    const dist = cam.dist * (1 + state.explode * 0.5);
    const target = cam.target;
    const pos = { x: target.x + dir.x * dist, y: target.y + dir.y * dist, z: target.z + dir.z * dist };
    const forward = { x: -dir.x, y: -dir.y, z: -dir.z };
    // right = normalize(cross(forward, upWorld))
    let rx = forward.y * 0 - forward.z * 1;
    let ry = forward.z * 0 - forward.x * 0;
    let rz = forward.x * 1 - forward.y * 0;
    const rl = Math.hypot(rx, ry, rz) || 1;
    rx /= rl; ry /= rl; rz /= rl;
    const right = { x: rx, y: ry, z: rz };
    // up = cross(right, forward)
    const up = {
      x: right.y * forward.z - right.z * forward.y,
      y: right.z * forward.x - right.x * forward.z,
      z: right.x * forward.y - right.y * forward.x
    };
    const focal = Math.min(canvasW, canvasH) * 1.16;
    return {
      pos, forward, right, up, dist, focal,
      cx: canvasW / 2,
      cy: canvasH * (canvasW < 640 ? 0.67 : 0.57)
    };
  }

  function drawGround(cam, kind) {
    const centerIndex = (kind.height - 1) / 2;
    const gy = -kind.anchor[1] + (0 - centerIndex) * state.explode - 0.64;
    const half = Math.ceil(Math.max(kind.width, kind.length) / 2);
    const r = half + 0.6;
    const lines = [];
    for (let i = -half; i <= half; i++) {
      lines.push([[i, gy, -r], [i, gy, r], Math.abs(i) === 0]);
      lines.push([[-r, gy, i], [r, gy, i], Math.abs(i) === 0]);
    }
    for (const [a, b, major] of lines) {
      const pa = projectPoint(a[0], a[1], a[2], cam);
      const pb = projectPoint(b[0], b[1], b[2], cam);
      if (!pa || !pb) continue;
      ctx.beginPath();
      ctx.moveTo(pa[0], pa[1]);
      ctx.lineTo(pb[0], pb[1]);
      ctx.strokeStyle = major ? 'rgba(207, 190, 158, 0.15)' : 'rgba(207, 190, 158, 0.075)';
      ctx.lineWidth = major ? 1.05 : 0.8;
      ctx.stroke();
    }
  }

  function sameMeta(a, b) {
    if (a === b) return true;
    if (!a || !b) return false;
    if (a.type !== b.type) return false;
    if (a.type === 'ghost') {
      return a.ghost === b.ghost && a.offset[0] === b.offset[0] && a.offset[1] === b.offset[1] && a.offset[2] === b.offset[2];
    }
    return a.x === b.x && a.yIndex === b.yIndex && a.z === b.z;
  }

  function isSelected(meta) {
    return sameMeta(meta, state.selected);
  }

  function isHovered(meta) {
    return sameMeta(meta, state.hover);
  }

  function render() {
    const kind = currentKind();
    const cam = buildCamera();
    lastView = cam;
    ctx.clearRect(0, 0, canvasW, canvasH);
    drawGround(cam, kind);

    const anchor = kind.anchor;
    const centerIndex = (kind.height - 1) / 2;
    const yRender = (yIndex) => (yIndex - anchor[1]) + (yIndex - centerIndex) * state.explode;
    const W = kind.width, H = kind.height, L = kind.length;
    if (!kind._cells) {
      const cells = [];
      for (let yIndex = 0; yIndex < H; yIndex++) {
        const layer = kind.layers[yIndex];
        const yBase = yIndex * L;
        for (let z = 0; z < L; z++) {
          const row = layer[z];
          for (let x = 0; x < W; x++) {
            const item = kind.bySym[row[x]];
            if (!item) continue;
            cells.push({ type: 'solid', x, yIndex, z, item, gridIndex: (yBase + z) * W + x });
          }
        }
      }
      kind._cells = cells;
    }
    const grid = new Uint8Array(W * H * L);
    visibleCells.length = 0;
    for (let i = 0; i < kind._cells.length; i++) {
      const meta = kind._cells[i];
      if (!state.visibleLayers.has(meta.yIndex) || state.hiddenBlocks.has(meta.item.short)) continue;
      visibleCells.push(meta);
      grid[meta.gridIndex] = 1;
    }

    faceCount = 0;
    if (!activeFaces.length) activeFaces.push(null);
    const hovPal = state.hoverPalette;
    const explodeOn = state.explode > 0.001;
    const camX = cam.pos.x, camY = cam.pos.y, camZ = cam.pos.z;

    const pushSolidFaces = (meta) => {
      const item = meta.item;
      const wx = meta.x - anchor[0];
      const wy = yRender(meta.yIndex);
      const wz = meta.z - anchor[2];
      const highlight = isSelected(meta) ? 2 : (isHovered(meta) ? 1.5 : (hovPal && item.short === hovPal ? 1.1 : 0));
      for (let fi = 0; fi < FACE_LIST.length; fi++) {
        const face = FACE_LIST[fi];
        const nx = meta.x + face.n[0];
        const ny = meta.yIndex + face.n[1];
        const nz = meta.z + face.n[2];
        const neighbor = nx >= 0 && nx < W && ny >= 0 && ny < H && nz >= 0 && nz < L
          && grid[(ny * L + nz) * W + nx];
        if (neighbor) {
          const verticalGap = face.n[1] !== 0 && explodeOn;
          if (!verticalGap) continue;
        }
        const fx = wx + face.n[0] * 0.5;
        const fy = wy + face.n[1] * 0.5;
        const fz = wz + face.n[2] * 0.5;
        // backface culling
        if (face.n[0] * (camX - fx) + face.n[1] * (camY - fy) + face.n[2] * (camZ - fz) <= 0) continue;
        const cs = face.corners;
        const z0 = projectInto(wx + cs[0][0], wy + cs[0][1], wz + cs[0][2], cam, scratchPoly, 0);
        if (!z0) continue;
        const z1 = projectInto(wx + cs[1][0], wy + cs[1][1], wz + cs[1][2], cam, scratchPoly, 2);
        if (!z1) continue;
        const z2 = projectInto(wx + cs[2][0], wy + cs[2][1], wz + cs[2][2], cam, scratchPoly, 4);
        if (!z2) continue;
        const z3 = projectInto(wx + cs[3][0], wy + cs[3][1], wz + cs[3][2], cam, scratchPoly, 6);
        if (!z3) continue;
        let tex = faceTexture(item, face.name);
        let fill = item.css[face.name];
        let stroke = 'rgba(8, 11, 8, 0.36)';
        let lineWidth = 0.7;
        if (tex && highlight === 0) {
          const area2 = Math.abs((scratchPoly[4] - scratchPoly[0]) * (scratchPoly[7] - scratchPoly[1])
            - (scratchPoly[6] - scratchPoly[0]) * (scratchPoly[5] - scratchPoly[1]));
          if (area2 < FACE_FLAT_AREA2) {
            // Совсем мелкая грань: текстура неразличима, дешевле плоская заливка
            tex = null;
            stroke = 'rgba(8, 11, 8, 0.34)';
            lineWidth = 0.65;
          }
        }
        if (!tex && highlight > 0) {
          fill = item.hlCss[face.name];
          stroke = highlight >= 2 ? 'rgba(255, 224, 162, 0.98)' : 'rgba(246, 214, 152, 0.88)';
          lineWidth = highlight >= 2 ? 1.7 : 1.25;
        }
        const f = acquireFace();
        const p = f.poly;
        p[0] = scratchPoly[0]; p[1] = scratchPoly[1];
        p[2] = scratchPoly[2]; p[3] = scratchPoly[3];
        p[4] = scratchPoly[4]; p[5] = scratchPoly[5];
        p[6] = scratchPoly[6]; p[7] = scratchPoly[7];
        f.depth = (z0 + z1 + z2 + z3) * 0.25;
        f.fill = fill;
        f.stroke = stroke;
        f.lineWidth = lineWidth;
        f.meta = meta;
        f.tex = tex;
        f.uv = FACE_UV[face.name];
        f.quadUv = face.quadUv;
        f.baseFill = item.css[face.name];
        f.highlight = highlight;
        f.isGhost = false;
      }
    };

    for (let i = 0; i < visibleCells.length; i++) {
      pushSolidFaces(visibleCells[i]);
    }

    if (state.showGhosts) {
      const ghosts = [];
      ghosts.push({
        type: 'ghost', ghost: 'core',
        x: anchor[0], yIndex: anchor[1], z: anchor[2],
        offset: [0, 0, 0]
      });
      for (const offset of kind.shape.offsets) {
        ghosts.push({
          type: 'ghost', ghost: 'dig',
          x: anchor[0] + offset[0], yIndex: anchor[1] + offset[1], z: anchor[2] + offset[2],
          offset: [offset[0], offset[1], offset[2]]
        });
      }
      const ghostCells = new Map();
      for (const meta of ghosts) {
        ghostCells.set(`${meta.x}:${meta.yIndex}:${meta.z}`, meta);
      }
      for (const meta of ghosts) {
        const wx = meta.x - anchor[0];
        const wy = yRender(meta.yIndex);
        const wz = meta.z - anchor[2];
        const core = meta.ghost === 'core';
        for (let fi = 0; fi < FACE_LIST.length; fi++) {
          const face = FACE_LIST[fi];
          if (ghostCells.has(`${meta.x + face.n[0]}:${meta.yIndex + face.n[1]}:${meta.z + face.n[2]}`)) {
            continue;
          }
          const fx = wx + face.n[0] * 0.5;
          const fy = wy + face.n[1] * 0.5;
          const fz = wz + face.n[2] * 0.5;
          if (face.n[0] * (camX - fx) + face.n[1] * (camY - fy) + face.n[2] * (camZ - fz) <= 0) continue;
          const cs = face.corners;
          const z0 = projectInto(wx + cs[0][0], wy + cs[0][1], wz + cs[0][2], cam, scratchPoly, 0);
          if (!z0) continue;
          const z1 = projectInto(wx + cs[1][0], wy + cs[1][1], wz + cs[1][2], cam, scratchPoly, 2);
          if (!z1) continue;
          const z2 = projectInto(wx + cs[2][0], wy + cs[2][1], wz + cs[2][2], cam, scratchPoly, 4);
          if (!z2) continue;
          const z3 = projectInto(wx + cs[3][0], wy + cs[3][1], wz + cs[3][2], cam, scratchPoly, 6);
          if (!z3) continue;
          const sel = isSelected(meta);
          const hov = isHovered(meta);
          let fill;
          if (core) {
            fill = face.name === 'top' ? 'rgba(238, 196, 122, 0.42)' : 'rgba(214, 164, 88, 0.30)';
          } else {
            fill = face.name === 'top' ? 'rgba(132, 212, 198, 0.30)' : 'rgba(96, 176, 162, 0.22)';
          }
          let stroke = core ? 'rgba(246, 209, 146, 0.85)' : 'rgba(160, 230, 215, 0.62)';
          let lineWidth = 1;
          if (sel) {
            fill = core ? 'rgba(248, 208, 134, 0.58)' : 'rgba(142, 226, 212, 0.44)';
            stroke = '#ffe4ad';
            lineWidth = 1.8;
          } else if (hov) {
            fill = core ? 'rgba(244, 202, 128, 0.50)' : 'rgba(138, 222, 208, 0.36)';
            stroke = '#f2d89f';
            lineWidth = 1.35;
          }
          const f = acquireFace();
          const p = f.poly;
          p[0] = scratchPoly[0]; p[1] = scratchPoly[1];
          p[2] = scratchPoly[2]; p[3] = scratchPoly[3];
          p[4] = scratchPoly[4]; p[5] = scratchPoly[5];
          p[6] = scratchPoly[6]; p[7] = scratchPoly[7];
          f.depth = (z0 + z1 + z2 + z3) * 0.25;
          f.fill = fill;
          f.stroke = stroke;
          f.lineWidth = lineWidth;
          f.meta = meta;
          f.tex = null;
          f.uv = null;
          f.quadUv = null;
          f.baseFill = null;
          f.highlight = 0;
          f.isGhost = true;
        }
      }
    }

    activeFaces.length = faceCount;
    activeFaces.sort((a, b) => b.depth - a.depth);

    ctx.imageSmoothingEnabled = false;
    ctx.lineJoin = 'round';
    for (let i = 0; i < activeFaces.length; i++) {
      const f = activeFaces[i];
      const p = f.poly;
      if (f.tex) {
        const area2 = Math.abs((p[4] - p[0]) * (p[7] - p[1]) - (p[6] - p[0]) * (p[5] - p[1]));
        if (area2 > FACE_EXACT_AREA2) {
          // Крупные грани (близкий зум) — точное наложение двумя треугольниками
          polyPath(p);
          ctx.fillStyle = f.baseFill;
          ctx.fill();
          drawTexturedTriangle(f.tex, p, f.uv, 0, 1, 2);
          drawTexturedTriangle(f.tex, p, f.uv, 0, 2, 3);
        } else {
          // Светотень уже вшита в текстуру при загрузке
          drawTexturedQuadFast(f.tex, p, f.quadUv);
        }
        if (f.highlight > 0) {
          polyPath(p);
          ctx.fillStyle = f.highlight >= 2 ? 'rgba(255, 226, 160, 0.34)' : 'rgba(255, 226, 160, 0.22)';
          ctx.fill();
          polyPath(p);
          ctx.strokeStyle = f.highlight >= 2 ? 'rgba(255, 224, 162, 0.98)' : 'rgba(246, 214, 152, 0.9)';
          ctx.lineWidth = f.highlight >= 2 ? 1.8 : 1.25;
          ctx.stroke();
        } else {
          polyPath(p);
          ctx.strokeStyle = 'rgba(8, 11, 8, 0.34)';
          ctx.lineWidth = 0.65;
          ctx.stroke();
        }
      } else {
        polyPath(p);
        ctx.fillStyle = f.fill;
        ctx.fill();
        if (f.stroke && f.lineWidth > 0) {
          polyPath(p);
          ctx.strokeStyle = f.stroke;
          ctx.lineWidth = f.lineWidth;
          ctx.stroke();
        }
      }
    }
    lastFaces = activeFaces;
  }

  function polyPath(poly) {
    ctx.beginPath();
    ctx.moveTo(poly[0], poly[1]);
    ctx.lineTo(poly[2], poly[3]);
    ctx.lineTo(poly[4], poly[5]);
    ctx.lineTo(poly[6], poly[7]);
    ctx.closePath();
  }

  // Быстрое наложение текстуры без clip: аффинный параллелограмм по углам 0, 1, 3.
  // Для граней мельче ~30×30 px расхождение с перспективным четырёхугольником незаметно.
  function drawTexturedQuadFast(img, p, q) {
    const x0 = p[0], y0 = p[1];
    const dx1 = p[2] - x0, dy1 = p[3] - y0;
    const dx2 = p[6] - x0, dy2 = p[7] - y0;
    const inv = 1 / q.det;
    const a = (dx1 * q.dv2 - dx2 * q.dv1) * inv;
    const c = (dx2 * q.du1 - dx1 * q.du2) * inv;
    const b = (dy1 * q.dv2 - dy2 * q.dv1) * inv;
    const d = (dy2 * q.du1 - dy1 * q.du2) * inv;
    const e = x0 - a * q.u0 - c * q.v0;
    const f = y0 - b * q.u0 - d * q.v0;
    ctx.setTransform(dpr * a, dpr * b, dpr * c, dpr * d, dpr * e, dpr * f);
    ctx.drawImage(img, 0, 0);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function drawTexturedTriangle(img, poly, uv, ia, ib, ic) {
    const xA = poly[ia * 2], yA = poly[ia * 2 + 1];
    const xB = poly[ib * 2], yB = poly[ib * 2 + 1];
    const xC = poly[ic * 2], yC = poly[ic * 2 + 1];
    const uA = uv[ia][0], vA = uv[ia][1];
    const uB = uv[ib][0], vB = uv[ib][1];
    const uC = uv[ic][0], vC = uv[ic][1];
    const det = (uB - uA) * (vC - vA) - (uC - uA) * (vB - vA);
    if (Math.abs(det) < 1e-9) return;
    const a = ((xB - xA) * (vC - vA) - (xC - xA) * (vB - vA)) / det;
    const c = ((xC - xA) * (uB - uA) - (xB - xA) * (uC - uA)) / det;
    const b = ((yB - yA) * (vC - vA) - (yC - yA) * (vB - vA)) / det;
    const d = ((yC - yA) * (uB - uA) - (yB - yA) * (uC - uA)) / det;
    const e = xA - a * uA - c * vA;
    const f = yA - b * uA - d * vA;
    ctx.save();
    ctx.beginPath();
    ctx.moveTo(xA, yA);
    ctx.lineTo(xB, yB);
    ctx.lineTo(xC, yC);
    ctx.closePath();
    ctx.clip();
    ctx.setTransform(dpr * a, dpr * b, dpr * c, dpr * d, dpr * e, dpr * f);
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(img, 0, 0, 16, 16, 0, 0, 16, 16);
    ctx.restore();
  }

  // ---------------------------------------------------------------------------
  // Picking
  // ---------------------------------------------------------------------------

  function pointInPoly(px, py, poly) {
    let inside = false;
    for (let i = 0, j = poly.length - 2; i < poly.length; j = i, i += 2) {
      const xi = poly[i], yi = poly[i + 1];
      const xj = poly[j], yj = poly[j + 1];
      if (((yi > py) !== (yj > py)) && (px < ((xj - xi) * (py - yi)) / (yj - yi) + xi)) {
        inside = !inside;
      }
    }
    return inside;
  }

  function pickAt(clientX, clientY) {
    const rect = canvas.getBoundingClientRect();
    const x = clientX - rect.left;
    const y = clientY - rect.top;
    for (let i = lastFaces.length - 1; i >= 0; i--) {
      const f = lastFaces[i];
      if (pointInPoly(x, y, f.poly)) {
        return f.meta;
      }
    }
    return null;
  }

  // ---------------------------------------------------------------------------
  // UI builders
  // ---------------------------------------------------------------------------

  function updateTopMeta() {
    const meta = DB.meta;
    $('topMeta').textContent = `${meta.kindCount} храмов · ${meta.variantCount} вариантов · ${meta.uniqueBlocks} материалов`;
    $('railCount').textContent = String(meta.kindCount).padStart(2, '0');
  }

  function renderStructureList() {
    structureList.innerHTML = '';
    kinds.forEach((kindEntry, idx) => {
      const activeVariant = kindEntry.variants[kindEntry.activeVariant || 0];
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'structure-item' + (idx === state.kindIndex ? ' active' : '');
      btn.setAttribute('aria-current', idx === state.kindIndex ? 'true' : 'false');
      btn.innerHTML =
        `<span class="st-item-index">${kindEntry.index}</span>` +
        `<span class="st-item-main">` +
          `<span class="st-item-name">${escapeHtml(kindEntry.title)}</span>` +
          `<span class="st-item-biome">${escapeHtml(kindEntry.biome)}</span>` +
        `</span>` +
        `<span class="st-item-count" title="Твёрдых блоков выбранного размера">${activeVariant.solid}</span>`;
      btn.title = `${kindEntry.title} — ${kindEntry.biome} · ${activeVariant.solid} блоков`;
      btn.addEventListener('click', () => selectKind(idx));
      structureList.appendChild(btn);
    });
  }

  function updateStructureCount() {
    const btn = structureList.children[state.kindIndex];
    if (!btn) return;
    const entry = kinds[state.kindIndex];
    const v = currentKind();
    const countEl = btn.querySelector('.st-item-count');
    if (countEl) countEl.textContent = v.solid;
    btn.title = `${entry.title} — ${entry.biome} · ${v.label.toLowerCase()} · ${v.solid} блоков`;
  }

  function renderVariantTabs() {
    if (!variantTabs) return;
    const entry = kinds[state.kindIndex];
    const active = currentVariantIndex();
    variantTabs.innerHTML = '';
    entry.variants.forEach((v, idx) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'variant-tab' + (idx === active ? ' active' : '');
      btn.setAttribute('role', 'tab');
      btn.setAttribute('aria-selected', idx === active ? 'true' : 'false');
      btn.setAttribute('aria-controls', 'viewerPanel');
      btn.tabIndex = idx === active ? 0 : -1;
      btn.title = `${v.label} · ${v.width}×${v.height}×${v.length} · ${v.solid} блоков, после руин ≈${v.expectedPost}`;
      btn.innerHTML =
        `<span class="vt-name">${escapeHtml(v.label)}</span>` +
        `<span class="vt-count">${v.solid}</span>`;
      btn.addEventListener('click', () => selectVariant(idx));
      btn.addEventListener('keydown', (e) => {
        let next = idx;
        if (e.key === 'ArrowRight') next = (idx + 1) % entry.variants.length;
        else if (e.key === 'ArrowLeft') next = (idx - 1 + entry.variants.length) % entry.variants.length;
        else if (e.key === 'Home') next = 0;
        else if (e.key === 'End') next = entry.variants.length - 1;
        else return;
        e.preventDefault();
        selectVariant(next);
        const tabs = variantTabs.querySelectorAll('.variant-tab');
        if (tabs[next]) tabs[next].focus();
      });
      variantTabs.appendChild(btn);
    });
  }

  function renderHeader() {
    const kind = currentKind();
    $('structureTitle').textContent = kind.title;
    $('structureBiome').textContent = kind.biome;
    $('structureIdea').textContent = kind.idea;
    const dimsEl = $('railDims');
    if (dimsEl) dimsEl.textContent = `${kind.width} × ${kind.height} × ${kind.length}`;
    $('structureFacts').innerHTML =
      `<span>${kind.solid} блоков</span>` +
      `<span title="Ожидаемо после случайных разрушений">≈${kind.expectedPost} после руин</span>` +
      `<span>${kind.width} × ${kind.height} × ${kind.length}</span>` +
      `<span title="Шанс повреждения блоков: внешние ${Math.round(kind.outerChance * 100)}%, внутренние ${Math.round(kind.innerChance * 100)}%">руины ${Math.round(kind.outerChance * 100)}% / ${Math.round(kind.innerChance * 100)}%</span>`;
  }

  function layerLabel(yIndex) {
    const rel = yIndex - currentKind().anchor[1];
    return `Y ${fmtSigned(rel)}`;
  }

  function metaVisible(meta) {
    if (!meta) return false;
    if (meta.type === 'ghost') return state.showGhosts;
    return state.visibleLayers.has(meta.yIndex) && !state.hiddenBlocks.has(meta.item.short);
  }

  function clearHiddenSelection() {
    if (state.selected && !metaVisible(state.selected)) {
      state.selected = null;
      updateBlockInfo();
    }
    if (state.hover && !metaVisible(state.hover)) {
      state.hover = null;
      updateHoverChip();
      canvas.classList.remove('is-hover');
    }
  }

  function renderLayers() {
    const kind = currentKind();
    layerList.innerHTML = '';
    for (let yIndex = kind.height - 1; yIndex >= 0; yIndex--) {
      const count = kind.layerCounts[yIndex];
      const pct = Math.max(3, Math.round((count / kind.maxLayer) * 100));
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'layer-row';
      btn.dataset.y = String(yIndex);
      btn.innerHTML =
        `<span class="layer-box" aria-hidden="true"></span>` +
        `<span class="layer-name">${layerLabel(yIndex)}</span>` +
        `<span class="layer-bar"><span class="layer-fill" style="width:${pct}%"></span></span>` +
        `<span class="layer-count">${count}</span>`;
      btn.addEventListener('click', () => {
        if (state.visibleLayers.has(yIndex)) {
          state.visibleLayers.delete(yIndex);
        } else {
          state.visibleLayers.add(yIndex);
        }
        clearHiddenSelection();
        syncLayerRows();
        requestRender();
      });
      layerList.appendChild(btn);
    }
    syncLayerRows();
  }

  function syncLayerRows() {
    for (const btn of layerList.querySelectorAll('.layer-row')) {
      const yIndex = Number(btn.dataset.y);
      const on = state.visibleLayers.has(yIndex);
      btn.classList.toggle('on', on);
      btn.classList.toggle('off', !on);
      btn.setAttribute('aria-pressed', on ? 'true' : 'false');
      btn.title = `${layerLabel(yIndex)} · ${on ? 'скрыть слой' : 'показать слой'}`;
    }
  }

  function renderPalette() {
    const kind = currentKind();
    paletteList.innerHTML = '';
    const rows = new Map();
    for (const item of kind.palette) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'palette-row';
      btn.dataset.short = item.short;
      btn.title = `${item.id} · клик — скрыть/показать, наведение — подсветить`;
      btn.innerHTML =
        `<span class="swatch" style="${swatchStyle(item)}"></span>` +
        `<span class="palette-name">${escapeHtml(item.name)}</span>` +
        `<span class="palette-count">${item.count}</span>`;
      btn.addEventListener('click', () => {
        if (state.hiddenBlocks.has(item.short)) {
          state.hiddenBlocks.delete(item.short);
        } else {
          state.hiddenBlocks.add(item.short);
        }
        clearHiddenSelection();
        if (window.matchMedia && window.matchMedia('(hover: none)').matches) {
          state.hoverPalette = null;
          btn.classList.remove('hot');
        }
        syncPaletteRows();
        requestRender();
      });
      const enter = () => {
        state.hoverPalette = item.short;
        btn.classList.add('hot');
        requestRender();
      };
      const leave = () => {
        if (state.hoverPalette === item.short) {
          state.hoverPalette = null;
        }
        btn.classList.remove('hot');
        requestRender();
      };
      btn.addEventListener('pointerenter', (e) => {
        if (e.pointerType === 'mouse') enter();
      });
      btn.addEventListener('pointerleave', (e) => {
        if (e.pointerType === 'mouse') leave();
      });
      btn.addEventListener('focus', () => {
        if (btn.matches(':focus-visible')) enter();
      });
      btn.addEventListener('blur', leave);
      rows.set(item.short, btn);
      paletteList.appendChild(btn);
    }
    paletteRows = rows;
    syncPaletteRows();
  }

  let paletteRows = new Map();

  function syncPaletteRows() {
    for (const [short, btn] of paletteRows) {
      const hidden = state.hiddenBlocks.has(short);
      btn.classList.toggle('off', hidden);
      btn.setAttribute('aria-pressed', hidden ? 'false' : 'true');
    }
  }

  function updateExplodeUI() {
    explodeInput.value = String(state.explode);
    explodeOut.textContent = `${Math.round(state.explode * 100)}%`;
  }

  function updateHoverChip() {
    const meta = state.hover;
    if (!meta) {
      hoverChip.classList.remove('visible');
      hoverChip.textContent = '';
      return;
    }
    const kind = currentKind();
    const anchor = kind.anchor;
    let text;
    if (meta.type === 'ghost') {
      text = meta.ghost === 'core'
        ? 'Ядро храма · X 0, Y 0, Z 0'
        : `Пласт раскопа · X ${fmtSigned(meta.offset[0])}, Y ${fmtSigned(meta.offset[1])}, Z ${fmtSigned(meta.offset[2])}`;
    } else {
      text = `${meta.item.name} · X ${fmtSigned(meta.x - anchor[0])}, Y ${fmtSigned(meta.yIndex - anchor[1])}, Z ${fmtSigned(meta.z - anchor[2])}`;
    }
    hoverChip.textContent = text;
    hoverChip.classList.add('visible');
  }

  function updateBlockInfo() {
    const kind = currentKind();
    const sel = state.selected;
    clearSelectionBtn.hidden = !sel;
    if (!sel) {
      blockInfo.innerHTML = '<p class="block-hint">Кликни по блоку на модели — покажу координаты, слой и материал. Клик по пустому месту или Esc снимает выбор. Наведи на строку палитры, чтобы подсветить все такие блоки.</p>';
      return;
    }
    if (sel.type === 'ghost') {
      const anchor = kind.anchor;
      const core = sel.ghost === 'core';
      const name = core ? 'Ядро храма' : 'Пласт раскопа';
      const id = core ? CORE_IDS[kind.id] : 'antiquarium:dig_site';
      const coords = core
        ? `<span><em>X</em>0</span><span><em>Y</em>0</span><span><em>Z</em>0</span>`
        : `<span><em>X</em>${fmtSigned(sel.offset[0])}</span><span><em>Y</em>${fmtSigned(sel.offset[1])}</span><span><em>Z</em>${fmtSigned(sel.offset[2])}</span>`;
      const swatch = core
        ? 'linear-gradient(135deg, rgb(238,196,122), rgb(176,128,62))'
        : 'linear-gradient(135deg, rgb(132,212,198), rgb(66,128,116))';
      const metaText = core
        ? `Центр структуры · клетка сетки ${anchor[0]}, ${anchor[1]}, ${anchor[2]} · ставится после шаблона`
        : `Форма «${escapeHtml(kind.shape.title)}» · ${kind.shape.offsets.length} пластов · слой Y ${fmtSigned(sel.offset[1])}`;
      blockInfo.innerHTML =
        `<div class="block-card">` +
          `<span class="swatch" style="background:${swatch}"></span>` +
          `<div><div class="block-name">${name}</div><div class="block-id">${id}</div></div>` +
          `<div class="block-coords">${coords}</div>` +
          `<p class="block-meta">${metaText}</p>` +
        `</div>`;
      return;
    }
    const item = sel.item;
    const anchor = kind.anchor;
    const relX = sel.x - anchor[0];
    const relY = sel.yIndex - anchor[1];
    const relZ = sel.z - anchor[2];
    blockInfo.innerHTML =
      `<div class="block-card">` +
        `<span class="swatch" style="${swatchStyle(item)}"></span>` +
        `<div><div class="block-name">${escapeHtml(item.name)}</div><div class="block-id">${item.id}</div></div>` +
        `<div class="block-coords">` +
          `<span><em>X</em>${fmtSigned(relX)}</span>` +
          `<span><em>Y</em>${fmtSigned(relY)}</span>` +
          `<span><em>Z</em>${fmtSigned(relZ)}</span>` +
        `</div>` +
        `<p class="block-meta">Слой Y ${fmtSigned(relY)} · сетка ${sel.x}, ${sel.yIndex}, ${sel.z} · в структуре ${item.count} шт.</p>` +
      `</div>`;
  }

  function resetCamera() {
    const kind = currentKind();
    state.camera.yaw = DEFAULT_VIEW.yaw;
    state.camera.pitch = DEFAULT_VIEW.pitch;
    state.camera.dist = kind.viewDist || DEFAULT_VIEW.dist;
    state.camera.target.x = 0;
    state.camera.target.y = kind.centerY;
    state.camera.target.z = 0;
  }

  function resetTransient() {
    const kind = currentKind();
    state.visibleLayers = new Set(Array.from({ length: kind.height }, (_, i) => i));
    state.hiddenBlocks = new Set();
    state.explode = 0;
    state.selected = null;
    state.hover = null;
    state.hoverPalette = null;
    canvas.classList.remove('is-hover');
    resetCamera();
    updateExplodeUI();
    renderHeader();
    renderVariantTabs();
    renderLayers();
    renderPalette();
    updateHoverChip();
    updateBlockInfo();
    requestRender();
  }

  function selectKind(index) {
    state.kindIndex = index;
    state.variantIndex = kinds[index].activeVariant || 0;
    for (const el of structureList.children) {
      el.classList.remove('active');
      el.setAttribute('aria-current', 'false');
    }
    if (structureList.children[index]) {
      structureList.children[index].classList.add('active');
      structureList.children[index].setAttribute('aria-current', 'true');
    }
    resetTransient();
    updateStructureCount();
  }

  function selectVariant(variantIndex) {
    state.variantIndex = variantIndex;
    kinds[state.kindIndex].activeVariant = variantIndex;
    resetTransient();
    updateStructureCount();
  }

  function zoomLimits() {
    const base = currentKind().viewDist || DEFAULT_VIEW.dist;
    return [base * 0.42, base * 2.0];
  }

  function setZoom(dist) {
    const [lo, hi] = zoomLimits();
    state.camera.dist = clamp(dist, lo, hi);
  }

  // ---------------------------------------------------------------------------
  // Input
  // ---------------------------------------------------------------------------

  function panCamera(dx, dy) {
    if (!lastView) return;
    const wpp = lastView.dist / lastView.focal;
    const right = lastView.right;
    const up = lastView.up;
    const target = state.camera.target;
    target.x += (-right.x * dx + up.x * dy) * wpp;
    target.y += (-right.y * dx + up.y * dy) * wpp;
    target.z += (-right.z * dx + up.z * dy) * wpp;
  }

  function touchPair() {
    const pts = Array.from(touchPointers.values());
    if (pts.length < 2) return null;
    return {
      dist: Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y),
      midX: (pts[0].x + pts[1].x) / 2,
      midY: (pts[0].y + pts[1].y) / 2
    };
  }

  function startTouchRotate(pointerId, x, y, moved) {
    state.drag = {
      mode: 'rotate', touch: true, pointerId,
      startX: x, startY: y, lastX: x, lastY: y,
      moved
    };
    canvas.classList.add('dragging');
  }

  canvas.addEventListener('pointerdown', (e) => {
    if (e.pointerType === 'touch') {
      e.preventDefault();
      try { canvas.setPointerCapture(e.pointerId); } catch (err) { /* noop */ }
      touchPointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      if (touchPointers.size === 1) {
        startTouchRotate(e.pointerId, e.clientX, e.clientY, false);
        state.hover = null;
        updateHoverChip();
      } else if (touchPointers.size === 2) {
        const pair = touchPair();
        if (pair) {
          state.drag = {
            mode: 'pinch', touch: true, pointerId: -1, moved: true,
            prevDist: pair.dist, prevMidX: pair.midX, prevMidY: pair.midY
          };
        }
      }
      requestRender();
      return;
    }
    if (state.drag) return;
    let mode = null;
    if (e.button === 0 && !e.shiftKey) mode = 'rotate';
    else if (e.button === 2 || e.button === 1 || (e.button === 0 && e.shiftKey)) mode = 'pan';
    if (!mode) return;
    e.preventDefault();
    try { canvas.setPointerCapture(e.pointerId); } catch (err) { /* noop */ }
    canvas.classList.add('dragging');
    state.drag = {
      mode, pointerId: e.pointerId,
      startX: e.clientX, startY: e.clientY,
      lastX: e.clientX, lastY: e.clientY,
      moved: false
    };
    state.hover = null;
    updateHoverChip();
    requestRender();
  });

  canvas.addEventListener('pointermove', (e) => {
    if (e.pointerType === 'touch') {
      if (!touchPointers.has(e.pointerId)) return;
      e.preventDefault();
      touchPointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      const d = state.drag;
      if (d && d.mode === 'pinch' && touchPointers.size >= 2) {
        const pair = touchPair();
        if (pair && pair.dist > 1 && d.prevDist > 1) {
          setZoom(state.camera.dist * (d.prevDist / pair.dist));
          panCamera(pair.midX - d.prevMidX, pair.midY - d.prevMidY);
          d.prevDist = pair.dist;
          d.prevMidX = pair.midX;
          d.prevMidY = pair.midY;
          requestRender();
        }
        return;
      }
      if (d && d.mode === 'rotate' && d.pointerId === e.pointerId) {
        const dx = e.clientX - d.lastX;
        const dy = e.clientY - d.lastY;
        d.lastX = e.clientX;
        d.lastY = e.clientY;
        if (Math.hypot(e.clientX - d.startX, e.clientY - d.startY) > 4) {
          d.moved = true;
        }
        state.camera.yaw -= dx * 0.0075;
        state.camera.pitch = clamp(state.camera.pitch + dy * 0.0065, 0.06, 1.36);
        requestRender();
      }
      return;
    }
    if (state.drag && state.drag.pointerId === e.pointerId) {
      const d = state.drag;
      const dx = e.clientX - d.lastX;
      const dy = e.clientY - d.lastY;
      d.lastX = e.clientX;
      d.lastY = e.clientY;
      if (Math.hypot(e.clientX - d.startX, e.clientY - d.startY) > 4) {
        d.moved = true;
      }
      if (d.mode === 'rotate') {
        state.camera.yaw -= dx * 0.0075;
        state.camera.pitch = clamp(state.camera.pitch + dy * 0.0065, 0.06, 1.36);
      } else {
        panCamera(dx, dy);
      }
      requestRender();
      return;
    }
    if (e.pointerType === 'mouse' || e.pointerType === 'pen') {
      const hit = pickAt(e.clientX, e.clientY);
      if (!sameMeta(hit, state.hover)) {
        state.hover = hit;
        canvas.classList.toggle('is-hover', !!hit);
        updateHoverChip();
        requestRender();
      }
    }
  });

  function endDrag(e) {
    if (e.pointerType === 'touch') {
      touchPointers.delete(e.pointerId);
      try { canvas.releasePointerCapture(e.pointerId); } catch (err) { /* noop */ }
      if (touchPointers.size === 1) {
        const rest = touchPointers.entries().next().value;
        startTouchRotate(rest[0], rest[1].x, rest[1].y, true);
        return;
      }
      if (touchPointers.size === 0) {
        const d = state.drag;
        state.drag = null;
        canvas.classList.remove('dragging');
        if (d && d.mode === 'rotate' && !d.moved && e.type === 'pointerup') {
          const hit = pickAt(e.clientX, e.clientY);
          state.selected = sameMeta(hit, state.selected) ? null : hit;
          updateBlockInfo();
          state.hover = null;
          updateHoverChip();
          canvas.classList.remove('is-hover');
        }
        requestRender();
      }
      return;
    }
    const d = state.drag;
    if (!d || d.pointerId !== e.pointerId) return;
    state.drag = null;
    canvas.classList.remove('dragging');
    try { canvas.releasePointerCapture(e.pointerId); } catch (err) { /* noop */ }
    if (!d.moved && d.mode === 'rotate' && e.type === 'pointerup') {
      const hit = pickAt(e.clientX, e.clientY);
      state.selected = sameMeta(hit, state.selected) ? null : hit;
      updateBlockInfo();
      state.hover = hit;
      updateHoverChip();
      canvas.classList.toggle('is-hover', !!hit);
    }
    requestRender();
  }

  canvas.addEventListener('pointerup', endDrag);
  canvas.addEventListener('pointercancel', endDrag);
  canvas.addEventListener('pointerleave', () => {
    if (!state.drag && state.hover) {
      state.hover = null;
      canvas.classList.remove('is-hover');
      updateHoverChip();
      requestRender();
    }
  });
  canvas.addEventListener('contextmenu', (e) => e.preventDefault());
  canvas.addEventListener('wheel', (e) => {
    e.preventDefault();
    const unit = e.deltaMode === 1 ? 16 : e.deltaMode === 2 ? canvasH : 1;
    setZoom(state.camera.dist * Math.exp(e.deltaY * unit * 0.0011));
    requestRender();
  }, { passive: false });

  canvas.addEventListener('keydown', (e) => {
    let handled = true;
    const step = 0.14;
    switch (e.key) {
      case 'ArrowLeft':
        state.camera.yaw += step;
        break;
      case 'ArrowRight':
        state.camera.yaw -= step;
        break;
      case 'ArrowUp':
        state.camera.pitch = clamp(state.camera.pitch + 0.1, 0.06, 1.36);
        break;
      case 'ArrowDown':
        state.camera.pitch = clamp(state.camera.pitch - 0.1, 0.06, 1.36);
        break;
      case '+':
      case '=':
        setZoom(state.camera.dist * 0.88);
        break;
      case '-':
      case '_':
        setZoom(state.camera.dist * 1.14);
        break;
      case 'Home':
      case '0':
        resetCamera();
        break;
      case 'Enter': {
        const rect = canvas.getBoundingClientRect();
        const cx = rect.left + canvasW / 2;
        const cy = rect.top + canvasH * (canvasW < 640 ? 0.67 : 0.57);
        const hit = pickAt(cx, cy);
        state.selected = sameMeta(hit, state.selected) ? null : hit;
        updateBlockInfo();
        break;
      }
      default:
        handled = false;
    }
    if (handled) {
      e.preventDefault();
      requestRender();
    }
  });

  // Toolbar
  $('btnRotate').addEventListener('click', (e) => {
    state.autoRotate = !state.autoRotate;
    e.currentTarget.setAttribute('aria-pressed', state.autoRotate ? 'true' : 'false');
    requestRender();
  });
  $('btnReset').addEventListener('click', () => {
    resetCamera();
    requestRender();
  });
  $('btnZoomIn').addEventListener('click', () => {
    setZoom(state.camera.dist * 0.86);
    requestRender();
  });
  $('btnZoomOut').addEventListener('click', () => {
    setZoom(state.camera.dist * 1.16);
    requestRender();
  });

  $('layersAll').addEventListener('click', () => {
    const kind = currentKind();
    state.visibleLayers = new Set(Array.from({ length: kind.height }, (_, i) => i));
    syncLayerRows();
    requestRender();
  });
  $('paletteAll').addEventListener('click', () => {
    state.hiddenBlocks.clear();
    syncPaletteRows();
    requestRender();
  });
  clearSelectionBtn.addEventListener('click', () => {
    state.selected = null;
    updateBlockInfo();
    requestRender();
  });

  explodeInput.addEventListener('input', () => {
    state.explode = Number(explodeInput.value);
    updateExplodeUI();
    requestRender();
  });
  ghostsInput.addEventListener('change', () => {
    state.showGhosts = ghostsInput.checked;
    clearHiddenSelection();
    requestRender();
  });
  window.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && state.selected) {
      state.selected = null;
      updateBlockInfo();
      requestRender();
    }
  });

  // ---------------------------------------------------------------------------
  // Init
  // ---------------------------------------------------------------------------

  updateTopMeta();
  renderStructureList();
  // Заранее загружаем все официальные текстуры блоков (все варианты)
  for (const entry of kinds) {
    for (const variant of entry.variants) {
      for (const item of variant.palette) {
        if (!item.textures) continue;
        getTexture(item.textures.top);
        getTexture(item.textures.side);
        getTexture(item.textures.bottom);
      }
    }
  }
  if ('ResizeObserver' in window) {
    new ResizeObserver(resizeCanvas).observe(stage);
  }
  window.addEventListener('resize', resizeCanvas);
  // Выставить размеры до первого выбора структуры
  const rect = stage.getBoundingClientRect();
  canvasW = Math.max(1, Math.round(rect.width));
  canvasH = Math.max(1, Math.round(rect.height));
  dpr = Math.min(window.devicePixelRatio || 1, 2);
  canvas.width = Math.round(canvasW * dpr);
  canvas.height = Math.round(canvasH * dpr);
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  selectKind(0);
  resizeCanvas();
})();
