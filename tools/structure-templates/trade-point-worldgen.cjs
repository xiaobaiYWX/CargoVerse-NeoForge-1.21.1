// Read station-specific placement, biomes and weights from each station's
// 生成规则/00_生成规则.md. Ground import defaults are retained below.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');

const SETS = {
  sky_platforms: {spacing: 80, separation: 56, frequency: 0.75, salt: 15487102},
  ground_stations: {spacing: 56, separation: 32, frequency: 0.75, salt: 15487105},
};
const BIOMES = {
  ground_open: ['plains', 'sunflower_plains', 'savanna'],
  ground_woodland: ['forest', 'birch_forest', 'taiga'],
  ground_riverside: ['plains', 'sunflower_plains', 'river'],
};
function loadDesign(workspace, site) {
  const file = path.join(path.dirname(path.dirname(path.join(workspace, site.design))), '生成规则/00_生成规则.md');
  const rows = Object.fromEntries(fs.readFileSync(file, 'utf8').split(/\r?\n/)
    .filter(l => l.startsWith('|')).map(l => l.split('|').slice(1, -1).map(c => c.trim().replaceAll('`', ''))));
  const set = rows.structure_set.replace('cargoverse:trade_points/', '');
  const biome = rows['群系标签'].replace('#cargoverse:trade_sites/', '');
  const height = rows['起始高度'];
  const floating = height.startsWith('uniform');
  const numbers = height.match(/absolute=(-?\d+)(?:\.\.(-?\d+))?/);
  assert(numbers && SETS[set], 'Invalid generation design: ' + site.code);
  const biomes = (rows['候选群系'] || '').split(/[、,\s]+/).filter(Boolean)
    .map(id => id.includes(':') ? id : 'minecraft:' + id);
  assert(biomes.length > 0 && new Set(biomes).size === biomes.length, 'Missing or duplicate biomes: ' + site.code);
  assert(biomes.every(id => /^minecraft:[a-z_]+$/.test(id)), 'Invalid vanilla biome ID: ' + site.code);
  const weight = Number((rows['集内权重'] || rows['集内权重／首抽占比']).split('/')[0].trim());
  assert(Number.isInteger(weight) && weight > 0);
  const placement = Object.fromEntries(Object.entries(SETS[set])
    .map(([key, fallback]) => [key, rows[key] === undefined ? fallback : Number(rows[key])]));
  for (const key of ['spacing', 'separation', 'salt']) assert(Number.isInteger(placement[key]), site.code + ': ' + key);
  assert(placement.spacing > placement.separation && placement.separation >= 0, 'Invalid spacing: ' + site.code);
  assert(placement.frequency >= 0 && placement.frequency <= 1, 'Invalid frequency: ' + site.code);
  assert.equal(floating, site.definition.includes('/sky_station/'), site.code);
  let startHeight;
  if (floating) {
    assert(numbers[2] !== undefined && +numbers[1] <= +numbers[2], 'Invalid floating height range: ' + site.code);
    assert.equal(rows.terrain_adaptation, 'none', site.code);
    assert(rows['目标区域／形态'].includes('悬空'), site.code);
    assert.equal(set, 'sky_platforms', site.code);
    assert.equal(biome, 'sky/' + site.definition.split('/').at(-1), site.code);
    for (const key of Object.keys(SETS[set])) assert(rows[key] !== undefined, 'Missing shared placement field: ' + site.code + ': ' + key);
    startHeight = {type: 'minecraft:uniform', min_inclusive: {absolute: +numbers[1]}, max_inclusive: {absolute: +numbers[2]}};
  } else {
    assert.equal(set, 'ground_stations', site.code);
    assert(biome.startsWith('ground_'), site.code);
    assert.equal(rows['地表投影'], 'WORLD_SURFACE_WG', site.code);
    assert(['none', 'bury', 'beard_thin', 'beard_box'].includes(rows.terrain_adaptation), site.code);
    startHeight = {absolute: +numbers[1]};
  }
  // Eight extra blocks beyond the whole-template half extent. When enabled,
  // terrain adaptation needs another 12 blocks within vanilla's total range limit.
  const radius = Math.max(32, Math.ceil(Math.max(site.size[0], site.size[2]) / 2) + 8);
  assert(radius + (rows.terrain_adaptation === 'none' ? 0 : 12) <= 128, 'Template exceeds vanilla jigsaw range: ' + site.code);
  if (floating) assert(+numbers[1] - 1 >= -64 && +numbers[2] - 1 + site.size[1] <= 320, 'Template exceeds Overworld height: ' + site.code);
  const definitionPath = site.definition.replace('cargoverse:', '');
  const structure = {
    type: 'minecraft:jigsaw', biomes: '#cargoverse:trade_sites/' + biome,
    step: 'surface_structures', spawn_overrides: {}, terrain_adaptation: rows.terrain_adaptation,
    start_pool: 'cargoverse:trade_point/' + definitionPath + '/start', size: 1,
    start_height: startHeight,
    max_distance_from_center: radius, use_expansion_hack: false,
  };
  if (!floating) structure.project_start_to_heightmap = rows['地表投影'];
  return {set, weight, biome, biomes, placement, floating, structure};
}
function structureSets(sites) {
  return Object.fromEntries(Object.keys(SETS).flatMap(id => {
    const members = sites.filter(s => s.worldgen.set === id);
    if (!members.length) return [];
    const placement = members[0].worldgen.placement;
    for (const site of members) assert.deepEqual(site.worldgen.placement, placement,
      'Shared structure-set placement differs: ' + id + ': ' + site.code);
    return [[id, {
      structures: members.map(s => ({structure: s.structure, weight: s.worldgen.weight})),
      placement: {type: 'minecraft:random_spread', spread_type: 'linear', frequency_reduction_method: 'default', ...placement},
    }]];
  }));
}
function biomeTags(sites) {
  const tags = {};
  for (const {code, worldgen} of sites) {
    const values = worldgen.biomes;
    if (tags[worldgen.biome]) assert.deepEqual(new Set(tags[worldgen.biome].values), new Set(values),
      'Shared biome tag differs: ' + worldgen.biome + ': ' + code);
    else tags[worldgen.biome] = {replace: false, values};
  }
  return tags;
}
module.exports = {SETS, BIOMES, loadDesign, structureSets, biomeTags};
