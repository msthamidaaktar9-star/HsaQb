import {
  STORAGE_KEY, addChild, addSibling, createDemoMap, createMap, deleteNode,
  ensureUniqueMapId, findNode, getLayout, getTaskStats, makeId, mapToMarkdown,
  mapToOPML, normaliseMap, parseMarkdownMindMap, parseOPML, toggleCollapsed,
  updateNode, visibleTree,
} from './core.js';
import { idbGet, idbSet, requestPersistentStorage } from './storage.js';

const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const SVG_NS = 'http://www.w3.org/2000/svg';
const COLORS = ['#7056e8', '#5486e8', '#269d82', '#e59a45', '#d873a5', '#3a9cbd', '#8b78bd', '#64748b'];

const I18N = {
  bn: {
    newMap: 'নতুন ম্যাপ', workspace: 'ওয়ার্কস্পেস', mapTools: 'ম্যাপ টুলস', outline: 'আউটলাইন', search: 'খুঁজুন', tasks: 'কাজের তালিকা',
    localFirst: 'আপনার ডিভাইসেই সংরক্ষিত', localDesc: 'কোনো অ্যাকাউন্ট বা সার্ভার প্রয়োজন নেই', help: 'সহায়তা ও শর্টকাট', myMaps: 'আমার ম্যাপ', export: 'এক্সপোর্ট', import: 'ইমপোর্ট',
    duplicate: 'ডুপ্লিকেট ম্যাপ', renameMap: 'ম্যাপের নাম বদলান', deleteMap: 'ম্যাপ মুছুন', properties: 'বিষয়ের তথ্য', details: 'বিস্তারিত', deleteNode: 'বিষয় মুছুন', child: 'Child', sibling: 'Sibling',
    emptyTitle: 'আপনার ভাবনা এখানে সাজান', emptyDesc: 'একটি বিষয় নির্বাচন করুন, তারপর নতুন শাখা যোগ করুন।', firstBranch: 'প্রথম শাখা যোগ করুন', exportTitle: 'ম্যাপ এক্সপোর্ট করুন', exportDesc: 'আপনার ম্যাপ পছন্দের ফরম্যাটে ডাউনলোড করুন।',
    helpTitle: 'MindNest ব্যবহার করুন', helpChild: 'Child যোগ করুন', helpChildDesc: 'নির্বাচিত বিষয়ের অধীনে নতুন শাখা তৈরি করুন।', helpSibling: 'Sibling যোগ করুন', helpSiblingDesc: 'একই স্তরে পাশাপাশি নতুন বিষয় তৈরি করুন।',
    helpEdit: 'বিষয় সম্পাদনা', helpEditDesc: 'ডান পাশের প্যানেল থেকে নাম, নোট ও রং বদলান।', helpImport: 'Import / Export', helpImportDesc: 'JSON, Markdown ও OPML ফাইল ব্যবহার করুন।', gotIt: 'বুঝেছি',
    aboutText: 'MindNest একটি offline-first, open-source mind mapping workspace। আপনার ডেটা আপনার ডিভাইসেই থাকে।', saved: 'সব পরিবর্তন সংরক্ষিত', saving: 'সংরক্ষণ হচ্ছে…',
    nodeTitle: 'বিষয়ের নাম', nodeNote: 'নোট', nodeColor: 'রং', priority: 'অগ্রাধিকার', status: 'কাজের অবস্থা', markTask: 'কাজ হিসেবে চিহ্নিত করুন', notTask: 'এটিকে কাজ হিসেবে চিহ্নিত করুন', completed: 'সম্পন্ন', notCompleted: 'অসম্পন্ন',
    noSelection: 'কোনো বিষয় নির্বাচন করা হয়নি', noSelectionDesc: 'ম্যাপ থেকে একটি বিষয় নির্বাচন করলে তার বিস্তারিত এখানে দেখা যাবে।', saveChanges: 'পরিবর্তন সংরক্ষণ',
    normal: 'সাধারণ', low: 'কম', high: 'উচ্চ', clearColor: 'ডিফল্ট', mapCreated: 'নতুন ম্যাপ তৈরি হয়েছে', nodeAdded: 'নতুন বিষয় যোগ হয়েছে', nodeDeleted: 'বিষয় মুছে ফেলা হয়েছে', mapDeleted: 'ম্যাপ মুছে ফেলা হয়েছে',
    importSuccess: 'ম্যাপ ইমপোর্ট হয়েছে', exportSuccess: 'ফাইল ডাউনলোড হয়েছে', nothingFound: 'কিছু পাওয়া যায়নি', searchPlaceholder: 'বিষয় বা নোট খুঁজুন…', taskViewTitle: 'কাজের তালিকা',
    noTasks: 'এখনো কোনো কাজ চিহ্নিত করা হয়নি।', noResults: 'কোনো ফলাফল পাওয়া যায়নি।', selectNode: 'বিষয় নির্বাচন করুন', deleteConfirm: 'এই বিষয় ও এর সব অধীনস্থ শাখা মুছে ফেলবেন?',
    mapDeleteConfirm: 'এই Mind Map স্থায়ীভাবে মুছে ফেলবেন?', mapNamePrompt: 'Mind Map-এর নাম লিখুন', nodeNamePrompt: 'নতুন বিষয়ের নাম লিখুন', rootCannotDelete: 'মূল বিষয় মুছে ফেলা যাবে না।',
    branchCount: 'টি বিষয়', helpSearch: 'খুঁজুন', importError: 'ফাইল ইমপোর্ট করা যায়নি', about: 'MindNest সম্পর্কে', expand: 'সব শাখা খুলুন', collapse: 'সব শাখা গুটিয়ে নিন',
    searchTitle: 'ম্যাপের বিষয় খুঁজুন', noMap: 'এখনো কোনো ম্যাপ নেই', mapName: 'ম্যাপের নাম', parent: 'মূল বিষয়', notePlaceholder: 'এই বিষয় সম্পর্কে কিছু লিখুন…', nodePlaceholder: 'বিষয়ের নাম লিখুন',
  },
  en: {
    newMap: 'New map', workspace: 'WORKSPACE', mapTools: 'MAP TOOLS', outline: 'Outline', search: 'Search', tasks: 'Tasks',
    localFirst: 'Saved on this device', localDesc: 'No account or server required', help: 'Help & shortcuts', myMaps: 'My Maps', export: 'Export', import: 'Import',
    duplicate: 'Duplicate map', renameMap: 'Rename map', deleteMap: 'Delete map', properties: 'NODE PROPERTIES', details: 'Details', deleteNode: 'Delete node', child: 'Child', sibling: 'Sibling',
    emptyTitle: 'Organize your thoughts here', emptyDesc: 'Select a topic, then add a new branch.', firstBranch: 'Add first branch', exportTitle: 'Export your map', exportDesc: 'Download your mind map in a format you prefer.',
    helpTitle: 'Using MindNest', helpChild: 'Add a child', helpChildDesc: 'Create a new branch below the selected topic.', helpSibling: 'Add a sibling', helpSiblingDesc: 'Create a new topic at the same level.',
    helpEdit: 'Edit a topic', helpEditDesc: 'Change the title, note and color in the panel.', helpImport: 'Import / Export', helpImportDesc: 'Use JSON, Markdown and OPML files.', gotIt: 'Got it',
    aboutText: 'MindNest is an offline-first, open-source mind mapping workspace. Your data stays on your device.', saved: 'All changes saved', saving: 'Saving…',
    nodeTitle: 'Topic title', nodeNote: 'Note', nodeColor: 'Color', priority: 'Priority', status: 'Task status', markTask: 'Mark as a task', notTask: 'Mark as a task', completed: 'Completed', notCompleted: 'Not completed',
    noSelection: 'No topic selected', noSelectionDesc: 'Select a topic in the map to see its details here.', saveChanges: 'Save changes',
    normal: 'Normal', low: 'Low', high: 'High', clearColor: 'Default', mapCreated: 'New map created', nodeAdded: 'New topic added', nodeDeleted: 'Topic deleted', mapDeleted: 'Map deleted',
    importSuccess: 'Map imported', exportSuccess: 'File downloaded', nothingFound: 'Nothing found', searchPlaceholder: 'Search topics or notes…', taskViewTitle: 'Task list',
    noTasks: 'No topics are marked as tasks yet.', noResults: 'No results found.', selectNode: 'Select a topic', deleteConfirm: 'Delete this topic and all its child branches?',
    mapDeleteConfirm: 'Permanently delete this mind map?', mapNamePrompt: 'Enter a name for the mind map', nodeNamePrompt: 'Enter a topic name', rootCannotDelete: 'The root topic cannot be deleted.',
    branchCount: 'topics', helpSearch: 'Search', importError: 'Could not import the file', about: 'About MindNest', expand: 'Expand all branches', collapse: 'Collapse all branches',
    searchTitle: 'Search topics in this map', noMap: 'No maps yet', mapName: 'Map name', parent: 'Parent', notePlaceholder: 'Write something about this topic…', nodePlaceholder: 'Enter a topic name',
  },
};

