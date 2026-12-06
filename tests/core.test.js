import test from 'node:test';
import assert from 'node:assert/strict';
import {
  addChild, addSibling, createMap, deleteNode, ensureUniqueMapId, getTaskStats, findNode, getLayout,
  mapToMarkdown, mapToOPML, normaliseMap, parseMarkdownMindMap,
  updateNode, validateMap,
} from '../src/core.js';

test('creates a valid map with root node', () => {
  const map = createMap('Test map');
  assert.equal(findNode(map, map.rootId).text, 'Test map');
  assert.equal(validateMap(map), true);
});

test('adds child and sibling nodes with valid parent links', () => {
  const map = createMap('Root');
  const first = addChild(map, map.rootId, 'First');
  const second = addSibling(map, first, 'Second');
  assert.deepEqual(map.nodes[map.rootId].children, [first, second]);
  assert.equal(map.nodes[second].parentId, map.rootId);
  assert.equal(validateMap(map), true);
});

test('updates node metadata and removes a complete subtree', () => {
  const map = createMap('Root');
  const parent = addChild(map, map.rootId, 'Parent');
  const child = addChild(map, parent, 'Child');
  updateNode(map, child, { done: true, priority: 'high', note: 'A note' });
  assert.equal(map.nodes[child].done, true);
  assert.equal(map.nodes[child].priority, 'high');
  deleteNode(map, parent);
  assert.equal(findNode(map, parent), null);
  assert.equal(findNode(map, child), null);
  assert.equal(validateMap(map), true);
});

test('root cannot be deleted', () => {
  const map = createMap('Root');
  assert.throws(() => deleteNode(map, map.rootId), /Root node/);
});

test('layout includes every visible node and an edge per non-root node', () => {
  const map = createMap('Root');
  const a = addChild(map, map.rootId, 'A');
  addChild(map, a, 'A1');
  addChild(map, map.rootId, 'B');
  const layout = getLayout(map);
  assert.equal(Object.keys(layout.positions).length, 4);
  assert.equal(layout.edges.length, 3);
  assert.ok(layout.bounds.width > 0 && layout.bounds.height > 0);
});

test('Markdown export and import preserve the outline and done status', () => {
  const map = createMap('Roadmap');
  const first = addChild(map, map.rootId, 'Build editor');
  updateNode(map, first, { done: true, note: 'Important\nsecond line', priority: 'high' });
  addChild(map, first, 'Add export');
  const markdown = mapToMarkdown(map);
  const imported = parseMarkdownMindMap(markdown);
  assert.equal(imported.title, 'Roadmap');
  const root = imported.nodes[imported.rootId];
  const importedFirst = imported.nodes[root.children[0]];
  assert.equal(importedFirst.text, 'Build editor');
  assert.equal(importedFirst.isTask, true);
  assert.equal(importedFirst.done, true);
  assert.equal(importedFirst.note, 'Important\nsecond line');
  assert.equal(importedFirst.priority, 'high');
  assert.equal(importedFirst.children.length, 1);
  assert.equal(validateMap(imported), true);
});

test('OPML export contains nested outline entries', () => {
  const map = createMap('Roadmap');
  const first = addChild(map, map.rootId, 'First & second');
  addChild(map, first, 'Nested');
  const opml = mapToOPML(map);
  assert.match(opml, /First &amp; second/);
  assert.match(opml, /Nested/);
  assert.match(opml, /First &amp; second/);
});

test('normaliseMap rejects disconnected/corrupted nodes', () => {
  const map = createMap('Root');
  map.nodes.orphan = { id: 'orphan', parentId: null, children: [], text: 'Orphan' };
  assert.throws(() => normaliseMap(map));
});


test('collapsed branches are omitted from visible layout', () => {
  const map = createMap('Root');
  const branch = addChild(map, map.rootId, 'Branch');
  const child = addChild(map, branch, 'Hidden child');
  map.nodes[branch].collapsed = true;
  const layout = getLayout(map);
  assert.ok(layout.positions[branch]);
  assert.equal(layout.positions[child], undefined);
});

test('unsafe imported colors are discarded', () => {
  const map = createMap('Root');
  const child = addChild(map, map.rootId, 'Child');
  updateNode(map, child, { color: 'red; background:url(javascript:alert(1))' });
  assert.equal(map.nodes[child].color, '');
});

test('duplicate child references and cycles are rejected', () => {
  const map = createMap('Root');
  const child = addChild(map, map.rootId, 'Child');
  map.nodes[child].children.push(map.rootId);
  assert.throws(() => validateMap(map));
});

test('renaming the root topic keeps the map title in sync', () => {
  const map = createMap('Old');
  updateNode(map, map.rootId, { text: 'New title' });
  assert.equal(map.title, 'New title');
});

test('deep chains validate and delete without stack overflow', () => {
  const map = createMap('Deep');
  let parent = map.rootId;
  for (let i = 0; i < 20000; i += 1) parent = addChild(map, parent, `n${i}`);
  assert.equal(validateMap(map), true);
  const first = map.nodes[map.rootId].children[0];
  assert.equal(deleteNode(map, first), true);
  assert.equal(Object.keys(map.nodes).length, 1);
});

test('imported maps cannot use __proto__ as a node id', () => {
  const raw = JSON.parse('{"rootId":"r","nodes":{"r":{"id":"r","parentId":null,"children":["__proto__"]},"__proto__":{"id":"__proto__","parentId":"r","children":[]}}}');
  assert.throws(() => validateMap(raw));
});

test('markdown headings become a nested hierarchy with bullets below them', () => {
  const map = parseMarkdownMindMap('# Plan\n\n## Phase 1\n- Task A\n  - Sub A\n- Task B\n\n## Phase 2\n- Task C\n');
  assert.equal(map.title, 'Plan');
  const root = map.nodes[map.rootId];
  assert.deepEqual(root.children.map((id) => map.nodes[id].text), ['Phase 1', 'Phase 2']);
  const phase1 = map.nodes[root.children[0]];
  assert.deepEqual(phase1.children.map((id) => map.nodes[id].text), ['Task A', 'Task B']);
  assert.equal(map.nodes[map.nodes[phase1.children[0]].children[0]].text, 'Sub A');
  assert.equal(map.nodes[map.nodes[root.children[1]].children[0]].text, 'Task C');
  assert.equal(validateMap(map), true);
});

test('ensureUniqueMapId renames a colliding import and keeps a free id', () => {
  const existing = createMap('A');
  const clash = JSON.parse(JSON.stringify(existing));
  const originalId = clash.id;
  ensureUniqueMapId(clash, [existing]);
  assert.notEqual(clash.id, originalId);
  const fresh = createMap('B');
  const freshId = fresh.id;
  ensureUniqueMapId(fresh, [existing]);
  assert.equal(fresh.id, freshId);
});

test('task stats ignore the root and count open vs done', () => {
  const map = createMap('Root');
  const a = addChild(map, map.rootId, 'A');
  const b = addChild(map, map.rootId, 'B');
  addChild(map, map.rootId, 'C');
  updateNode(map, a, { isTask: true });
  updateNode(map, b, { isTask: true, done: true });
  updateNode(map, map.rootId, { isTask: true });
  const stats = getTaskStats(map);
  assert.equal(stats.tasks.length, 2);
  assert.equal(stats.open, 1);
  assert.equal(stats.done, 1);
});
