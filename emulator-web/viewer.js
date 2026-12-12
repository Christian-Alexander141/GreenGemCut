// GreenGemCut – Schliff-Emulator: shows a stone compiled from Greencode (format "greengemcut-gem", version 1).
// Licensed under Apache-2.0, see LICENSE in the GreenGemCut repository.
//
// Draws the stone with the 2D canvas API and no third-party code, so an exported HTML file works offline and
// loads nothing from the internet (ADR 0012). A cut stone is convex (an intersection of facet planes), so drawing
// only the facets that face the camera is already a correct hidden-surface removal.
//
// Model coordinates: z = stone axis (crown up), index 0 along +x, millimetres.
(() => {
  'use strict';

  const KIND_COLORS = {
    pavilion: [0x2f, 0x8f, 0x5b],
    girdle: [0x9f, 0xb3, 0xa8],
    crown: [0x52, 0xc0, 0x85],
    table: [0x8e, 0xe0, 0xb2],
    raw: [0xd0, 0x4a, 0x3a],
  };
  const OTHER_COLOR = [0x88, 0x88, 0x88];
  const HIGHLIGHT = [0xff, 0xc8, 0x57];
  const EDGE_COLOR = '#14402a';
  const FIELD_OF_VIEW = (35 * Math.PI) / 180;
  const MAX_ELEVATION = (89.9 * Math.PI) / 180;

  // All visible texts in both languages (ADR 0018); chosen by <html lang>.
  const STRINGS = {
    de: {
      title: 'GreenGemCut – Schliff-Emulator',
      hint: 'Ziehen: drehen · Mausrad: zoomen · Klick: Facette anzeigen',
      viewCrown: 'Krone',
      viewPavilion: 'Pavillon',
      viewSide: 'Seite',
      viewPerspective: 'Schräg',
      dropTitle: 'GreenGemCut – Schliff-Emulator',
      dropHint: 'JSON-Datei hierher ziehen',
      dropMade: 'erstellt mit',
      dropCmd: 'greencode build schliff.grcode --export json',
      materialUnknown: 'Material unbekannt',
      gear: 'Teilscheibe',
      symmetry: 'Symmetrie',
      facets: 'Facetten',
      size: 'L × B × H',
      crownHeight: 'Kronenhöhe',
      pavilionDepth: 'Pavillontiefe',
      girdle: 'Rondiste',
      table: 'Tafel',
      volume: 'Volumen',
      weight: 'Gewicht',
      criticalAngle: 'Kritischer Winkel',
      tier: 'Etage',
      angle: 'Winkel',
      area: 'Fläche',
      corners: 'Ecken',
      tableAngle: '0° (Tafel)',
      kindLabels: { pavilion: 'Pavillon', girdle: 'Rondiste', crown: 'Krone', table: 'Tafel', raw: 'Rohblock' },
      noFile: 'Keine GreenGemCut-Datei (format "greengemcut-gem" erwartet).',
      badVersion: (v) => `Dateiversion ${v} wird nicht unterstützt.`,
    },
    en: {
      title: 'GreenGemCut – cut emulator',
      hint: 'Drag: rotate · mouse wheel: zoom · click: show facet',
      viewCrown: 'Crown',
      viewPavilion: 'Pavilion',
      viewSide: 'Side',
      viewPerspective: 'Perspective',
      dropTitle: 'GreenGemCut – cut emulator',
      dropHint: 'Drag a JSON file here',
      dropMade: 'created with',
      dropCmd: 'greencode build stone.grcode --export json',
      materialUnknown: 'Material unknown',
      gear: 'index gear',
      symmetry: 'symmetry',
      facets: 'Facets',
      size: 'L × W × H',
      crownHeight: 'Crown height',
      pavilionDepth: 'Pavilion depth',
      girdle: 'Girdle',
      table: 'Table',
      volume: 'Volume',
      weight: 'Weight',
      criticalAngle: 'Critical angle',
      tier: 'Section',
      angle: 'Angle',
      area: 'Area',
      corners: 'Corners',
      tableAngle: '0° (table)',
      kindLabels: { pavilion: 'Pavilion', girdle: 'Girdle', crown: 'Crown', table: 'Table', raw: 'Raw block' },
      noFile: 'Not a GreenGemCut file (format "greengemcut-gem" expected).',
      badVersion: (v) => `File version ${v} is not supported.`,
    },
  };
  const lang = (document.documentElement.lang || 'de').toLowerCase().startsWith('en') ? 'en' : 'de';
  const T = STRINGS[lang];

  // Lights in model coordinates: a sky/ground hemisphere along the stone axis and three directional lights.
  const SKY = [1, 1, 1];
  const GROUND = [0x9f / 255, 0xb0 / 255, 0xa6 / 255];
  const LIGHTS = [
    { direction: normalize([3, -4, 5]), strength: 0.62, specular: true }, // key light
    { direction: normalize([-4, 3, -2]), strength: 0.22, specular: false }, // rim light
    { direction: normalize([2, -1, -5]), strength: 0.4, specular: false }, // pavilion view
  ];

  const fmt = (value, digits = 2) =>
    value == null ? '–' : value.toLocaleString(lang === 'en' ? 'en-US' : 'de-DE', { minimumFractionDigits: digits, maximumFractionDigits: digits });

  function sub(a, b) {
    return [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
  }
  function add(a, b) {
    return [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
  }
  function scale(a, s) {
    return [a[0] * s, a[1] * s, a[2] * s];
  }
  function dot(a, b) {
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
  }
  function cross(a, b) {
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
  }
  function normalize(a) {
    const length = Math.hypot(a[0], a[1], a[2]) || 1;
    return [a[0] / length, a[1] / length, a[2] / length];
  }

  const viewport = document.getElementById('viewport');
  const canvas = document.createElement('canvas');
  canvas.style.width = '100%';
  canvas.style.height = '100%';
  canvas.style.display = 'block';
  canvas.style.touchAction = 'none';
  viewport.appendChild(canvas);
  const context = canvas.getContext('2d');

  // Orbit camera around `target`: azimuth and elevation of the camera as seen from the target, distance in mm.
  const camera = { azimuth: 0, elevation: 0, distance: 10, target: [0, 0, 0] };
  let gem = null; // { data, facets: [{ facet, normal, vertices }], center, radius }
  let selected = -1;
  let frameRequested = false;

  function requestFrame() {
    if (frameRequested) return;
    frameRequested = true;
    requestAnimationFrame(() => {
      frameRequested = false;
      draw();
    });
  }

  function resize() {
    const ratio = window.devicePixelRatio || 1;
    canvas.width = Math.max(1, Math.round(viewport.clientWidth * ratio));
    canvas.height = Math.max(1, Math.round(viewport.clientHeight * ratio));
    requestFrame();
  }
  window.addEventListener('resize', resize);

  /** Camera position and orthonormal basis (right, up, forward). */
  function cameraFrame() {
    const ce = Math.cos(camera.elevation);
    const offset = [ce * Math.cos(camera.azimuth), ce * Math.sin(camera.azimuth), Math.sin(camera.elevation)];
    const eye = add(camera.target, scale(offset, camera.distance));
    const forward = scale(offset, -1);
    const right = normalize(cross(forward, [0, 0, 1]));
    const up = cross(right, forward);
    return { eye, right, up, forward };
  }

  function focalLength() {
    return canvas.height / 2 / Math.tan(FIELD_OF_VIEW / 2);
  }

  function shade(base, normal, toEye) {
    const hemisphere = (normal[2] + 1) / 2;
    let light = 0.42;
    const result = [0, 0, 0];
    let specular = 0;
    for (const source of LIGHTS) {
      const lambert = dot(normal, source.direction);
      if (lambert <= 0) continue;
      light += lambert * source.strength;
      if (source.specular) {
        const halfway = normalize(add(source.direction, toEye));
        specular += Math.pow(Math.max(0, dot(normal, halfway)), 90) * 0.35;
      }
    }
    for (let k = 0; k < 3; k++) {
      const ambient = GROUND[k] + (SKY[k] - GROUND[k]) * hemisphere;
      const value = (base[k] / 255) * light * (0.55 + 0.45 * ambient) + specular * 0.6;
      result[k] = Math.round(Math.min(1, value) * 255);
    }
    return `rgb(${result[0]}, ${result[1]}, ${result[2]})`;
  }

  /** Facets facing the camera, projected to canvas pixels, farthest first. */
  function visibleFacets() {
    const { eye, right, up, forward } = cameraFrame();
    const focal = focalLength();
    const cx = canvas.width / 2;
    const cy = canvas.height / 2;
    const result = [];
    gem.facets.forEach((entry, index) => {
      const toEye = sub(eye, entry.vertices[0]);
      if (dot(entry.normal, toEye) <= 0) return;
      let depth = 0;
      const points = [];
      for (const vertex of entry.vertices) {
        const v = sub(vertex, eye);
        const z = Math.max(1e-6, dot(v, forward));
        points.push([cx + (dot(v, right) / z) * focal, cy - (dot(v, up) / z) * focal]);
        depth += z;
      }
      result.push({ index, entry, points, depth: depth / points.length, toEye: normalize(toEye) });
    });
    return result.sort((a, b) => b.depth - a.depth);
  }

  function draw() {
    context.setTransform(1, 0, 0, 1, 0, 0);
    context.clearRect(0, 0, canvas.width, canvas.height);
    if (!gem) return;
    const ratio = window.devicePixelRatio || 1;
    context.lineJoin = 'round';
    context.lineWidth = ratio;
    context.strokeStyle = EDGE_COLOR;
    for (const { index, entry, points, toEye } of visibleFacets()) {
      const base = index === selected ? HIGHLIGHT : KIND_COLORS[entry.facet.kind] ?? OTHER_COLOR;
      context.beginPath();
      points.forEach(([x, y], i) => (i === 0 ? context.moveTo(x, y) : context.lineTo(x, y)));
      context.closePath();
      context.fillStyle = shade(base, entry.normal, toEye);
      context.fill();
      context.stroke();
    }
  }

  function buildGem(data) {
    const all = data.facets.flatMap((facet) => facet.vertices);
    const low = [0, 1, 2].map((k) => Math.min(...all.map((p) => p[k])));
    const high = [0, 1, 2].map((k) => Math.max(...all.map((p) => p[k])));
    const center = scale(add(low, high), 0.5);
    const radius = Math.max(1e-3, Math.hypot(...sub(high, low)) / 2);
    const facets = data.facets.map((facet) => {
      // Normals point outwards; checked against the centre in case a file has them reversed.
      let normal = normalize(facet.normal);
      if (dot(normal, sub(facet.vertices[0], center)) < 0) normal = scale(normal, -1);
      return { facet, normal, vertices: facet.vertices };
    });
    return { facets, center, radius };
  }

  function setView(name) {
    if (!gem) return;
    const views = {
      crown: [-Math.PI / 2, MAX_ELEVATION],
      pavilion: [-Math.PI / 2, -MAX_ELEVATION],
      side: [-Math.PI / 2, 0],
      perspective: [Math.atan2(-0.68, 0.62), Math.asin(0.38 / Math.hypot(0.62, 0.38, 0.68))],
    };
    [camera.azimuth, camera.elevation] = views[name];
    camera.distance = gem.radius * 3.6;
    camera.target = gem.center.slice();
    requestFrame();
  }

  function showGem(data) {
    if (data?.format !== 'greengemcut-gem') throw new Error(T.noFile);
    if (data.version !== 1) throw new Error(T.badVersion(data.version));
    gem = { data, ...buildGem(data) };
    selected = -1;
    document.getElementById('facet').style.display = 'none';
    showInfo(data);
    const requested = new URLSearchParams(location.hash.slice(1)).get('view');
    setView(['crown', 'pavilion', 'side', 'perspective'].includes(requested) ? requested : 'perspective');
    document.getElementById('drop').classList.remove('active');
    document.getElementById('info').hidden = false;
    document.getElementById('views').hidden = false;
    document.title = `${data.name} – GreenGemCut`;
  }

  function table(element, rows) {
    element.replaceChildren(
      ...rows.map(([key, value]) => {
        const row = document.createElement('tr');
        for (const text of [key, value]) {
          const cell = document.createElement('td');
          cell.textContent = text;
          row.appendChild(cell);
        }
        return row;
      }),
    );
  }

  function showInfo(data) {
    const m = data.measurements;
    const pct = (part) => fmt((part / m.width) * 100, 1);
    // German name in "name", English in "nameEn" (if present); English page shows the English name.
    const nameOf = (entry) => (lang === 'en' && entry?.nameEn != null ? entry.nameEn : entry?.name);
    document.getElementById('title').textContent = data.name;
    // Design metadata from the script (designer/date as written), under the name when present.
    const designParts = [data.designer, data.date].filter((part) => part != null && part !== '');
    const designEl = document.getElementById('design');
    designEl.textContent = designParts.join(' · ');
    designEl.hidden = designParts.length === 0;
    document.getElementById('subtitle').textContent =
      `${nameOf(data.material) ?? T.materialUnknown} · ${T.gear} ${data.gear} · ${T.symmetry} ${data.symmetry}`;
    const rows = [
      [T.facets, `${m.facetCount}`],
      [T.size, `${fmt(m.length)} × ${fmt(m.width)} × ${fmt(m.totalHeight)} mm`],
      [T.crownHeight, `${fmt(m.crownHeight)} mm (${pct(m.crownHeight)} %)`],
      [T.pavilionDepth, `${fmt(m.pavilionDepth)} mm (${pct(m.pavilionDepth)} %)`],
      [T.girdle, `${fmt(m.girdleThickness)} mm`],
      [T.table, m.tableRatio == null ? '–' : `${fmt(m.tableRatio * 100, 1)} %`],
      [T.volume, `${fmt(m.volume)} mm³`],
      [T.weight, m.caratWeight == null ? '–' : `${lang === 'en' ? 'approx. ' : 'ca. '}${fmt(m.caratWeight)} ct`],
    ];
    if (data.material) rows.push([T.criticalAngle, `${fmt(data.material.criticalAngle, 1)}°`]);
    table(document.getElementById('measurements'), rows);
  }

  function selectFacet(facetIndex) {
    selected = facetIndex;
    const panel = document.getElementById('facet');
    if (facetIndex < 0) {
      panel.style.display = 'none';
    } else {
      const facet = gem.data.facets[facetIndex];
      document.getElementById('facet-title').textContent = facet.index == null ? facet.name : `${facet.name} · Index ${facet.index}`;
      table(document.getElementById('facet-details'), [
        [T.tier, T.kindLabels[facet.kind] ?? facet.kind],
        [T.angle, facet.angle == null ? T.tableAngle : `${fmt(facet.angle)}°`],
        [T.area, `${fmt(facet.area, 3)} mm²`],
        [T.corners, `${facet.vertices.length}`],
      ]);
      panel.style.display = 'block';
    }
    requestFrame();
  }

  function insidePolygon(x, y, points) {
    let inside = false;
    for (let i = 0, j = points.length - 1; i < points.length; j = i++) {
      const [xi, yi] = points[i];
      const [xj, yj] = points[j];
      if (yi > y !== yj > y && x < ((xj - xi) * (y - yi)) / (yj - yi) + xi) inside = !inside;
    }
    return inside;
  }

  function facetAt(clientX, clientY) {
    const rect = canvas.getBoundingClientRect();
    const ratio = canvas.width / rect.width;
    const x = (clientX - rect.left) * ratio;
    const y = (clientY - rect.top) * ratio;
    const hit = visibleFacets()
      .reverse()
      .find((candidate) => insidePolygon(x, y, candidate.points));
    return hit ? hit.index : -1;
  }

  // Mouse and touch: drag rotates, right button or Shift+drag pans, wheel zooms, a click selects a facet.
  let drag = null;
  canvas.addEventListener('contextmenu', (e) => e.preventDefault());
  canvas.addEventListener('pointerdown', (e) => {
    canvas.setPointerCapture(e.pointerId);
    drag = { x: e.clientX, y: e.clientY, startX: e.clientX, startY: e.clientY, pan: e.button === 2 || e.shiftKey };
  });
  canvas.addEventListener('pointermove', (e) => {
    if (!drag || !gem) return;
    const dx = e.clientX - drag.x;
    const dy = e.clientY - drag.y;
    drag.x = e.clientX;
    drag.y = e.clientY;
    if (drag.pan) {
      const { right, up } = cameraFrame();
      const mmPerPixel = (2 * camera.distance * Math.tan(FIELD_OF_VIEW / 2)) / canvas.getBoundingClientRect().height;
      camera.target = add(camera.target, add(scale(right, -dx * mmPerPixel), scale(up, dy * mmPerPixel)));
    } else {
      camera.azimuth -= dx * 0.008;
      camera.elevation = Math.max(-MAX_ELEVATION, Math.min(MAX_ELEVATION, camera.elevation + dy * 0.008));
    }
    requestFrame();
  });
  canvas.addEventListener('pointerup', (e) => {
    if (drag && gem && Math.hypot(e.clientX - drag.startX, e.clientY - drag.startY) <= 4) {
      const facetIndex = facetAt(e.clientX, e.clientY);
      selectFacet(facetIndex === selected ? -1 : facetIndex);
    }
    drag = null;
  });
  canvas.addEventListener(
    'wheel',
    (e) => {
      if (!gem) return;
      e.preventDefault();
      camera.distance = Math.max(gem.radius * 1.05, Math.min(gem.radius * 40, camera.distance * Math.exp(e.deltaY * 0.001)));
      requestFrame();
    },
    { passive: false },
  );

  document.querySelectorAll('#views button').forEach((button) => {
    button.textContent = T['view' + button.dataset.view[0].toUpperCase() + button.dataset.view.slice(1)];
    button.addEventListener('click', () => setView(button.dataset.view));
  });
  document.getElementById('hint').textContent = T.hint;
  document.getElementById('drop-title').textContent = T.dropTitle;
  document.getElementById('drop-hint').textContent = T.dropHint;
  document.getElementById('drop-made').textContent = T.dropMade;
  document.getElementById('drop-cmd').textContent = T.dropCmd;
  document.title = T.title;

  // Loading a JSON file when no data is embedded
  async function loadFile(file) {
    try {
      showGem(JSON.parse(await file.text()));
    } catch (error) {
      document.getElementById('error').textContent = error.message;
    }
  }
  document.getElementById('file').addEventListener('change', (e) => e.target.files[0] && loadFile(e.target.files[0]));
  window.addEventListener('dragover', (e) => e.preventDefault());
  window.addEventListener('drop', (e) => {
    e.preventDefault();
    if (e.dataTransfer.files[0]) loadFile(e.dataTransfer.files[0]);
  });

  resize();
  if (window.GEM_DATA) {
    showGem(window.GEM_DATA);
  } else {
    document.getElementById('drop').classList.add('active');
  }
})();
