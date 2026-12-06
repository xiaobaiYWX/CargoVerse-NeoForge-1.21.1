const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {STATIONS, loadEconomy} = require('./ground-station-design.cjs');
const workspace = path.resolve(__dirname, '../../..');
const data = path.join(workspace, 'CargoVerse-NeoForge-1.21.1/src/main/resources/data/cargoverse/trade_points');

test('republishing small stations preserves their per-good prices, quotas and return cargo', () => {
  for (const site of STATIONS) {
    const published = loadEconomy(workspace, site);
    for (const [key, folder] of [['definition', 'trade_points_definitions'], ['table', 'resource_tables']]) {
      const expected = JSON.parse(fs.readFileSync(path.join(data, folder, site.definition.slice(11) + '.json'), 'utf8'));
      assert.deepEqual(published[key], expected, `${site.code}: publishing docs must not restore retired economics`);
    }
    assert.deepEqual(Object.keys(published.definition.pricing), ['dynamic_price']);
    assert(published.table.acquisitions.every(rule => rule.daily_limit_enabled && rule.daily_limit_per_good > 0));
    assert(published.table.sales.length > 0, `${site.code}: local resources or return cargo`);
  }
});
