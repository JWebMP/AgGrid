import test from 'node:test';
import assert from 'node:assert/strict';
import { open, ready, assertCleanLoad, closeBrowser } from './support.mjs';

test.after(closeBrowser);

/** What ag-grid-angular does with the inputs the component renders: createGrid(host, options + the bound inputs). */
const INIT = `window.apis = {};
window.make = (id, mutate) => {
  const c = structuredClone(window.gridConfigs[id]);
  const options = { ...c.options, columnDefs: c.columnDefs, defaultColDef: c.defaultColDef };
  if (c.rowData) options.rowData = c.rowData;
  if (c.rowSelection) options.rowSelection = c.rowSelection;
  if (c.rowIdField) options.getRowId = (p) => String(p.data[c.rowIdField]);
  if (mutate) mutate(options);
  return window.apis[id] = window.agGrid.createGrid(document.getElementById(id), options);
};
window.data = (id) => { const out = []; window.apis[id].forEachNode((n) => out.push(n.data?.name)); return out; };
window.names = (id) => [...document.querySelectorAll('#' + id + ' [role="row"][row-index]')].sort((a, b) => a.getAttribute('row-index') - b.getAttribute('row-index')).map((r) => r.querySelector('[col-id="name"]')?.textContent.trim());`;

async function loaded(options) {
  const f = await open('aggrid-grids', options);
  await ready(f, 'agGridReady');
  // AG Grid only reports invalid or deprecated options when its validation module is registered; the page configurator registers AllCommunityModule only
  await f.page.evaluate(async () => { const m = await import('ag-grid-community'); m.ModuleRegistry.registerModules([m.ValidationModule]); });
  await f.page.evaluate(INIT);
  return f;
}
const agMessages = (f) => f.consoleMessages.filter((m) => /AG Grid|ag-grid|error #\d+|warning #\d+/i.test(m) || /^(warning|error):/i.test(m));

test('the plugin boot block registers the community modules and every grid renders its rows without an AG Grid message', async () => {
  const f = await loaded();
  try {
    assertCleanLoad(f);
    const r = await f.page.evaluate(async () => {
      for (const id of ['people', 'empty', 'selectable', 'paged']) window.make(id);
      await new Promise((r) => setTimeout(r, 400));
      return { people: window.names('people'), peopleCount: window.apis.people.getDisplayedRowCount(), emptyCount: window.apis.empty.getDisplayedRowCount(),
        emptyOverlay: document.querySelector('#empty .ag-overlay')?.textContent.trim() ?? null,
        headers: [...document.querySelectorAll('#people .ag-header-cell-text')].map((h) => h.textContent.trim()),
        pagedRows: window.names('paged'), pagedPanel: document.querySelector('#paged .ag-paging-panel')?.textContent.replace(/\s+/g, ' ').trim() ?? null,
        pageSize: window.apis.paged.paginationGetPageSize(), selectionMode: window.apis.selectable.getGridOption('rowSelection') };
    });
    assert.deepEqual(r.people, ['Ann', 'Bob', 'Cy', 'Di']);
    assert.deepEqual(r.headers, ['Name', 'Age', 'City']);
    assert.equal(r.emptyCount, 0);
    // a grid declared without data has no [rowData] binding, so AG Grid shows its loading state until rows (even none) are supplied
    assert.match(r.emptyOverlay ?? '', /Loading/);
    const afterEmpty = await f.page.evaluate(async () => {
      window.apis.empty.setGridOption('rowData', []);
      await new Promise((r) => setTimeout(r, 300));
      return document.querySelector('#empty .ag-overlay')?.textContent.trim() ?? null;
    });
    assert.match(afterEmpty ?? '', /No Rows To Show/);
    assert.deepEqual(r.pagedRows, ['Ann', 'Bob'], 'paginationPageSize 2 shows two rows');
    assert.match(r.pagedPanel, /1 to 2 of 4.*of 2/);
    assert.equal(r.pageSize, 2);
    assert.deepEqual(agMessages(f), [], 'AG Grid validation must not report the options the plugin renders: ' + JSON.stringify(agMessages(f)));
    assert.deepEqual(f.pageErrors, []);
    assert.deepEqual(f.consoleErrors, []);
  } finally { await f.close(); }
});

test('row selection configured through the plugin selects rows and fires selectionChanged', async () => {
  const f = await loaded();
  try {
    await f.page.evaluate(async () => {
      const api = window.make('selectable');
      window.selected = [];
      api.addEventListener('selectionChanged', () => window.selected.push(api.getSelectedRows().map((r) => r.name)));
      await new Promise((r) => setTimeout(r, 300));
    });
    const overlay = await f.page.evaluate(() => document.querySelector('#selectable .ag-overlay')?.innerText.trim() || null);
    assert.equal(overlay, null, 'the grid shows an AG Grid message overlay: ' + JSON.stringify({ overlay, messages: agMessages(f) }));
    const row = (n) => f.page.locator('#selectable [role="row"][row-index="' + n + '"] [col-id="name"]');
    await row(0).click();
    await row(2).click({ modifiers: ['Control'] });
    await f.page.waitForFunction(() => window.selected.length >= 2, undefined, { timeout: 3000 });
    const r = await f.page.evaluate(() => ({ events: window.selected, now: window.apis.selectable.getSelectedRows().map((x) => x.name) }));
    assert.deepEqual(r.now.sort(), ['Ann', 'Cy'], 'ctrl-click extends a multiple selection');
    assert.ok(r.events.length >= 2);
    assert.deepEqual(agMessages(f), [], JSON.stringify(agMessages(f)));
    assert.deepEqual(f.pageErrors, []);
  } finally { await f.close(); }
});

test('updating rows after the first render, as the generated component does: setGridOption rowData, stable row ids, empty and null data', async () => {
  const f = await loaded();
  try {
    const r = await f.page.evaluate(async () => {
      const wait = () => new Promise((r) => setTimeout(r, 200));
      const api = window.make('people'); await wait();
      const out = {};
      const nodeOfBob = api.getRowNode('2');
      // the same ids with new values: rows are updated in place, not recreated
      api.setGridOption('rowData', [{ id: 2, name: 'Bobby', age: 26, city: 'Rome' }, { id: 5, name: 'Eve', age: 33, city: 'Kyiv' }]); await wait();
      out.updated = window.data('people');
      out.sameNode = api.getRowNode('2') === nodeOfBob;
      out.removedGone = api.getRowNode('1') === undefined;
      // the empty array the component sends when the server answers with nothing
      api.setGridOption('rowData', []); await wait();
      out.afterEmpty = { count: api.getDisplayedRowCount(), overlay: !!document.querySelector('#people .ag-overlay') };
      // rows that do not have the column fields, and a row without an id field value
      api.setGridOption('rowData', [{ id: 7 }, { id: 8, name: null, age: 'old' }, { id: 9, name: 'Zed' }]); await wait();
      out.malformed = window.data('people');
      return out;
    });
    assert.deepEqual(r.updated, ['Bobby', 'Eve']);
    assert.equal(r.sameNode, true, 'getRowId keeps the row node across updates');
    assert.equal(r.removedGone, true);
    assert.deepEqual(r.afterEmpty, { count: 0, overlay: true });
    assert.deepEqual(r.malformed, [undefined, null, 'Zed'], 'rows without the column fields are accepted');
    assert.deepEqual(agMessages(f), [], JSON.stringify(agMessages(f)));
    assert.deepEqual(f.pageErrors, []);
  } finally { await f.close(); }
});

test('destroying the grid removes it, later api use is reported by AG Grid and not an exception, and the host can be reused', async () => {
  const f = await loaded();
  try {
    const r = await f.page.evaluate(async () => {
      const wait = () => new Promise((r) => setTimeout(r, 200));
      const api = window.make('people'); await wait();
      const out = { before: document.querySelectorAll('#people .ag-root-wrapper').length };
      const destroyedEvents = [];
      api.addEventListener('gridPreDestroyed', () => destroyedEvents.push('pre'));
      api.destroy(); await wait();
      out.after = { wrappers: document.querySelectorAll('#people .ag-root-wrapper').length, children: document.getElementById('people').children.length, destroyed: api.isDestroyed(), pre: destroyedEvents };
      try { api.setGridOption('rowData', []); out.late = 'no throw'; } catch (e) { out.late = 'threw'; }
      window.make('people'); await wait();
      out.recreated = { wrappers: document.querySelectorAll('#people .ag-root-wrapper').length, names: window.names('people') };
      return out;
    });
    assert.equal(r.before, 1);
    assert.deepEqual(r.after, { wrappers: 0, children: 0, destroyed: true, pre: ['pre'] });
    assert.equal(r.late, 'no throw', 'api calls after destroy must not throw');
    assert.deepEqual(r.recreated, { wrappers: 1, names: ['Ann', 'Bob', 'Cy', 'Di'] });
    assert.deepEqual(f.pageErrors, []);
  } finally { await f.close(); }
});

test('malformed options and column definitions are reported by the AG Grid validation module the plugin registers', async () => {
  const f = await loaded();
  try {
    await f.page.evaluate(async () => {
      window.make('empty', (o) => { o.notAnAgGridOption = true; o.columnDefs = [{ field: 'name', filter: 'agDoesNotExist' }]; });
      await new Promise((r) => setTimeout(r, 400));
    });
    const messages = agMessages(f);
    assert.ok(messages.length > 0, 'AllCommunityModule includes the validation module: unknown options must be reported, which is what makes the clean runs above meaningful');
    assert.ok(messages.some((m) => /notAnAgGridOption/.test(m)), JSON.stringify(messages));
    assert.deepEqual(f.pageErrors, []);
  } finally { await f.close(); }
});

test('without the ag-grid-community module the plugin boot block fails loudly (regression guard)', async () => {
  const f = await open('aggrid-grids', {
    extraRoutes: { '/node_modules/ag-grid-community/dist/package/main.esm.mjs': (req, res) => { res.writeHead(404); res.end('gone'); return true; } },
  });
  try {
    await f.page.waitForTimeout(1500);
    assert.equal(await f.page.evaluate(() => window.agGridReady === true), false, 'the module must not run');
    assert.ok(f.failedRequests.length > 0 || f.pageErrors.length + f.consoleErrors.length > 0);
  } finally { await f.close(); }
});
