// GreenGemCut – Schliff-Emulator: shows a stone compiled from Greencode (format "greengemcut-gem", version 1).
// Model coordinates: z = stone axis (crown up), index 0 along +x, millimetres.
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';

const KIND_COLORS = {
  pavilion: 0x2f8f5b,
  girdle: 0x9fb3a8,
  crown: 0x52c085,
  table: 0x8ee0b2,
  raw: 0xd04a3a,
};
const KIND_LABELS = { pavilion: 'Pavillon', girdle: 'Rondiste', crown: 'Krone', table: 'Tafel', raw: 'Rohblock' };
const HIGHLIGHT = new THREE.Color(0xffc857);

const fmt = (value, digits = 2) =>
  value == null ? '–' : value.toLocaleString('de-DE', { minimumFractionDigits: digits, maximumFractionDigits: digits });

const viewport = document.getElementById('viewport');
const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
renderer.setClearColor(0x000000, 0); // page background shows through
renderer.setPixelRatio(window.devicePixelRatio);
viewport.appendChild(renderer.domElement);

const scene = new THREE.Scene();
const camera = new THREE.PerspectiveCamera(35, 1, 0.01, 1000);
const controls = new OrbitControls(camera, renderer.domElement);
controls.enableDamping = true;

scene.add(new THREE.HemisphereLight(0xffffff, 0x9fb0a6, 1.7));
const keyLight = new THREE.DirectionalLight(0xffffff, 2.2);
keyLight.position.set(3, 5, 4);
scene.add(keyLight);
const rimLight = new THREE.DirectionalLight(0xffffff, 0.8);
rimLight.position.set(-4, -2, -3);
scene.add(rimLight);
const underLight = new THREE.DirectionalLight(0xffffff, 1.4); // pavilion view
underLight.position.set(2, -5, 1);
scene.add(underLight);

let gem = null; // { data, mesh, edges, triangleFacet, radius }
let selected = -1;

function resize() {
  const width = viewport.clientWidth;
  const height = viewport.clientHeight;
  renderer.setSize(width, height);
  camera.aspect = width / height;
  camera.updateProjectionMatrix();
}
window.addEventListener('resize', resize);
resize();

function buildGem(data) {
  const positions = [];
  const normals = [];
  const colors = [];
  const triangleFacet = [];
  const edgePositions = [];

  data.facets.forEach((facet, facetIndex) => {
    const color = new THREE.Color(KIND_COLORS[facet.kind] ?? 0x888888);
    const [nx, ny, nz] = facet.normal;
    const v = facet.vertices;
    for (let i = 1; i < v.length - 1; i++) {
      for (const p of [v[0], v[i], v[i + 1]]) {
        positions.push(...p);
        normals.push(nx, ny, nz);
        colors.push(color.r, color.g, color.b);
      }
      triangleFacet.push(facetIndex);
    }
    for (let i = 0; i < v.length; i++) edgePositions.push(...v[i], ...v[(i + 1) % v.length]);
  });

  const geometry = new THREE.BufferGeometry();
  geometry.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geometry.setAttribute('normal', new THREE.Float32BufferAttribute(normals, 3));
  geometry.setAttribute('color', new THREE.Float32BufferAttribute(colors, 3));
  const mesh = new THREE.Mesh(
    geometry,
    new THREE.MeshPhongMaterial({ vertexColors: true, shininess: 90, specular: 0x335544, polygonOffset: true, polygonOffsetFactor: 1, polygonOffsetUnits: 1 }),
  );

  const edgeGeometry = new THREE.BufferGeometry();
  edgeGeometry.setAttribute('position', new THREE.Float32BufferAttribute(edgePositions, 3));
  const edges = new THREE.LineSegments(edgeGeometry, new THREE.LineBasicMaterial({ color: 0x14402a }));

  const group = new THREE.Group();
  group.add(mesh, edges);
  group.rotation.x = -Math.PI / 2; // model z (stone axis) → three.js y (up)
  group.updateMatrixWorld(true);
  const bounds = new THREE.Box3().setFromObject(group);
  const center = bounds.getCenter(new THREE.Vector3());
  const radius = bounds.getSize(new THREE.Vector3()).length() / 2;
  return { group, mesh, triangleFacet, radius, center, baseColors: colors.slice() };
}

function setView(name) {
  if (!gem) return;
  const d = gem.radius * 3.6;
  const views = {
    crown: [0, d, 0.0001],
    pavilion: [0, -d, 0.0001],
    side: [0, 0, d],
    perspective: [d * 0.62, d * 0.38, d * 0.68],
  };
  const [x, y, z] = views[name];
  camera.position.set(gem.center.x + x, gem.center.y + y, gem.center.z + z);
  controls.target.copy(gem.center);
  controls.update();
}

