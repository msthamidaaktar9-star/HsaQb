export const STORAGE_KEY = 'mindnest.workspace.v1';
export const SCHEMA_VERSION = 1;

function safeColor(value) {
  const color = String(value ?? '');
  return /^#[0-9a-fA-F]{6}$/.test(color) ? color : '';
}

export function makeId(prefix = 'n') {
  const random = globalThis.crypto?.randomUUID?.() ?? `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
  return `${prefix}-${random}`;
}

export function makeNode(text, parentId = null, extra = {}) {
  return {
    id: makeId('node'),
    text: String(text || 'নতুন বিষয়').trim() || 'নতুন বিষয়',
    parentId,
    children: [],
    note: '',
    color: '',
    priority: 'normal',
    isTask: false,
    done: false,
    collapsed: false,
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString(),
    ...extra,
  };
}

export function createMap(title = 'নতুন Mind Map', rootText = title) {
  const root = makeNode(rootText, null, { color: '#7657e8' });
  return {
    id: makeId('map'),
    schemaVersion: SCHEMA_VERSION,
    title,
    rootId: root.id,
    nodes: { [root.id]: root },
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString(),
  };
}

export function createDemoMap() {
  const map = createMap('আমার পরিকল্পনা', 'আমার পরিকল্পনা');
  const root = map.nodes[map.rootId];
  const branches = [
    {
      text: 'শেখা ও দক্ষতা', color: '#6a8ef5', note: 'নতুন জ্ঞান ও দক্ষতা অর্জনের পরিকল্পনা', children: [
        { text: 'প্রতিদিন ৩০ মিনিট পড়া', done: true },
        { text: 'JavaScript অনুশীলন', children: [{ text: 'DOM ও Events' }, { text: 'PWA তৈরি' }] },
        { text: 'ইংরেজি চর্চা' },
      ],
    },
    {
      text: 'প্রজেক্ট', color: '#28a58c', note: 'চলমান কাজ ও ডেলিভারি', children: [
        { text: 'Mind Map অ্যাপ', priority: 'high', children: [{ text: 'Editor তৈরি' }, { text: 'Export যোগ করা' }, { text: 'মোবাইলে পরীক্ষা' }] },
        { text: 'Portfolio আপডেট' },
      ],
    },
    {
      text: 'ব্যক্তিগত লক্ষ্য', color: '#e69c45', children: [
        { text: 'সাপ্তাহিক পরিকল্পনা' },
        { text: 'সময় ব্যবস্থাপনা' },
        { text: 'স্বাস্থ্য ও বিশ্রাম' },
      ],
    },
    {
      text: 'আইডিয়া ব্যাংক', color: '#bf76cf', children: [
        { text: 'নতুন ফিচারের ধারণা' },
        { text: 'ব্যবহারকারীর মতামত' },
      ],
    },
  ];

  const addBranch = (parent, spec) => {
    const node = makeNode(spec.text, parent.id, {
      color: spec.color || '',
      note: spec.note || '',
      isTask: Boolean(spec.isTask || spec.done),
      done: Boolean(spec.done),
      priority: spec.priority || 'normal',
    });
    map.nodes[node.id] = node;
    parent.children.push(node.id);
    for (const childSpec of spec.children || []) addBranch(node, childSpec);
  };
  for (const branch of branches) addBranch(root, branch);
  return map;
}

export function findNode(map, nodeId) {
  return map?.nodes && Object.hasOwn(map.nodes, nodeId) ? map.nodes[nodeId] : null;
}

export function addChild(map, parentId, text = 'নতুন বিষয়') {
  const parent = findNode(map, parentId);
  if (!parent) throw new Error('Parent node পাওয়া যায়নি।');
  const node = makeNode(text, parentId);
  map.nodes[node.id] = node;
  parent.children.push(node.id);
  parent.collapsed = false;
  touchMap(map);
  return node.id;
}

export function addSibling(map, nodeId, text = 'নতুন বিষয়') {
  const node = findNode(map, nodeId);
  if (!node) throw new Error('Node পাওয়া যায়নি।');
  if (!node.parentId) return addChild(map, nodeId, text);
  const parent = findNode(map, node.parentId);
  parent.collapsed = false;
  const newNode = makeNode(text, parent.id);
  map.nodes[newNode.id] = newNode;
  const index = parent.children.indexOf(nodeId);
  parent.children.splice(index + 1, 0, newNode.id);
  touchMap(map);
  return newNode.id;
}

export function updateNode(map, nodeId, patch) {
  const node = findNode(map, nodeId);
  if (!node) throw new Error('Node পাওয়া যায়নি।');
  const allowed = ['text', 'note', 'color', 'priority', 'isTask', 'done'];
  for (const key of allowed) {
    if (Object.hasOwn(patch, key)) {
      if (key === 'text') node.text = String(patch.text).trim() || 'নামহীন বিষয়';
      else if (key === 'priority') node.priority = ['low', 'normal', 'high'].includes(patch.priority) ? patch.priority : 'normal';
      else if (key === 'done' || key === 'isTask') node[key] = Boolean(patch[key]);
      else if (key === 'color') node.color = safeColor(patch.color);
      else node[key] = String(patch[key] ?? '');
    }
  }
  node.updatedAt = new Date().toISOString();
  if (nodeId === map.rootId && Object.hasOwn(patch, 'text')) map.title = node.text;
  touchMap(map);
  return node;
}

export function toggleCollapsed(map, nodeId) {
  const node = findNode(map, nodeId);
  if (!node || !node.children.length) return;
  node.collapsed = !node.collapsed;
  touchMap(map);
}

export function deleteNode(map, nodeId) {
  const node = findNode(map, nodeId);
  if (!node) return false;
  if (!node.parentId) throw new Error('Root node মুছে ফেলা যাবে না।');
  const parent = findNode(map, node.parentId);
  parent.children = parent.children.filter((id) => id !== nodeId);
  const pending = [nodeId];
  while (pending.length) {
    const current = findNode(map, pending.pop());
    if (!current) continue;
    pending.push(...current.children);
    delete map.nodes[current.id];
  }
  touchMap(map);
  return true;
}

export function touchMap(map) {
  map.updatedAt = new Date().toISOString();
}

export function walkTree(map, callback, nodeId = map.rootId, depth = 0) {
  const node = findNode(map, nodeId);
  if (!node) return;
  callback(node, depth);
  for (const childId of node.children || []) walkTree(map, callback, childId, depth + 1);
}

export function visibleTree(map) {
  const result = [];
  const visit = (id, depth) => {
    const node = findNode(map, id);
    if (!node) return;
    result.push({ node, depth });
    if (!node.collapsed) for (const childId of node.children) visit(childId, depth + 1);
  };
  visit(map.rootId, 0);
  return result;
}

export function validateMap(input) {
  if (!input || typeof input !== 'object' || !input.nodes || typeof input.nodes !== 'object') {
    throw new Error('ফাইলটি বৈধ MindNest JSON নয়।');
  }
  if (typeof input.rootId !== 'string' || !Object.hasOwn(input.nodes, input.rootId)) throw new Error('Mind Map-এর root node পাওয়া যায়নি।');
  if (Object.hasOwn(input.nodes, '__proto__')) throw new Error('Node id অবৈধ।');
  const seen = new Set();
  // Iterative walk: deep (10k+ levels) imported maps must not overflow the call stack.
  const pending = [[input.rootId, null]];
  while (pending.length) {
    const [id, parentId] = pending.pop();
    if (seen.has(id)) throw new Error('Mind Map-এ cycle বা duplicate reference আছে।');
    if (typeof id !== 'string' || !Object.hasOwn(input.nodes, id)) throw new Error(`Node পাওয়া যায়নি: ${id}`);
    const node = input.nodes[id];
    if (!node || typeof node !== 'object') throw new Error(`Node পাওয়া যায়নি: ${id}`);
    if ((node.parentId ?? null) !== parentId) throw new Error(`Node parent mismatch: ${id}`);
    if (!Array.isArray(node.children)) throw new Error(`Node children format ভুল: ${id}`);
    seen.add(id);
    for (const childId of node.children) pending.push([childId, id]);
  }
  if (seen.size !== Object.keys(input.nodes).length) throw new Error('Mind Map-এ বিচ্ছিন্ন node পাওয়া গেছে।');
  return true;
}

export function normaliseMap(input) {
  validateMap(input);
  const nodes = {};
  for (const [id, raw] of Object.entries(input.nodes)) {
    nodes[id] = {
      id,
      text: String(raw.text ?? 'নামহীন বিষয়'),
      parentId: raw.parentId ?? null,
      children: [...raw.children],
      note: String(raw.note ?? ''),
      color: safeColor(raw.color),
      priority: ['low', 'normal', 'high'].includes(raw.priority) ? raw.priority : 'normal',
      isTask: Boolean(raw.isTask || raw.done),
      done: Boolean(raw.done),
      collapsed: Boolean(raw.collapsed),
      createdAt: raw.createdAt || new Date().toISOString(),
      updatedAt: raw.updatedAt || new Date().toISOString(),
    };
  }
  return {
    id: String(input.id || makeId('map')),
    schemaVersion: SCHEMA_VERSION,
    title: String(input.title || 'Imported Mind Map'),
    rootId: input.rootId,
    nodes,
    createdAt: input.createdAt || new Date().toISOString(),
    updatedAt: input.updatedAt || new Date().toISOString(),
  };
}

export function mapToMarkdown(map) {
  const lines = [`# ${map.title || findNode(map, map.rootId)?.text || 'Mind Map'}`, ''];
  const visit = (id, depth) => {
    const node = findNode(map, id);
    if (!node) return;
    if (id !== map.rootId) {
      const prefix = '  '.repeat(Math.max(0, depth - 1));
      const taskPrefix = node.isTask || node.done ? ` ${node.done ? '[x]' : '[ ]'}` : '';
      lines.push(`${prefix}-${taskPrefix} ${node.text}${node.priority === 'high' ? ' **(High priority)**' : ''}`);
      if (node.note) lines.push(`${prefix}  > ${node.note.replace(/\n/g, `\n${prefix}  > `)}`);
    }
    node.children.forEach((childId) => visit(childId, depth + 1));
  };
  visit(map.rootId, 0);
  return `${lines.join('\n')}\n`;
}

