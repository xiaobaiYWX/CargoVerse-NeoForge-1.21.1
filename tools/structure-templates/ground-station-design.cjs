// Shipped small stations. Economy comes from the formal Markdown tables.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');

const STATIONS = [
  ['G01', 'resource', '浅层矿务前哨', 'shallow_mining_outpost', 4, 'ground_open'],
  ['G02', 'resource', '林缘采运站', 'woodland_logging_station', 4, 'ground_woodland'],
  ['G03', 'resource', '独立农圃', 'independent_farmstead', 4, 'ground_open'],
  ['G04', 'resource', '河岸渔站', 'river_fishing_station', 3, 'ground_riverside'],
  ['G05', 'resource', '地层采样站', 'stratigraphic_sampling_station', 2, 'ground_open'],
  ['G06', 'resource', '遗迹清理营', 'ruin_clearance_camp', 1, 'ground_open'],
  ['G07', 'market', '野地居民点', 'wilderness_settlement', 5, 'ground_open'],
  ['G08', 'market', '航路巡防哨站', 'route_watchpost', 3, 'ground_open'],
  ['G09', 'market', '路畔货运驿站', 'roadside_freight_inn', 5, 'ground_roadside_freight_inn'],
  ['G10', 'factory', '乡野机修所', 'rural_repair_shop', 4, 'ground_rural_repair_shop'],
  ['G11', 'factory', '泉源净水所', 'spring_water_station', 4, 'ground_spring_water_station'],
  ['G12', 'factory', '林间制材所', 'woodland_processing_yard', 4, 'ground_woodland_processing_yard'],
  ['G13', 'market', '野外救护所', 'field_aid_station', 3, 'ground_field_aid_station'],
  ['G14', 'market', '气象观测哨', 'weather_observation_post', 2, 'ground_weather_observation_post'],
  ['G15', 'market', '旧件回收铺', 'salvage_parts_shop', 3, 'ground_salvage_parts_shop'],
  ['G16', 'market', '边路施工营', 'wayside_construction_camp', 3, 'ground_wayside_construction_camp'],
].map(([code, category, name, key, weight, biome]) => ({code, category, name, key, weight, biome,
  definition: `cargoverse:${category}/ground_station/${key}`}));
const DOCS = 'CargoVerse-Docs/docs/10数据包定义与模板';
function stationDirectory(workspace, site) {
  return path.join(workspace, DOCS, '07_贸易点', site.category, site.name);
}
function tableRows(text) {
  return text.split(/\r?\n/).filter(l => l.startsWith('|')).map(l =>
    l.split('|').slice(1, -1).map(c => c.trim().replaceAll('`', '')));
}
function loadEconomy(workspace, site) {
  const file = path.join(stationDirectory(workspace, site), '定义设计/00_贸易点定义.md');
  const rows = Object.fromEntries(tableRows(fs.readFileSync(file, 'utf8')));
  const first = key => { assert(rows[key], `${site.code}: Missing ${key}`); return rows[key].split(/[；，]/)[0]; };
  const number = key => { const n = Number.parseFloat(first(key)); assert(Number.isFinite(n), key); return n; };
  assert.equal(first('资源 ID'), site.definition);
  assert(first('modules').startsWith('{}'), 'Small stations must not gain extra services');
  const definition = {
    schema_version: number('schema_version'), manufacturer: first('manufacturer'), display_name: first('display_name'),
    node_role: first('node_role'), ticks_per_day: number('ticks_per_day'), tech_level: number('tech_level'),
    prosperity: {initial_level: number('prosperity.initial_level'), upgrade_experience: JSON.parse(first('prosperity.upgrade_experience'))},
    activity: {initial_activity: number('activity.initial_activity'), expected_daily_trade_value: number('activity.expected_daily_trade_value'),
      max_daily_load: number('activity.max_daily_load'), input_trade_weight: 1, output_trade_weight: 1, response_rate: number('activity.response_rate')},
    pricing: {dynamic_price: {enabled: false, min_modifier: 0.7, max_modifier: 1.3, trade_step: 0.03, daily_recovery_step: 0.05}},
    resource_table: site.definition, modules: {},
  };
  assert.equal(first('activity.input_trade_weight / output_trade_weight'), '1 / 1');
  assert.equal(first('pricing.dynamic_price.enabled'), 'false');
  const tableFile = path.join(workspace, DOCS, '06_资源表', site.definition.substring(11) + '.md');
  const source = fs.readFileSync(tableFile, 'utf8');
  const table = {schema_version: 1, sales: [], acquisitions: []};
  let section, columns;
  for (const line of source.split(/\r?\n/)) {
    if (line.startsWith('## ')) {
      section = line.includes('sales') ? 'sales' : line.includes('acquisitions') ? 'acquisitions' : null;
      columns = null;
    }
    if (section && /^\|\s*规则 ID\s*\|/.test(line)) columns = tableRows(line)[0];
    if (!section || !/^\|\s*`[a-z_]+`\s*\|/.test(line)) continue;
    const cells = tableRows(line)[0];
    assert(columns && cells.length === columns.length, `${site.code}: Invalid resource table columns`);
    const priceIndex = columns.indexOf('价格倍率');
    assert(priceIndex >= 0 && cells[priceIndex] !== '', `${site.code}: Missing per-good price multiplier`);
    const price = Number(cells[priceIndex]);
    assert(Number.isFinite(price) && price >= 0 && price <= 1000, `${site.code}: Invalid price multiplier`);
    const rule = {id: cells[0], selector: {match_mode: 'all', tags: [cells[2]]}};
    assert(cells[2].startsWith('ingredient.'), site.code);
    if (section === 'sales') {
      const [initial, capacity, daily] = cells.slice(3).map(Number);
      assert([initial, capacity, daily].every(n => Number.isInteger(n) && n >= 0));
      assert(initial <= capacity && capacity > 0);
      Object.assign(rule, {create_inventory: true, initial_amount: initial, capacity_per_good: capacity, daily_restock_per_good: daily});
    } else if (columns.includes('每日限额开关')) {
      const enabledIndex = columns.indexOf('每日限额开关');
      const limitIndex = columns.indexOf('每种货物每日上限（t）');
      assert(limitIndex >= 0, `${site.code}: Missing daily limit quantity column`);
      assert(['true', 'false'].includes(cells[enabledIndex]), `${site.code}: Invalid daily limit switch`);
      if (cells[enabledIndex] === 'true') {
        const limit = Number(cells[limitIndex]);
        assert(Number.isSafeInteger(limit) && limit > 0 && limit <= 2147483647, `${site.code}: Invalid daily limit`);
        Object.assign(rule, {daily_limit_enabled: true, daily_limit_per_good: limit});
      } else {
        assert(['', '—', '不限'].includes(cells[limitIndex]), `${site.code}: Disabled daily limit must not contain a quantity`);
      }
    }
    rule.price_multiplier = price;
    table[section].push(rule);
  }
  assert(table.acquisitions.length > 0, site.code);
  return {definition, table};
}
module.exports = {STATIONS, DOCS, stationDirectory, loadEconomy};