// localStorage can throw (private mode, blocked storage); never let that kill the app.
const store = {
  get(key) { try { return localStorage.getItem(key); } catch { return null; } },
  set(key, value) { try { localStorage.setItem(key, value); return true; } catch { return false; } },
};
const IDB_KEY = 'workspace.v1';
const VIRTUALIZE_THRESHOLD = 400; // above this many visible nodes only on-screen nodes are drawn
const HISTORY_MAX_STEPS = 70;
const HISTORY_MAX_CHARS = 40_000_000;

let language = store.get('mindnest.language') || 'bn';
let theme = store.get('mindnest.theme') || 'light';
let startupNotice = null;
let idbBroken = false;
let saveChain = Promise.resolve();
let workspace = await loadWorkspace();
let selectedNodeId = getCurrentMap()?.rootId || null;
let activeView = 'outline';
let currentViewBox = null;
let fitViewBox = null;
let zoomValue = 1;
let historyPast = [];
let historyFuture = [];
let isApplyingHistory = false;
let saveTimer = null;
let pointerState = null;
let lastLayout = null;
let layoutBounds = null;
let virtualized = false;
let drawQueued = false;
let saveFailedShown = false;
const pointers = new Map();


async function backupRaw(raw) {
  // Keep unreadable data so a fallback demo map can never silently overwrite it.
  const key = `recovery.${Date.now()}`;
  try { await idbSet(key, raw); } catch { store.set(`${STORAGE_KEY}.${key}`, raw); }
}

async function readStoredText() {
  try {
    const text = await idbGet(IDB_KEY);
    if (typeof text === 'string' && text) return text;
  } catch (error) {
    idbBroken = true;
    console.warn('IndexedDB unavailable, using localStorage:', error);
  }
  return store.get(STORAGE_KEY); // legacy v1.0.0 data (or fallback storage)
}

async function loadWorkspace() {
  const raw = await readStoredText();
  if (raw) {
    try {
      const parsed = JSON.parse(raw);
      const source = Array.isArray(parsed?.maps) ? parsed.maps : [];
      const maps = [];
      let skipped = 0;
      for (const item of source) {
        try { maps.push(ensureUniqueMapId(normaliseMap(item), maps)); } catch (error) { skipped += 1; console.warn('Skipped a corrupt map:', error); }
      }
      if (skipped || (source.length && !maps.length)) {
        await backupRaw(raw);
        startupNotice = 'recovered';
      }
      if (maps.length) {
        const currentMapId = maps.some((map) => map.id === parsed.currentMapId) ? parsed.currentMapId : maps[0].id;
        return { maps, currentMapId };
      }
    } catch (error) {
      console.warn('MindNest local data could not be loaded:', error);
      await backupRaw(raw);
      startupNotice = 'recovered';
    }
  }
  const demo = createDemoMap();
  return { maps: [demo], currentMapId: demo.id };
}

function getCurrentMap() {
  return workspace.maps.find((map) => map.id === workspace.currentMapId) || workspace.maps[0] || null;
}

function t(key) {
  return I18N[language]?.[key] || I18N.en[key] || key;
}

function applyLanguage() {
  document.documentElement.lang = language;
  $('#language-toggle').textContent = language === 'bn' ? 'EN' : 'বাং';
  $$('[data-i18n]').forEach((element) => {
    const value = I18N[language][element.dataset.i18n];
    if (value) element.textContent = value;
  });
  $('#save-indicator span').textContent = t('saved');
  renderAll();
}

function applyTheme() {
  document.documentElement.dataset.theme = theme;
  $('#theme-toggle').textContent = theme === 'dark' ? '☀' : '☾';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', theme === 'dark' ? '#141722' : '#f6f7fb');
}

async function writeText(text) {
  if (!idbBroken) {
    try {
      await idbSet(IDB_KEY, text);
      try { localStorage.removeItem(STORAGE_KEY); } catch { /* ignore */ } // legacy copy is now redundant and eats the 5 MB quota
      return;
    } catch (error) {
      console.warn('IndexedDB write failed, falling back to localStorage:', error);
      idbBroken = true;
    }
  }
  localStorage.setItem(STORAGE_KEY, text);
}

function persistNow() {
  clearTimeout(saveTimer);
  saveTimer = null;
  const text = JSON.stringify(workspace);
  // Serialised so an older, slower write can never land after a newer one.
  saveChain = saveChain.then(() => writeText(text)).then(() => {
    saveFailedShown = false;
    if (!saveTimer) {
      $('#save-indicator').classList.remove('saving');
      $('#save-indicator span').textContent = t('saved');
    }
    $('#edited-time').textContent = language === 'bn' ? 'এখনই' : 'just now';
  }).catch((error) => {
    $('#save-indicator').classList.remove('saving');
    $('#save-indicator span').textContent = language === 'bn' ? 'সংরক্ষণ ব্যর্থ' : 'Save failed';
    if (!saveFailedShown) {
      saveFailedShown = true;
      toast(language === 'bn' ? 'ব্রাউজারের storage পূর্ণ হতে পারে। JSON export করে রাখুন।' : 'Browser storage may be full. Export a JSON backup.');
    }
    console.error(error);
  });
}

function saveWorkspaceSoon() {
  $('#save-indicator').classList.add('saving');
  $('#save-indicator span').textContent = t('saving');
  clearTimeout(saveTimer);
  saveTimer = setTimeout(persistNow, 240);
}

// A pending debounced save must not be lost when the tab is hidden or closed.
function flushSave() {
  if (saveTimer) persistNow();
}

function snapshot() {
  if (isApplyingHistory) return;
  historyPast.push(JSON.stringify(workspace));
  let total = historyPast.reduce((sum, item) => sum + item.length, 0);
  while (historyPast.length > 1 && (historyPast.length > HISTORY_MAX_STEPS || total > HISTORY_MAX_CHARS)) {
    total -= historyPast.shift().length;
  }
  historyFuture = [];
  updateUndoRedo();
}

function commit() {
  const map = getCurrentMap();
  if (map) map.updatedAt = new Date().toISOString();
  saveWorkspaceSoon();
  renderAll();
}