function showGem(data) {
  if (data?.format !== 'greengemcut-gem') throw new Error('Keine GreenGemCut-Datei (format "greengemcut-gem" erwartet).');
  if (data.version !== 1) throw new Error(`Dateiversion ${data.version} wird nicht unterstützt.`);
  if (gem) scene.remove(gem.group);
  gem = { data, ...buildGem(data) };
  scene.add(gem.group);
  selected = -1;
  showInfo(data);
  const requested = new URLSearchParams(location.hash.slice(1)).get('view');
  setView(['crown', 'pavilion', 'side', 'perspective'].includes(requested) ? requested : 'perspective');
  document.getElementById('drop').classList.remove('active');
  document.getElementById('info').hidden = false;
  document.getElementById('views').hidden = false;
  document.title = `${data.name} – GreenGemCut`;
}

function showInfo(data) {
  const m = data.measurements;
  const pct = (part) => fmt((part / m.width) * 100, 1);
  document.getElementById('title').textContent = data.name;
  document.getElementById('subtitle').textContent =
    `${data.material?.name ?? 'Material unbekannt'} · Teilscheibe ${data.gear} · Symmetrie ${data.symmetry}`;
  const rows = [
    ['Facetten', `${m.facetCount}`],
    ['L × B × H', `${fmt(m.length)} × ${fmt(m.width)} × ${fmt(m.totalHeight)} mm`],
    ['Kronenhöhe', `${fmt(m.crownHeight)} mm (${pct(m.crownHeight)} %)`],
    ['Pavillontiefe', `${fmt(m.pavilionDepth)} mm (${pct(m.pavilionDepth)} %)`],
    ['Rondiste', `${fmt(m.girdleThickness)} mm`],
    ['Tafel', m.tableRatio == null ? '–' : `${fmt(m.tableRatio * 100, 1)} %`],
    ['Volumen', `${fmt(m.volume)} mm³`],
    ['Gewicht', m.caratWeight == null ? '–' : `ca. ${fmt(m.caratWeight)} ct`],
  ];
  if (data.material) rows.push(['Kritischer Winkel', `${fmt(data.material.criticalAngle, 1)}°`]);
  document.getElementById('measurements').innerHTML = rows.map(([k, v]) => `<tr><td>${k}</td><td>${v}</td></tr>`).join('');
}

function selectFacet(facetIndex) {
  const colorAttribute = gem.mesh.geometry.getAttribute('color');
  colorAttribute.array.set(gem.baseColors);
  selected = facetIndex;
  const panel = document.getElementById('facet');
  if (facetIndex < 0) {
    panel.style.display = 'none';
  } else {
    gem.triangleFacet.forEach((f, triangle) => {
      if (f !== facetIndex) return;
      for (let k = 0; k < 3; k++) colorAttribute.setXYZ(triangle * 3 + k, HIGHLIGHT.r, HIGHLIGHT.g, HIGHLIGHT.b);
    });
    const facet = gem.data.facets[facetIndex];
    document.getElementById('facet-title').textContent = facet.index == null ? facet.name : `${facet.name} · Index ${facet.index}`;
    const rows = [
      ['Etage', KIND_LABELS[facet.kind] ?? facet.kind],
      ['Winkel', facet.angle == null ? '0° (Tafel)' : `${fmt(facet.angle)}°`],
      ['Fläche', `${fmt(facet.area, 3)} mm²`],
      ['Ecken', `${facet.vertices.length}`],
    ];
    document.getElementById('facet-details').innerHTML = rows.map(([k, v]) => `<tr><td>${k}</td><td>${v}</td></tr>`).join('');
    panel.style.display = 'block';
  }
  colorAttribute.needsUpdate = true;
}

// Click (without dragging) selects a facet
const raycaster = new THREE.Raycaster();
let pointerDown = null;
renderer.domElement.addEventListener('pointerdown', (e) => (pointerDown = [e.clientX, e.clientY]));
renderer.domElement.addEventListener('pointerup', (e) => {
  if (!gem || !pointerDown || Math.hypot(e.clientX - pointerDown[0], e.clientY - pointerDown[1]) > 4) return;
  const rect = renderer.domElement.getBoundingClientRect();
  const pointer = new THREE.Vector2(((e.clientX - rect.left) / rect.width) * 2 - 1, -((e.clientY - rect.top) / rect.height) * 2 + 1);
  raycaster.setFromCamera(pointer, camera);
  const hit = raycaster.intersectObject(gem.mesh)[0];
  const facetIndex = hit ? gem.triangleFacet[hit.faceIndex] : -1;
  selectFacet(facetIndex === selected ? -1 : facetIndex);
});

document.querySelectorAll('#views button').forEach((button) => button.addEventListener('click', () => setView(button.dataset.view)));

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

if (window.GEM_DATA) {
  showGem(window.GEM_DATA);
} else {
  document.getElementById('drop').classList.add('active');
}

renderer.setAnimationLoop(() => {
  controls.update();
  renderer.render(scene, camera);
});