export function mapToOPML(map) {
  const esc = (value) => String(value ?? '').replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
  const build = (id) => {
    const node = findNode(map, id);
    const attrs = [`text="${esc(node.text)}"`];
    if (node.note) attrs.push(`_note="${esc(node.note)}"`);
    if (node.isTask || node.done) attrs.push('task="true"');
    if (node.done) attrs.push('done="true"');
    if (node.priority !== 'normal') attrs.push(`priority="${esc(node.priority)}"`);
    if (node.color) attrs.push(`color="${esc(node.color)}"`);
    return `<outline ${attrs.join(' ')}>${node.children.map(build).join('')}</outline>`;
  };
  return `<?xml version="1.0" encoding="UTF-8"?>\n<opml version="2.0"><head><title>${esc(map.title)}</title></head><body>${build(map.rootId)}</body></opml>`;
}

export function parseMarkdownMindMap(text) {
  const lines = String(text).replace(/\r/g, '').split('\n');
  let title = 'Imported Mind Map';
  const map = createMap(title, title);
  const stack = [{ depth: 0, id: map.rootId }];
  let lastNodeId = null;
  let hasTitle = false;
  let baseDepth = 0; // depth of the most recent heading; bullets nest below it
  const pushNode = (depth, textValue) => {
    while (stack.length > 1 && stack.at(-1).depth >= depth) stack.pop();
    const nodeId = addChild(map, stack.at(-1).id, textValue);
    stack.push({ depth, id: nodeId });
    lastNodeId = nodeId;
    return nodeId;
  };
  for (const rawLine of lines) {
    const line = rawLine.trimEnd();
    if (!line.trim()) continue;
    const heading = line.match(/^(#{1,6})\s+(.+)$/);
    const bullet = line.match(/^(\s*)(?:[-*+]\s+|\d+[.)]\s+)(?:\[([ xX])\]\s*)?(.+)$/);
    const noteLine = line.match(/^\s*>\s?(.*)$/);
    if (heading) {
      const level = heading[1].length;
      const headingText = heading[2].trim();
      if (!hasTitle && level === 1 && stack.length === 1) {
        hasTitle = true;
        title = headingText;
        map.title = title;
        map.nodes[map.rootId].text = title;
        continue;
      }
      baseDepth = Math.max(1, level - (hasTitle ? 1 : 0));
      pushNode(baseDepth, headingText);
      continue;
    }
    if (noteLine && lastNodeId) {
      const current = findNode(map, lastNodeId);
      current.note = `${current.note}${current.note ? '\n' : ''}${noteLine[1]}`;
      continue;
    }
    if (bullet) {
      const indent = Math.floor(bullet[1].replace(/\t/g, '  ').length / 2) + 1 + baseDepth;
      const rawText = bullet[3].trim();
      const highPriority = rawText.endsWith(' **(High priority)**');
      const textValue = rawText.replace(/ \*\*\(High priority\)\*\*$/, '');
      const nodeId = pushNode(indent, textValue);
      const patch = { priority: highPriority ? 'high' : 'normal' };
      if (bullet[2] !== undefined) { patch.isTask = true; patch.done = bullet[2].toLowerCase() === 'x'; }
      updateNode(map, nodeId, patch);
      continue;
    }
    if (stack.length === 1 && !hasTitle) {
      hasTitle = true;
      title = line.trim();
      map.title = title;
      map.nodes[map.rootId].text = title;
    }
  }
  return map;
}

export function parseOPML(xmlText) {
  const parser = new DOMParser();
  const doc = parser.parseFromString(String(xmlText), 'application/xml');
  if (doc.querySelector('parsererror')) throw new Error('OPML ফাইলটি পড়া যায়নি।');
  const title = doc.querySelector('head > title')?.textContent?.trim() || 'Imported OPML';
  const body = doc.querySelector('body');
  const tops = body ? [...body.children].filter((el) => el.tagName.toLowerCase() === 'outline') : [];
  if (!tops.length) throw new Error('OPML-এ outline খুঁজে পাওয়া যায়নি।');
  // One top-level outline becomes the root; several become children of a title root (nothing is dropped).
  const first = tops.length === 1 ? tops[0] : body;
  const map = createMap(title, tops.length === 1 ? (tops[0].getAttribute('text') || title) : title);
  const root = map.nodes[map.rootId];
  if (tops.length === 1) root.note = first.getAttribute('_note') || '';
  const build = (outline, parent) => {
    for (const child of [...outline.children].filter((el) => el.tagName.toLowerCase() === 'outline')) {
      const nodeId = addChild(map, parent.id, child.getAttribute('text') || 'নামহীন বিষয়');
      const node = map.nodes[nodeId];
      node.note = child.getAttribute('_note') || '';
      node.isTask = child.getAttribute('task') === 'true' || child.getAttribute('done') === 'true';
      node.done = child.getAttribute('done') === 'true';
      node.priority = ['low', 'normal', 'high'].includes(child.getAttribute('priority')) ? child.getAttribute('priority') : 'normal';
      node.color = safeColor(child.getAttribute('color'));
      build(child, node);
    }
  };
  build(first, root);
  return map;
}

export function getLayout(map, options = {}) {
  const nodeWidth = options.nodeWidth || 186;
  const nodeHeight = options.nodeHeight || 58;
  const horizontalGap = options.horizontalGap || 248;
  const verticalGap = options.verticalGap || 24;
  const root = findNode(map, map.rootId);
  const positions = {};
  const edges = [];
  const heightCache = new Map();

  const subtreeHeight = (id) => {
    if (heightCache.has(id)) return heightCache.get(id);
    const node = findNode(map, id);
    if (!node || node.collapsed || !node.children.length) {
      heightCache.set(id, nodeHeight);
      return nodeHeight;
    }
    const childHeights = node.children.map(subtreeHeight);
    const childrenHeight = childHeights.reduce((sum, value) => sum + value, 0) + verticalGap * Math.max(0, childHeights.length - 1);
    const result = Math.max(nodeHeight, childrenHeight);
    heightCache.set(id, result);
    return result;
  };

  const rootX = options.rootX || 0;
  const rootY = options.rootY || 0;
  positions[root.id] = { id: root.id, x: rootX, y: rootY, width: nodeWidth, height: nodeHeight, depth: 0, side: 0 };
  const sides = { '-1': [], '1': [] };
  root.children.forEach((id, index) => sides[index % 2 === 0 ? '1' : '-1'].push(id));

  const layoutBranch = (id, depth, side, top, parentId) => {
    const node = findNode(map, id);
    if (!node) return;
    const height = subtreeHeight(id);
    const y = top + height / 2;
    const x = rootX + side * depth * horizontalGap;
    positions[id] = { id, x, y, width: nodeWidth, height: nodeHeight, depth, side };
    edges.push({ from: parentId, to: id, side });
    if (node.collapsed || !node.children.length) return;
    const childHeights = node.children.map(subtreeHeight);
    const total = childHeights.reduce((sum, value) => sum + value, 0) + verticalGap * Math.max(0, childHeights.length - 1);
    let childTop = y - total / 2;
    node.children.forEach((childId, index) => {
      layoutBranch(childId, depth + 1, side, childTop, id);
      childTop += childHeights[index] + verticalGap;
    });
  };

  for (const side of [-1, 1]) {
    const ids = sides[String(side)];
    if (!ids.length) continue;
    const heights = ids.map(subtreeHeight);
    const total = heights.reduce((sum, value) => sum + value, 0) + verticalGap * Math.max(0, heights.length - 1);
    let top = rootY - total / 2;
    ids.forEach((id, index) => {
      layoutBranch(id, 1, side, top, root.id);
      top += heights[index] + verticalGap;
    });
  }

  let minX = Infinity, maxX = -Infinity, minY = Infinity, maxY = -Infinity;
  for (const p of Object.values(positions)) {
    minX = Math.min(minX, p.x - p.width / 2);
    maxX = Math.max(maxX, p.x + p.width / 2);
    minY = Math.min(minY, p.y - p.height / 2);
    maxY = Math.max(maxY, p.y + p.height / 2);
  }
  const pad = options.padding || 100;
  return {
    positions,
    edges,
    bounds: { x: minX - pad, y: minY - pad, width: Math.max(1000, maxX - minX + pad * 2), height: Math.max(700, maxY - minY + pad * 2) },
  };
}

// Gives an imported/duplicated map a fresh id when it would collide with an existing one.
export function ensureUniqueMapId(map, existingMaps) {
  const taken = new Set(existingMaps.map((item) => item.id));
  if (taken.has(map.id)) map.id = makeId('map');
  return map;
}

// Single source of truth for task counts (the root is never counted as a task).
export function getTaskStats(map) {
  const tasks = Object.values(map.nodes).filter((node) => node.id !== map.rootId && (node.isTask || node.done));
  const done = tasks.filter((node) => node.done).length;
  return { tasks, done, open: tasks.length - done };
}