function updateUndoRedo() {
  $('#undo').disabled = historyPast.length === 0;
  $('#redo').disabled = historyFuture.length === 0;
}

function restoreWorkspace(serialized) {
  const keepSelection = selectedNodeId;
  isApplyingHistory = true;
  workspace = JSON.parse(serialized);
  selectedNodeId = findNode(getCurrentMap(), keepSelection) ? keepSelection : (getCurrentMap()?.rootId || null);
  isApplyingHistory = false;
  saveWorkspaceSoon();
  updateUndoRedo();
  renderAll();
}

function undo() {
  if (!historyPast.length) return;
  historyFuture.push(JSON.stringify(workspace));
  restoreWorkspace(historyPast.pop());
  toast(language === 'bn' ? 'আগের অবস্থায় ফিরেছে' : 'Change undone');
}

function redo() {
  if (!historyFuture.length) return;
  historyPast.push(JSON.stringify(workspace));
  restoreWorkspace(historyFuture.pop());
  toast(language === 'bn' ? 'পরিবর্তন আবার প্রয়োগ হয়েছে' : 'Change redone');
}

function escapeHTML(value) {
  return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]);
}

// Grapheme-aware so Bengali conjuncts/vowel signs are never cut in half.
const segmenter = typeof Intl !== 'undefined' && Intl.Segmenter ? new Intl.Segmenter(undefined, { granularity: 'grapheme' }) : null;
function truncate(value, length = 21) {
  const text = String(value || '');
  const chars = segmenter ? Array.from(segmenter.segment(text), (part) => part.segment) : [...text];
  return chars.length > length ? `${chars.slice(0, length - 1).join('')}…` : chars.join('');
}

function branchColor(map, node) {
  let current = node;
  while (current) {
    if (current.color) return current.color;
    current = current.parentId ? findNode(map, current.parentId) : null;
  }
  return '#8b93a8';
}

function svgElement(tag, attributes = {}, text = null) {
  const element = document.createElementNS(SVG_NS, tag);
  for (const [key, value] of Object.entries(attributes)) element.setAttribute(key, String(value));
  if (text !== null) element.textContent = text;
  return element;
}

function viewportAspect() {
  const rect = $('#mindmap-svg').getBoundingClientRect();
  return rect.width > 0 && rect.height > 0 ? rect.height / rect.width : 0.62;
}

// Expand the map bounds to the canvas aspect ratio so pan/zoom maths match the screen exactly.
function fitBoxFor(bounds) {
  const aspect = viewportAspect();
  let { x, y, width, height } = bounds;
  if (height / width < aspect) {
    const newHeight = width * aspect;
    y -= (newHeight - height) / 2;
    height = newHeight;
  } else {
    const newWidth = height / aspect;
    x -= (newWidth - width) / 2;
    width = newWidth;
  }
  return { x, y, width, height };
}

function renderMap() {
  const map = getCurrentMap();
  if (!map) return;
  lastLayout = getLayout(map);
  lastLayout.sorted = Object.values(lastLayout.positions).sort((a, b) => a.depth - b.depth);
  layoutBounds = { ...lastLayout.bounds };
  fitViewBox = fitBoxFor(layoutBounds);
  if (!currentViewBox) currentViewBox = { ...fitViewBox };
  drawLayout();
  const total = Object.keys(map.nodes).length;
  $('#node-status').textContent = language === 'bn' ? `${total}টি বিষয়` : `${total} ${total === 1 ? 'topic' : 'topics'}`;
  $('#canvas-empty').classList.toggle('hidden', total > 1);
  $('#collapse-all').title = allCollapsed(map) ? t('expand') : t('collapse');
  updateZoomLabel();
}

function scheduleDraw() {
  if (!virtualized || drawQueued) return;
  drawQueued = true;
  requestAnimationFrame(() => { drawQueued = false; drawLayout(); });
}

function drawLayout({ all = false } = {}) {
  const map = getCurrentMap();
  const layout = lastLayout;
  const svg = $('#mindmap-svg');
  const edgeLayer = $('#edge-layer');
  const nodeLayer = $('#node-layer');
  edgeLayer.replaceChildren();
  nodeLayer.replaceChildren();
  if (!map || !layout) return;
  svg.setAttribute('viewBox', `${currentViewBox.x} ${currentViewBox.y} ${currentViewBox.width} ${currentViewBox.height}`);

  // Big maps: draw only what is on screen (plus a margin) so pan/zoom stays fast.
  virtualized = layout.sorted.length > VIRTUALIZE_THRESHOLD;
  const margin = 240;
  const view = virtualized && !all ? {
    x1: currentViewBox.x - margin, y1: currentViewBox.y - margin,
    x2: currentViewBox.x + currentViewBox.width + margin, y2: currentViewBox.y + currentViewBox.height + margin,
  } : null;
  const overlaps = (x1, y1, x2, y2) => !view || (x2 >= view.x1 && x1 <= view.x2 && y2 >= view.y1 && y1 <= view.y2);

  for (const edge of layout.edges) {
    const from = layout.positions[edge.from];
    const to = layout.positions[edge.to];
    if (!from || !to) continue;
    if (!overlaps(Math.min(from.x, to.x) - from.width / 2, Math.min(from.y, to.y) - from.height / 2, Math.max(from.x, to.x) + from.width / 2, Math.max(from.y, to.y) + from.height / 2)) continue;
    const child = findNode(map, edge.to);
    if (!child) continue;
    const color = branchColor(map, child);
    const startX = from.x + (edge.side < 0 ? -from.width / 2 : from.width / 2);
    const endX = to.x - (edge.side < 0 ? -to.width / 2 : to.width / 2);
    const bend = startX + (endX - startX) * .52;
    edgeLayer.append(svgElement('path', {
      d: `M ${startX} ${from.y} C ${bend} ${from.y}, ${bend} ${to.y}, ${endX} ${to.y}`,
      class: 'edge-path',
      style: `--edge-color:${color};stroke:${color}`,
      'data-edge-from': edge.from,
      'data-edge-to': edge.to,
    }));
  }

  for (const position of layout.sorted) {
    if (!overlaps(position.x - position.width / 2, position.y - position.height / 2, position.x + position.width / 2, position.y + position.height / 2)) continue;
    const node = findNode(map, position.id);
    if (!node) continue;
    const isRoot = node.id === map.rootId;
    const color = branchColor(map, node);
    const g = svgElement('g', {
      class: `node-group${isRoot ? ' root' : ''}${selectedNodeId === node.id ? ' selected' : ''}`,
      transform: `translate(${position.x - position.width / 2} ${position.y - position.height / 2})`,
      'data-node-id': node.id,
      tabindex: 0,
      role: 'button',
      'aria-label': node.text,
      style: `--node-color:${isRoot ? (node.color || '#7056e8') : color}`,
    });
    g.append(svgElement('rect', { class: 'node-card', x: 0, y: 0, width: position.width, height: position.height, rx: isRoot ? 15 : 12 }));

    if (!isRoot) {
      g.append(svgElement('rect', { x: 0, y: 10, width: 4, height: position.height - 20, rx: 2, fill: color, opacity: .95 }));
      if (node.done) {
        g.append(svgElement('circle', { cx: 19, cy: 21, r: 6, class: 'node-task-ring' }));
        g.append(svgElement('path', { d: 'M16 21l2 2 4-5', class: 'node-task-check' }));
      } else {
        g.append(svgElement('circle', { cx: 19, cy: 21, r: 4, class: 'node-side-dot' }));
      }
    }

    const titleX = isRoot ? position.width / 2 : 33;
    g.append(svgElement('text', {
      x: titleX,
      y: node.note || node.children.length || node.priority === 'high' ? 25 : 34,
      class: 'node-title',
      'text-anchor': isRoot ? 'middle' : 'start',
    }, truncate(node.text, isRoot ? 23 : 20)));

    let metaText = '';
    if (node.note) metaText = '▤  ' + truncate(node.note, 22);
    else if (node.children.length) metaText = `${node.children.length} ${language === 'bn' ? 'টি শাখা' : (node.children.length === 1 ? 'branch' : 'branches')}`;
    else if (node.priority === 'high') metaText = language === 'bn' ? 'উচ্চ অগ্রাধিকার' : 'High priority';
    if (metaText) g.append(svgElement('text', { x: titleX, y: 43, class: 'node-meta', 'text-anchor': isRoot ? 'middle' : 'start' }, truncate(metaText, 25)));

    if (node.priority === 'high' && !isRoot) g.append(svgElement('circle', { cx: position.width - 14, cy: 13, r: 3.1, class: 'node-priority' }));
    if (node.children.length && !isRoot) {
      // Children grow away from the root, so the toggle sits on the child-facing edge:
      // left-branch nodes get it on the left, right-branch nodes on the right.
      const leftSide = position.side < 0;
      const bx = leftSide ? 7 : position.width - 7;
      const by = position.height / 2;
      const toggle = svgElement('g', { 'data-node-action': 'collapse', 'data-node-id': node.id, cursor: 'pointer' });
      toggle.append(svgElement('circle', { cx: bx, cy: by, r: 9, class: 'node-collapse' }));
      toggle.append(svgElement('text', { x: bx, y: by + .3, class: 'node-collapse-text' }, node.collapsed ? '+' : '−'));
      g.append(toggle);
      if (node.collapsed) {
        const badge = svgElement('text', { x: leftSide ? 2 : position.width - 2, y: 4, class: 'node-meta', 'text-anchor': leftSide ? 'end' : 'start' }, String(countDescendants(map, node.id)));
        badge.setAttribute('fill', color);
        g.append(badge);
      }
    }
    nodeLayer.append(g);
  }
}

function countDescendants(map, nodeId) {
  let count = 0;
  const pending = [...(findNode(map, nodeId)?.children || [])];
  while (pending.length) {
    const node = findNode(map, pending.pop());
    if (!node) continue;
    count += 1;
    pending.push(...node.children);
  }
  return count;
}

function allCollapsed(map) {
  const nodes = Object.values(map.nodes).filter((node) => node.id !== map.rootId && node.children.length);
  return nodes.length > 0 && nodes.every((node) => node.collapsed);
}

function renderMapList() {
  const list = $('#map-list');
  const previousSearch = $('#sidebar-search')?.value || '';
  list.replaceChildren();
  if (activeView === 'search') {
    const wrapper = document.createElement('div');
    wrapper.className = 'side-view-panel';
    wrapper.innerHTML = `<div class="field-label">${escapeHTML(t('searchTitle'))}</div><input class="field-input" id="sidebar-search" type="search" placeholder="${escapeHTML(t('searchPlaceholder'))}" autocomplete="off"><div id="search-results"></div>`;
    list.append(wrapper);
    $('#sidebar-search').value = previousSearch;
    $('#sidebar-search').addEventListener('input', (event) => renderSearchResults(event.target.value));
    renderSearchResults(previousSearch);
    return;
  }
  if (activeView === 'tasks') {
    const wrapper = document.createElement('div');
    wrapper.className = 'side-view-panel';
    wrapper.innerHTML = `<div class="field-label">${escapeHTML(t('taskViewTitle'))}</div><div id="task-results"></div>`;
    list.append(wrapper);
    renderTaskResults();
    return;
  }
  const map = getCurrentMap();
  if (!map) return;
  const wrapper = document.createDocumentFragment();
  const mapSection = document.createElement('div');
  mapSection.className = 'workspace-map-items';
  for (const item of workspace.maps) {
    const mapButton = document.createElement('button');
    mapButton.className = `map-list-item${item.id === workspace.currentMapId ? ' active' : ''}`;
    mapButton.dataset.mapId = item.id;
    const root = findNode(item, item.rootId);
    mapButton.innerHTML = `<span class="map-dot" style="--map-color:${escapeHTML(root?.color || '#7056e8')}"></span><span class="map-name">${escapeHTML(item.title)}</span><span class="map-mini-count">${Object.keys(item.nodes).length}</span>`;
    mapSection.append(mapButton);
  }
  wrapper.append(mapSection);
  const outlineHeading = document.createElement('div');
  outlineHeading.className = 'outline-section-label';
  outlineHeading.textContent = language === 'bn' ? 'এই ম্যাপের বিষয়সমূহ' : 'TOPICS IN THIS MAP';
  wrapper.append(outlineHeading);
  const outline = visibleTree(map);
  for (const item of outline) {
    const row = document.createElement('button');
    row.className = `outline-row${selectedNodeId === item.node.id ? ' selected' : ''}`;
    row.dataset.nodeId = item.node.id;
    row.innerHTML = `<span class="outline-indent" style="width:${Math.min(item.depth, 7) * 10}px"></span><span class="outline-toggle">${item.node.children.length ? (item.node.collapsed ? '＋' : '−') : ''}</span><span class="outline-dot" style="--branch-color:${escapeHTML(branchColor(map, item.node))}"></span><span class="outline-label">${escapeHTML(item.node.text)}</span>`;
    wrapper.append(row);
  }
  list.append(wrapper);
}

function renderSearchResults(query) {
  const target = $('#search-results');
  if (!target) return;
  target.replaceChildren();
  const map = getCurrentMap();
  const term = String(query || '').trim().toLocaleLowerCase();
  if (!term) return;
  const matches = Object.values(map.nodes).filter((node) => `${node.text} ${node.note}`.toLocaleLowerCase().includes(term)).slice(0, 80);
  if (!matches.length) {
    target.innerHTML = `<p class="muted-small">${escapeHTML(t('noResults'))}</p>`;
    return;
  }
  for (const node of matches) {
    const row = document.createElement('button');
    row.className = `result-row${selectedNodeId === node.id ? ' selected' : ''}`;
    row.dataset.nodeId = node.id;
    row.innerHTML = `<span class="outline-dot" style="--branch-color:${escapeHTML(branchColor(map, node))}"></span><span class="outline-label">${escapeHTML(node.text)}</span><small>${node.parentId ? escapeHTML(findNode(map, node.parentId)?.text || '') : 'Root'}</small>`;
    target.append(row);
  }
}

function renderTaskResults() {
  const target = $('#task-results');
  if (!target) return;
  target.replaceChildren();
  const map = getCurrentMap();
  const stats = getTaskStats(map);
  $('#task-count').textContent = String(stats.open);
  const heading = document.createElement('div');
  heading.className = 'muted-small';
  heading.textContent = `${stats.done} ${language === 'bn' ? 'সম্পন্ন' : 'completed'} · ${stats.open} ${language === 'bn' ? 'বাকি' : 'open'}`;
  target.append(heading);
  const tasks = stats.tasks;
  if (!tasks.length) {
    const empty = document.createElement('p');
    empty.className = 'muted-small';
    empty.textContent = t('noTasks');
    target.append(empty);
    return;
  }
  for (const node of tasks) {
    const row = document.createElement('button');
    row.className = `result-row${selectedNodeId === node.id ? ' selected' : ''}`;
    row.dataset.nodeId = node.id;
    row.innerHTML = `<span>${node.done ? '☑' : '○'}</span><span class="outline-label">${escapeHTML(node.text)}</span><small>${node.priority === 'high' ? 'High' : ''}</small>`;
    target.append(row);
  }
}

function renderInspector() {
  const target = $('#inspector-content');
  const map = getCurrentMap();
  const node = map && findNode(map, selectedNodeId);
  $('#delete-node').disabled = !node || node.id === map?.rootId;
  $('#delete-node').style.opacity = !node || node.id === map?.rootId ? '.35' : '1';
  $('#node-id').textContent = node ? `NODE · ${node.id.slice(-8).toUpperCase()}` : 'NODE —';
  if (!node) {
    target.innerHTML = `<div class="empty-inspector"><span>◌</span><strong>${escapeHTML(t('noSelection'))}</strong><p>${escapeHTML(t('noSelectionDesc'))}</p></div>`;
    return;
  }
  const priorityOptions = ['low', 'normal', 'high'].map((value) => `<option value="${value}" ${node.priority === value ? 'selected' : ''}>${escapeHTML(t(value))}</option>`).join('');
  const swatches = COLORS.map((color) => `<button class="color-swatch${node.color === color ? ' selected' : ''}" type="button" data-color="${color}" style="background:${color}" aria-label="${color}" title="${color}"></button>`).join('');
  target.innerHTML = `
    <form id="node-form">
      <div class="field-group"><label class="field-label" for="node-title-input">${escapeHTML(t('nodeTitle'))}</label><input class="field-input" id="node-title-input" name="text" maxlength="100" value="${escapeHTML(node.text)}" placeholder="${escapeHTML(t('nodePlaceholder'))}" required></div>
      <div class="field-group"><label class="field-label" for="node-note-input">${escapeHTML(t('nodeNote'))}</label><textarea class="field-textarea" id="node-note-input" name="note" maxlength="3000" placeholder="${escapeHTML(t('notePlaceholder'))}">${escapeHTML(node.note)}</textarea></div>
      <div class="field-group"><div class="field-label">${escapeHTML(t('nodeColor'))}</div><div class="color-swatches"><button class="color-swatch clear${!node.color ? ' selected' : ''}" type="button" data-color="" title="${escapeHTML(t('clearColor'))}">×</button>${swatches}<input id="custom-color" type="color" value="${node.color || branchColor(map, node)}" title="Custom color" style="width:25px;height:25px;border:0;padding:0;background:transparent"></div></div>
      <div class="field-group"><label class="field-label" for="node-priority">${escapeHTML(t('priority'))}</label><select class="field-select" id="node-priority" name="priority">${priorityOptions}</select></div>
      <div class="field-group"><div class="field-label">${escapeHTML(t('status'))}</div><label class="task-toggle"><span>${escapeHTML(t('markTask'))}</span><input class="switch" type="checkbox" name="isTask" ${node.isTask || node.done ? 'checked' : ''}></label><label class="task-toggle" id="done-row" style="margin-top:7px${node.isTask || node.done ? '' : ';display:none'}"><span>${escapeHTML(t('completed'))}</span><input class="switch" type="checkbox" name="done" ${node.done ? 'checked' : ''}></label></div>
      <button class="primary-button" type="submit" style="width:100%">✓ ${escapeHTML(t('saveChanges'))}</button>
    </form>`;
  $$('.color-swatch', target).forEach((button) => button.classList.toggle('selected', button.dataset.color === node.color));
}

function renderAll() {
  const map = getCurrentMap();
  if (!map) return;
  $('#map-title').textContent = map.title;
  $('#task-count').textContent = String(getTaskStats(map).open);
  renderMap();
  renderMapList();
  renderInspector();
  updateUndoRedo();
  $$('.sidebar-link[data-view]').forEach((link) => link.classList.toggle('active', link.dataset.view === activeView));
}

// Save pending edits in the inspector form so selecting another topic never discards typed text.
function flushInspector() {
  const form = $('#node-form');
  const map = getCurrentMap();
  const node = map && findNode(map, selectedNodeId);
  if (!form || !node) return;
  const data = new FormData(form);
  const text = String(data.get('text') ?? '').trim();
  const isTask = data.get('isTask') === 'on';
  const patch = {
    note: String(data.get('note') ?? ''),
    priority: data.get('priority'),
    isTask,
    done: isTask && data.get('done') === 'on',
  };
  if (text) patch.text = text;
  const changed = (patch.text !== undefined && patch.text !== node.text) || patch.note !== node.note
    || patch.priority !== node.priority || patch.isTask !== Boolean(node.isTask || node.done) || patch.done !== node.done;
  if (!changed) return;
  snapshot();
  updateNode(map, node.id, patch);
  saveWorkspaceSoon();
}

function selectNode(nodeId, focusInspector = false) {
  const map = getCurrentMap();
  if (!findNode(map, nodeId)) return;
  if (nodeId !== selectedNodeId) flushInspector();
  const keepFocus = Boolean(document.activeElement?.closest?.('#node-layer'));
  selectedNodeId = nodeId;
  renderMap();
  renderInspector();
  renderMapList();
  if (keepFocus) $('#node-layer').querySelector(`.node-group[data-node-id="${CSS.escape(nodeId)}"]`)?.focus({ preventScroll: true });
  if (focusInspector && matchMedia('(max-width: 900px)').matches) $('#inspector').classList.add('open');
}

function newMap() {
  const entered = window.prompt(t('mapNamePrompt'), language === 'bn' ? 'নতুন Mind Map' : 'New Mind Map');
  if (entered === null) return;
  const title = entered.trim() || (language === 'bn' ? 'নতুন Mind Map' : 'New Mind Map');
  flushInspector();
  snapshot();
  const map = createMap(title, title);
  workspace.maps.push(map);
  workspace.currentMapId = map.id;
  selectedNodeId = map.rootId;
  currentViewBox = null;
  commit();
  toast(t('mapCreated'));
}

function addNewChild() {
  const map = getCurrentMap();
  const parent = findNode(map, selectedNodeId) || findNode(map, map.rootId);
  snapshot();
  selectedNodeId = addChild(map, parent.id, language === 'bn' ? 'নতুন বিষয়' : 'New topic');
  commit();
  $('#inspector').classList.add('open');
  $('#node-title-input')?.focus();
  $('#node-title-input')?.select();
  toast(t('nodeAdded'));
}

function addNewSibling() {
  const map = getCurrentMap();
  const current = findNode(map, selectedNodeId) || findNode(map, map.rootId);
  snapshot();
  selectedNodeId = addSibling(map, current.id, language === 'bn' ? 'নতুন বিষয়' : 'New topic');
  commit();
  $('#inspector').classList.add('open');
  $('#node-title-input')?.focus();
  $('#node-title-input')?.select();
  toast(t('nodeAdded'));
}

function removeSelectedNode() {
  const map = getCurrentMap();
  const node = findNode(map, selectedNodeId);
  if (!node || node.id === map.rootId) return;
  if (!window.confirm(t('deleteConfirm'))) return;
  const parentId = node.parentId;
  snapshot();
  deleteNode(map, node.id);
  selectedNodeId = parentId;
  commit();
  toast(t('nodeDeleted'));
}

function changeMap(mapId) {
  if (workspace.currentMapId === mapId) return;
  flushInspector();
  workspace.currentMapId = mapId;
  selectedNodeId = getCurrentMap().rootId;
  currentViewBox = null;
  historyPast = [];
  historyFuture = [];
  saveWorkspaceSoon();
  renderAll();
}

function deleteCurrentMap() {
  if (workspace.maps.length <= 1) {
    toast(language === 'bn' ? 'কমপক্ষে একটি ম্যাপ রাখতে হবে।' : 'Keep at least one map in your workspace.');
    return;
  }
  if (!window.confirm(t('mapDeleteConfirm'))) return;
  snapshot();
  workspace.maps = workspace.maps.filter((map) => map.id !== workspace.currentMapId);
  workspace.currentMapId = workspace.maps[0].id;
  selectedNodeId = getCurrentMap().rootId;
  currentViewBox = null;
  commit();
  toast(t('mapDeleted'));
}

function duplicateCurrentMap() {
  flushInspector();
  const map = getCurrentMap();
  snapshot();
  const copy = JSON.parse(JSON.stringify(map));
  copy.id = makeId('map');
  copy.title = `${map.title} (${language === 'bn' ? 'কপি' : 'copy'})`;
  copy.createdAt = new Date().toISOString();
  copy.updatedAt = copy.createdAt;
  workspace.maps.push(copy);
  workspace.currentMapId = copy.id;
  selectedNodeId = copy.rootId;
  currentViewBox = null;
  commit();
  toast(language === 'bn' ? 'ম্যাপের কপি তৈরি হয়েছে' : 'Map duplicated');
}

function renameCurrentMap() {
  const map = getCurrentMap();
  const name = window.prompt(t('mapNamePrompt'), map.title);
  if (name === null || !name.trim()) return;
  snapshot();
  map.title = name.trim();
  updateNode(map, map.rootId, { text: name.trim() });
  commit();
}

function setActiveView(view) {
  activeView = view;
  renderMapList();
  if (view === 'search') setTimeout(() => $('#sidebar-search')?.focus({ preventScroll: true }), 0);
  $$('.sidebar-link[data-view]').forEach((link) => link.classList.toggle('active', link.dataset.view === view));
}

function setViewBox(box) {
  currentViewBox = { ...box };
  $('#mindmap-svg').setAttribute('viewBox', `${box.x} ${box.y} ${box.width} ${box.height}`);
  updateZoomLabel();
  scheduleDraw();
}

function updateZoomLabel() {
  if (!currentViewBox || !fitViewBox) return;
  const percentage = Math.round((fitViewBox.width / currentViewBox.width) * 100);
  zoomValue = percentage;
  $('#zoom-label').textContent = `${percentage}%`;
}

function zoom(factor, centre = null) {
  if (!currentViewBox) return;
  const box = currentViewBox;
  const newWidth = Math.max(220, Math.min(fitViewBox.width * 3.5, box.width * factor));
  const newHeight = newWidth * (box.height / box.width);
  const cx = centre?.x ?? box.x + box.width / 2;
  const cy = centre?.y ?? box.y + box.height / 2;
  const ratio = newWidth / box.width;
  setViewBox({ x: cx - (cx - box.x) * ratio, y: cy - (cy - box.y) * ratio, width: newWidth, height: newHeight });
}

function fitMap() {
  if (!fitViewBox) return;
  setViewBox(fitViewBox);
}

function focusSelectedNode() {
  const map = getCurrentMap();
  const node = findNode(map, selectedNodeId);
  if (!node) return;
  const position = lastLayout?.positions[node.id];
  if (!position) return;
  const box = currentViewBox || fitViewBox;
  setViewBox({ x: position.x - box.width / 2, y: position.y - box.height / 2, width: box.width, height: box.height });
}

function downloadBlob(filename, blob) {
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.append(anchor);
  anchor.click();
  anchor.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1500);
}

function safeFilename(value) {
  return String(value || 'mind-map').replace(/[\\/:*?"<>|\u0000-\u001f]/g, '-').replace(/\s+/g, '-').slice(0, 70) || 'mind-map';
}

function buildExportSvg() {
  const source = $('#mindmap-svg');
  // Export the whole map, not only the on-screen slice a virtualised big map currently draws.
  if (virtualized) drawLayout({ all: true });
  const clone = source.cloneNode(true);
  if (virtualized) drawLayout();
  clone.removeAttribute('class');
  clone.setAttribute('xmlns', SVG_NS);
  clone.setAttribute('width', Math.ceil(layoutBounds.width));
  clone.setAttribute('height', Math.ceil(layoutBounds.height));
  clone.setAttribute('viewBox', `${layoutBounds.x} ${layoutBounds.y} ${layoutBounds.width} ${layoutBounds.height}`);
  clone.querySelectorAll('.selected').forEach((element) => element.classList.remove('selected'));
  const style = svgElement('style', {}, `
    .node-card{fill:#fff;stroke:#dfe2eb;stroke-width:1.5;filter:drop-shadow(0 5px 6px #23304a18)}
    .node-group.root .node-card{fill:var(--node-color,#7056e8);stroke:var(--node-color,#7056e8)}
    .node-title{font-family:Arial,sans-serif;font-size:13px;font-weight:600;fill:#20243a}
    .node-group.root .node-title{fill:#fff;font-weight:700}
    .node-meta{font-family:Arial,sans-serif;font-size:9px;fill:#9297aa}
    .node-group.root .node-meta{fill:#ffffffcc}
    .edge-path{fill:none;stroke:var(--edge-color,#aab2c3);stroke-width:2.3;stroke-linecap:round}
    .node-side-dot{fill:var(--node-color,#7056e8)}.node-task-ring{fill:#fff;stroke:#269d82;stroke-width:1.4}
    .node-task-check{fill:none;stroke:#269d82;stroke-width:1.7;stroke-linecap:round;stroke-linejoin:round}
    .node-collapse{fill:#fff;stroke:#dfe2eb}.node-collapse-text{fill:#697087;font:10px Arial,sans-serif;text-anchor:middle;dominant-baseline:central}
    .node-priority{fill:#d85b69}
  `);
  clone.insertBefore(svgElement('rect', { x: layoutBounds.x, y: layoutBounds.y, width: layoutBounds.width, height: layoutBounds.height, fill: '#ffffff' }), clone.firstChild);
  clone.insertBefore(style, clone.firstChild);
  return new XMLSerializer().serializeToString(clone);
}

async function exportFile(type) {
  const map = getCurrentMap();
  const base = safeFilename(map.title);
  try {
    if (type === 'json') {
      downloadBlob(`${base}.mindnest.json`, new Blob([JSON.stringify(map, null, 2)], { type: 'application/json' }));
    } else if (type === 'markdown') {
      downloadBlob(`${base}.md`, new Blob([mapToMarkdown(map)], { type: 'text/markdown;charset=utf-8' }));
    } else if (type === 'opml') {
      downloadBlob(`${base}.opml`, new Blob([mapToOPML(map)], { type: 'text/xml;charset=utf-8' }));
    } else {
      const source = buildExportSvg();
      const svgBlob = new Blob([source], { type: 'image/svg+xml;charset=utf-8' });
      if (type === 'svg') downloadBlob(`${base}.svg`, svgBlob);
      if (type === 'png') {
        const image = new Image();
        const url = URL.createObjectURL(svgBlob);
        await new Promise((resolve, reject) => {
          image.onload = resolve;
          image.onerror = reject;
          image.src = url;
        });
        const width = layoutBounds.width;
        const height = layoutBounds.height;
        // Mobile browsers fail on canvases above roughly 16M pixels / 8192 px per side; huge maps are scaled down (use SVG for full detail).
        const scale = Math.min(Math.min(2, Math.max(1, 2400 / Math.max(width, height))), Math.sqrt(16_000_000 / (width * height)), 8192 / Math.max(width, height));
        const canvas = document.createElement('canvas');
        canvas.width = Math.max(1, Math.round(width * scale));
        canvas.height = Math.max(1, Math.round(height * scale));
        const context = canvas.getContext('2d');
        context.fillStyle = '#ffffff';
        context.fillRect(0, 0, canvas.width, canvas.height);
        context.drawImage(image, 0, 0, canvas.width, canvas.height);
        URL.revokeObjectURL(url);
        const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/png'));
        canvas.width = canvas.height = 0;
        if (!blob) throw new Error('PNG image could not be created.');
        downloadBlob(`${base}.png`, blob);
      }
    }
    $('#export-dialog').close();
    toast(t('exportSuccess'));
  } catch (error) {
    console.error(error);
    toast(language === 'bn' ? 'এক্সপোর্ট ব্যর্থ হয়েছে। আবার চেষ্টা করুন।' : 'Export failed. Please try again.');
  }
}

async function importFile(file) {
  if (!file) return;
  const content = (await file.text()).replace(/^\uFEFF/, '').trim();
  const extension = file.name.toLowerCase().split('.').pop();
  let map;
  if (['opml', 'xml'].includes(extension) || content.startsWith('<')) {
    map = parseOPML(content);
  } else if (['json', 'mindnest'].includes(extension) || content.startsWith('{')) {
    let parsed;
    try { parsed = JSON.parse(content); } catch { throw new Error(language === 'bn' ? 'JSON ফাইলটি পড়া যায়নি।' : 'The JSON file could not be parsed.'); }
    map = normaliseMap(parsed.map || parsed);
  } else {
    map = parseMarkdownMindMap(content);
  }
  ensureUniqueMapId(map, workspace.maps); // importing the same file twice must not create two maps with one id
  flushInspector();
  snapshot();
  workspace.maps.push(map);
  workspace.currentMapId = map.id;
  selectedNodeId = map.rootId;
  currentViewBox = null;
  commit();
  toast(t('importSuccess'));
}

function toggleSidebar(open = null) {
  const sidebar = $('#sidebar');
  const shouldOpen = open ?? !sidebar.classList.contains('open');
  sidebar.classList.toggle('open', shouldOpen);
  $('#sidebar-scrim').classList.toggle('visible', shouldOpen);
}

function toast(message) {
  const region = $('#toast-region');
  const element = document.createElement('div');
  element.className = 'toast';
  element.textContent = message;
  region.append(element);
  setTimeout(() => element.remove(), 2600);
}

// Top-level controls
$('#new-map').addEventListener('click', newMap);
$('#sidebar-new-map').addEventListener('click', newMap);
$('#empty-add').addEventListener('click', addNewChild);
$('#add-child').addEventListener('click', addNewChild);
$('#add-sibling').addEventListener('click', addNewSibling);
$('#quick-add').addEventListener('click', addNewChild);
$('#quick-focus').addEventListener('click', focusSelectedNode);
$('#undo').addEventListener('click', undo);
$('#redo').addEventListener('click', redo);
$('#fit-view').addEventListener('click', fitMap);
$('#zoom-in').addEventListener('click', () => zoom(.82));
$('#zoom-out').addEventListener('click', () => zoom(1.22));
$('#delete-node').addEventListener('click', removeSelectedNode);
$('#share-export').addEventListener('click', () => $('#export-dialog').showModal());
$('#more-menu-button').addEventListener('click', () => $('#more-menu').classList.toggle('hidden'));
$('#more-menu').addEventListener('click', (event) => {
  const action = event.target.closest('[data-action]')?.dataset.action;
  if (!action) return;
  $('#more-menu').classList.add('hidden');
  if (action === 'import') $('#file-input').click();
  if (action === 'duplicate') duplicateCurrentMap();
  if (action === 'rename-map') renameCurrentMap();
  if (action === 'delete-map') deleteCurrentMap();
});
$('#language-toggle').addEventListener('click', () => {
  language = language === 'bn' ? 'en' : 'bn';
  store.set('mindnest.language', language);
  applyLanguage();
});
$('#theme-toggle').addEventListener('click', () => {
  theme = theme === 'light' ? 'dark' : 'light';
  store.set('mindnest.theme', theme);
  applyTheme();
  renderMap();
});
$('#help-button').addEventListener('click', () => $('#help-dialog').showModal());
$('#help-button').title = t('help');
$('#about-button').addEventListener('click', () => $('#about-dialog').showModal());
$('#help-button').addEventListener('click', () => toggleSidebar(false));
$('#sidebar-toggle').addEventListener('click', () => toggleSidebar());
$('#sidebar-scrim').addEventListener('click', () => toggleSidebar(false));
$('#inspector-close').addEventListener('click', () => $('#inspector').classList.remove('open'));
$('#file-input').addEventListener('change', async (event) => {
  try { await importFile(event.target.files?.[0]); }
  catch (error) { console.error(error); toast(`${t('importError')}: ${error.message}`); }
  finally { event.target.value = ''; }
});
$('#export-dialog').addEventListener('click', (event) => {
  const type = event.target.closest('[data-export]')?.dataset.export;
  if (type) exportFile(type);
});
$('#collapse-all').addEventListener('click', () => {
  const map = getCurrentMap();
  snapshot();
  const collapse = !allCollapsed(map);
  for (const node of Object.values(map.nodes)) if (node.id !== map.rootId && node.children.length) node.collapsed = collapse;
  commit();
});

// Sidebar navigation and node selection
$$('.sidebar-link[data-view]').forEach((link) => link.addEventListener('click', () => setActiveView(link.dataset.view)));
$('#map-list').addEventListener('click', (event) => {
  const row = event.target.closest('[data-node-id]');
  if (row) {
    const nodeId = row.dataset.nodeId;
    const map = getCurrentMap();
    if (event.target.closest('.outline-toggle')) {
      const node = findNode(map, nodeId);
      if (node?.children.length) {
        snapshot();
        toggleCollapsed(map, nodeId);
        commit();
      }
      return;
    }
    // Reveal a node hidden under a collapsed ancestor before focusing it.
    let current = findNode(map, nodeId);
    let didExpand = false;
    while (current?.parentId) {
      const parent = findNode(map, current.parentId);
      if (parent?.collapsed) { parent.collapsed = false; didExpand = true; }
      current = parent;
    }
    selectNode(nodeId, true);
    if (didExpand) { renderMap(); saveWorkspaceSoon(); }
    if (matchMedia('(max-width: 900px)').matches) toggleSidebar(false);
    return;
  }
  const mapButton = event.target.closest('[data-map-id]');
  if (mapButton) {
    changeMap(mapButton.dataset.mapId);
    if (matchMedia('(max-width: 900px)').matches) toggleSidebar(false);
  }
});

$('#node-layer').addEventListener('click', (event) => {
  const actionElement = event.target.closest('[data-node-action]');
  if (actionElement) {
    event.stopPropagation();
    const id = actionElement.dataset.nodeId;
    snapshot();
    toggleCollapsed(getCurrentMap(), id);
    commit();
    return;
  }
  const nodeElement = event.target.closest('[data-node-id]');
  if (nodeElement) selectNode(nodeElement.dataset.nodeId, true);
});
$('#node-layer').addEventListener('dblclick', (event) => {
  const nodeElement = event.target.closest('[data-node-id]');
  if (!nodeElement) return;
  const node = findNode(getCurrentMap(), nodeElement.dataset.nodeId);
  const name = window.prompt(t('nodeNamePrompt'), node.text);
  if (name === null || !name.trim()) return;
  snapshot();
  updateNode(getCurrentMap(), node.id, { text: name.trim() });
  commit();
});
$('#node-layer').addEventListener('keydown', (event) => {
  if (event.key === ' ') {
    const nodeElement = event.target.closest('[data-node-id]');
    if (nodeElement) { event.preventDefault(); selectNode(nodeElement.dataset.nodeId, true); }
  }
});

$('#inspector-content').addEventListener('submit', (event) => {
  if (event.target.id !== 'node-form') return;
  event.preventDefault();
  const form = new FormData(event.target);
  const map = getCurrentMap();
  snapshot();
  const isTask = form.get('isTask') === 'on';
  updateNode(map, selectedNodeId, {
    text: form.get('text'),
    note: form.get('note'),
    priority: form.get('priority'),
    isTask,
    done: isTask && form.get('done') === 'on',
  });
  commit();
  toast(language === 'bn' ? 'বিষয়ের তথ্য সংরক্ষিত হয়েছে' : 'Topic details saved');
});
$('#inspector-content').addEventListener('click', (event) => {
  const button = event.target.closest('[data-color]');
  if (!button) return;
  snapshot();
  updateNode(getCurrentMap(), selectedNodeId, { color: button.dataset.color });
  commit();
});
$('#inspector-content').addEventListener('change', (event) => {
  if (event.target.name === 'isTask') {
    const row = $('#done-row');
    if (row) row.style.display = event.target.checked ? '' : 'none';
    if (!event.target.checked && row) { const box = row.querySelector('input'); if (box) box.checked = false; }
    return;
  }
  if (event.target.id !== 'custom-color') return;
  snapshot();
  updateNode(getCurrentMap(), selectedNodeId, { color: event.target.value });
  commit();
});

// Pan, wheel zoom and touch pinch on the SVG canvas.
const svg = $('#mindmap-svg');
svg.addEventListener('pointerdown', (event) => {
  pointers.set(event.pointerId, { x: event.clientX, y: event.clientY });
  if (pointers.size === 2) {
    const pair = [...pointers.values()];
    pointerState = { type: 'pinch', distance: Math.hypot(pair[0].x - pair[1].x, pair[0].y - pair[1].y), box: { ...currentViewBox } };
    return;
  }
  if (event.target.closest('.node-group')) return;
  svg.setPointerCapture?.(event.pointerId);
  pointerState = { type: 'pan', x: event.clientX, y: event.clientY, box: { ...currentViewBox } };
});
svg.addEventListener('pointermove', (event) => {
  if (pointers.has(event.pointerId)) pointers.set(event.pointerId, { x: event.clientX, y: event.clientY });
  if (!pointerState) return;
  const rect = svg.getBoundingClientRect();
  if (pointerState.type === 'pinch' && pointers.size >= 2) {
    const pair = [...pointers.values()];
    const distance = Math.hypot(pair[0].x - pair[1].x, pair[0].y - pair[1].y);
    if (distance > 0 && pointerState.distance > 0) {
      const factor = pointerState.distance / distance;
      const box = pointerState.box;
      const width = Math.max(220, Math.min(fitViewBox.width * 3.5, box.width * factor));
      setViewBox({ x: box.x + (box.width - width) / 2, y: box.y + (box.height - box.height * (width / box.width)) / 2, width, height: box.height * (width / box.width) });
    }
  } else if (pointerState.type === 'pan') {
    const dx = (event.clientX - pointerState.x) / rect.width * pointerState.box.width;
    const dy = (event.clientY - pointerState.y) / rect.height * pointerState.box.height;
    setViewBox({ ...pointerState.box, x: pointerState.box.x - dx, y: pointerState.box.y - dy });
  }
});
const finishPointer = (event) => {
  pointers.delete(event.pointerId);
  pointerState = null;
  if (pointers.size === 1) pointers.clear();
};
// Listen on window so a finger released outside the canvas can never leave a stale pointer behind.
window.addEventListener('pointerup', finishPointer);
window.addEventListener('pointercancel', finishPointer);
svg.addEventListener('wheel', (event) => {
  event.preventDefault();
  const rect = svg.getBoundingClientRect();
  const x = currentViewBox.x + (event.clientX - rect.left) / rect.width * currentViewBox.width;
  const y = currentViewBox.y + (event.clientY - rect.top) / rect.height * currentViewBox.height;
  zoom(event.deltaY > 0 ? 1.12 : .89, { x, y });
}, { passive: false });

// Keyboard shortcuts, with text-editing safeguards.
// Tab / Enter / Delete only act while the canvas (or nothing) has focus, so buttons, dialogs
// and form fields keep their normal keyboard behaviour.
function canvasHasFocus() {
  const active = document.activeElement;
  return active === document.body || Boolean(active?.closest?.('#mindmap-svg'));
}

document.addEventListener('keydown', (event) => {
  const active = document.activeElement;
  const editing = ['INPUT', 'TEXTAREA', 'SELECT'].includes(active?.tagName) || active?.isContentEditable;
  const modifier = event.ctrlKey || event.metaKey;
  const key = event.key.toLowerCase();
  if (modifier && key === 'z') {
    if (editing) return;
    event.preventDefault();
    if (event.shiftKey) redo(); else undo();
  } else if (modifier && key === 'y') {
    if (editing) return;
    event.preventDefault();
    redo();
  } else if (modifier && key === 'f') {
    event.preventDefault();
    setActiveView('search');
    if (matchMedia('(max-width: 900px)').matches) toggleSidebar(true);
    setTimeout(() => $('#sidebar-search')?.focus(), 20);
  } else if (event.key === 'Escape') {
    $('#more-menu').classList.add('hidden');
    toggleSidebar(false);
  } else if (!modifier && !event.altKey && !editing && !document.querySelector('dialog[open]') && canvasHasFocus()) {
    if (event.key === 'Tab' && !event.shiftKey) {
      event.preventDefault();
      addNewChild();
    } else if (event.key === 'Enter') {
      event.preventDefault();
      addNewSibling();
    } else if (event.key === 'Delete' || event.key === 'Backspace') {
      event.preventDefault();
      removeSelectedNode();
    }
  }
});

document.addEventListener('click', (event) => {
  if (!event.target.closest('#more-menu') && !event.target.closest('#more-menu-button')) $('#more-menu').classList.add('hidden');
});

// Keep the viewBox in step with the canvas size (rotation, sidebar, keyboard).
if ('ResizeObserver' in window) {
  new ResizeObserver(() => {
    if (!layoutBounds) return;
    fitViewBox = fitBoxFor(layoutBounds);
    if (currentViewBox) {
      const centreX = currentViewBox.x + currentViewBox.width / 2;
      const centreY = currentViewBox.y + currentViewBox.height / 2;
      const height = currentViewBox.width * viewportAspect();
      setViewBox({ x: centreX - currentViewBox.width / 2, y: centreY - height / 2, width: currentViewBox.width, height });
    }
  }).observe($('#editor-stage'));
}
requestPersistentStorage();
window.addEventListener('pagehide', flushSave);
document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'hidden') flushSave(); });

// Initialize and register the offline app shell.
applyTheme();
applyLanguage();
updateUndoRedo();
if (startupNotice === 'recovered') {
  toast(language === 'bn' ? 'কিছু সংরক্ষিত ডেটা পড়া যায়নি; মূল ডেটা recovery কপি হিসেবে রাখা হয়েছে।' : 'Some saved data could not be read; the original was kept as a recovery copy.');
}
if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
  window.addEventListener('load', () => navigator.serviceWorker.register('./sw.js').catch((error) => console.warn('Service worker registration failed:', error)));
}
