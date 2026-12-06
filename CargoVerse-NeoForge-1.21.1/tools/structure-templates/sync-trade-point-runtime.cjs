// Publish reviewed whole-station templates, definitions and natural placement.
const fs = require('node:fs');
const path = require('node:path');
const zlib = require('node:zlib');
const crypto = require('node:crypto');
const assert = require('node:assert/strict');
const {loadDesign, structureSets, biomeTags} = require('./trade-point-worldgen.cjs');
const {STATIONS, loadEconomy} = require('./ground-station-design.cjs');
const {read, write} = require('./typed-nbt.cjs');

const RUNTIME_FIELDS = new Set([
  'InstanceId', 'TradePointId', 'TradePointDefinitionId', 'GeneratedTradePointId',
  'LoadingPointIds', 'UnloadingPointIds', 'SpawnPointId', 'ManuallyBoundTerminals',
  'TradePointInstance', 'PendingStructureInstance',
  'UiActivity', 'UiActivityDelta', 'UiCurrentDayTradeValue',
  'UiTradePointDisplayName', 'UiProsperityLevel', 'UiDailyTradeValue',
  'UiTicksPerDay', 'UiRevision',
]);
const BUILDER_EDITOR_FIELDS = new Set(['Owner', 'Job', 'Inputs']);

// Archived station exports still contain this retired block and its controller data.
function removeRetiredEquipment(compressed) {
  const retired = 'cargoverse:item_vending_machine';
  if (!zlib.gunzipSync(compressed).includes(retired)) return compressed;

  const root = read(compressed);
  const palette = root.value.palette.value;
  const stateIds = new Map();
  const retiredStates = new Set();
  palette.values = palette.values.filter((state, oldIndex) => {
    if (state.Name.value === retired) {
      retiredStates.add(oldIndex);
      return false;
    }
    stateIds.set(oldIndex, stateIds.size);
    return true;
  });
  const blocks = root.value.blocks.value;
  blocks.values = blocks.values.filter(block => !retiredStates.has(block.state.value));
  for (const block of blocks.values) {
    const index = stateIds.get(block.state.value);
    assert.notEqual(index, undefined, 'Invalid template palette index');
    block.state.value = index;
  }
  return write(root);
}

// Remove retired equipment, then strip instance bindings and obsolete display tags.
// Keep the remaining block states, geometry and locator settings from the export.
function releaseTemplate(compressed, runtimeFields = RUNTIME_FIELDS) {
  const raw = zlib.gunzipSync(removeRetiredEquipment(compressed));
  let offset = 0;
  const removals = [];
  const byte = () => raw.readUInt8(offset++);
  const integer = () => { const n = raw.readInt32BE(offset); offset += 4; return n; };
  const string = () => {
    const n = raw.readUInt16BE(offset); offset += 2;
    const s = raw.toString('utf8', offset, offset + n); offset += n; return s;
  };
  function value(type, context) {
    switch (type) {
      case 1: offset += 1; break;
      case 2: offset += 2; break;
      case 3: case 5: offset += 4; break;
      case 4: case 6: offset += 8; break;
      case 7: case 11: case 12: {
        const n = integer(); assert(n >= 0);
        offset += n * ({7: 1, 11: 4, 12: 8}[type]); break;
      }
      case 8: return string();
      case 9: {
        const childType = byte(), n = integer(); assert(n >= 0);
        for (let i = 0; i < n; i++) value(childType, [...context, i]);
        break;
      }
      case 10: {
        const entries = [];
        while (true) {
          const start = offset, childType = byte(); if (childType === 0) break;
          const name = string(), content = value(childType, [...context, name]);
          entries.push({name, content, start, end: offset});
        }
        const blockEntityId = entries.find(e => e.name === 'id')?.content;
        if (context.length === 3 && context[0] === 'blocks' && context[2] === 'nbt'
            && typeof blockEntityId === 'string' && blockEntityId.startsWith('cargoverse:')) {
          removals.push(...entries.filter(e => runtimeFields.has(e.name)));
          if (runtimeFields === RUNTIME_FIELDS) {
            if (blockEntityId === 'cargoverse:cargo_builder') {
              removals.push(...entries.filter(e => BUILDER_EDITOR_FIELDS.has(e.name)));
            }
            const persistentData = entries.find(e => e.name === 'NeoForgeData')?.content;
            if (Array.isArray(persistentData)) {
              removals.push(...persistentData.filter(e => e.name === 'CargoVerseTradeBindingInitialized'));
            }
          }
        }
        return entries;
      }
      default: throw Error('Unsupported NBT tag ' + type);
    }
    assert(offset <= raw.length, 'Truncated NBT');
  }
  assert.equal(byte(), 10); string(); value(10, []); assert.equal(offset, raw.length);
  removals.sort((a, b) => a.start - b.start);
  const pieces = []; let previous = 0;
  for (const entry of removals) {
    assert(entry.start >= previous);
    pieces.push(raw.subarray(previous, entry.start)); previous = entry.end;
  }
  pieces.push(raw.subarray(previous));
  return {buffer: zlib.gzipSync(Buffer.concat(pieces), {level: 9}), removed: removals.length};
}

function queueWorldgen(json, published) {
  const sets = structureSets(published), tags = biomeTags(published);
  for (const site of published) json('worldgen/structure/' + site.structure.substring(11) + '.json', site.worldgen.structure);
  for (const [id, value] of Object.entries(sets)) json('worldgen/structure_set/trade_points/' + id + '.json', value);
  for (const [id, value] of Object.entries(tags)) json('tags/worldgen/biome/trade_sites/' + id + '.json', value);
  return {sets, tags};
}

function writePending(pending) {
  let changed = 0;
  for (const {file, buffer} of pending) {
    if (fs.existsSync(file) && fs.readFileSync(file).equals(buffer)) continue;
    fs.mkdirSync(path.dirname(file), {recursive: true}); fs.writeFileSync(file, buffer); changed++;
  }
  return changed;
}

function retireWorldgen(data) {
  // Remove only superseded built-in resources; custom sets and tags survive.
  let retired = 0;
  for (const relative of [
    'worldgen/structure_set/trade_points/land_settlements.json',
    'worldgen/structure_set/trade_points/remnant_outposts.json',
    'worldgen/structure_set/trade_points/end_frontier.json',
    'tags/worldgen/biome/trade_sites/overworld_land.json',
    'tags/worldgen/biome/trade_sites/overworld_airspace.json',
    'tags/worldgen/biome/trade_sites/end_outer_islands.json',
  ]) {
    const file = path.resolve(data, relative);
    assert(file.startsWith(path.resolve(data) + path.sep));
    if (fs.existsSync(file)) { fs.unlinkSync(file); retired++; }
  }
  return retired;
}

function main() {
  const project = path.resolve(__dirname, '../..'), workspace = path.dirname(project);
  const args = process.argv.slice(2);
  assert(args.filter(a => !a.startsWith('--')).length <= 1 && args.every(a => !a.startsWith('--') || a === '--worldgen-only'),
    'Usage: sync-trade-point-runtime.cjs [asset-root] [--worldgen-only]');
  const worldgenOnly = args.includes('--worldgen-only');
  const assetRoot = path.resolve(args.find(a => !a.startsWith('--')) || path.join(workspace, 'CargoVerse-Assets/structures/tradepoints'));
  const manifest = JSON.parse(fs.readFileSync(path.join(assetRoot, 'manifest.json'), 'utf8'));
  assert(manifest.structures.length > 0);
  assert.equal(manifest.equipment_audit.passed_sites, manifest.structures.length);
  const data = path.join(project, 'src/main/resources/data/cargoverse');
  const pending = [], published = [];
  const json = (relative, value) => pending.push({file: path.join(data, relative), buffer: Buffer.from(JSON.stringify(value, null, 2) + '\n')});
  if (worldgenOnly) {
    for (const site of manifest.structures) published.push({code: site.code,
      structure: 'cargoverse:trade_point/' + site.definition.substring(11), worldgen: loadDesign(workspace, site)});
    // Validate the complete design before any writes; no template or economy import.
    const {sets, tags} = queueWorldgen(json, published);
    const changed = writePending(pending), retired = retireWorldgen(data);
    for (const site of manifest.structures) {
      const result = published.find(p => p.code === site.code);
      site.runtime_publication = {...site.runtime_publication,
        structure_set: 'cargoverse:trade_points/' + result.worldgen.set, worldgen: result.worldgen.structure};
    }
    manifest.runtime_publication = {...manifest.runtime_publication,
      structure_sets: Object.keys(sets).length, biome_tags: Object.keys(tags).length};
    const manifestBuffer = Buffer.from(JSON.stringify(manifest, null, 2) + '\n');
    writePending([{file: path.join(assetRoot, 'manifest.json'), buffer: manifestBuffer}]);
    fs.mkdirSync(path.join(project, 'build'), {recursive: true});
    fs.writeFileSync(path.join(project, 'build/trade-point-worldgen-publication.json'), JSON.stringify(published, null, 2) + '\n');
    console.log(JSON.stringify({mode: 'worldgen-only', stations: published.length, changedFiles: changed,
      retiredFiles: retired, naturalStructureSets: Object.keys(sets).length, biomeTags: Object.keys(tags).length}));
    return;
  }
  for (const site of manifest.structures) {
    assert(site.equipment_audit.pass, site.code);
    const definitionPath = site.definition.replace(/^cargoverse:/, '');
    assert(/^(factory|market|resource)\/(ground_station|sky_station)\/[a-z_]+$/.test(definitionPath));
    const source = fs.readFileSync(path.join(assetRoot, site.file));
    assert.equal(crypto.createHash('sha256').update(source).digest('hex'), site.sha256);
    const released = releaseTemplate(source);
    const templatePath = site.template.replace(/^cargoverse:/, '');
    assert(/^trade_points\/(factory|market|resource)\/(ground_station|sky_station)\/[a-z_]+$/.test(templatePath));
    pending.push({file: path.join(data, 'structure', templatePath + '.nbt'), buffer: released.buffer});

    const structureId = 'cargoverse:trade_point/' + definitionPath;
    const poolId = structureId + '/start';
    const worldgen = loadDesign(workspace, site);
    json('worldgen/template_pool/trade_point/' + definitionPath + '/start.json', {
      fallback: 'minecraft:empty', elements: [{weight: 1, element: {
        element_type: 'minecraft:single_pool_element', location: site.template,
        processors: 'minecraft:empty', projection: 'rigid',
      }}],
    });
    json('trade_point_structure_bindings/' + definitionPath + '.json', {
      schema_version: 1, structure: structureId,
      trade_point_definitions: [{weight: 1, definition: site.definition}],
    });

    let recipeCount = 0;
    if (definitionPath.includes('/ground_station/')) {
      const design = STATIONS.find(s => s.definition === site.definition);
      assert(design, 'Unknown ground station: ' + site.definition);
      const {definition, table} = loadEconomy(workspace, design);
      json('trade_points/trade_points_definitions/' + definitionPath + '.json', definition);
      json('trade_points/resource_tables/' + definitionPath + '.json', table);
    } else {
      const design = path.join(path.dirname(path.dirname(path.join(workspace, site.design))), '定义设计/01_货柜制造台定义.md');
      const blocks = [...fs.readFileSync(design, 'utf8').matchAll(/```json\s*([\s\S]*?)\s*```/g)].map(m => JSON.parse(m[1]));
      const recipe = blocks.find(b => b.recipes), binding = blocks.find(b => b.cargo_manufacturing_platform);
      assert(recipe?.recipes.length && binding, 'Missing formal design: ' + site.code);
      assert.equal(recipe.schema_version, 2);
      assert.deepEqual(binding.cargo_manufacturing_platform.definitions_pool, [{weight: 1, definition: site.definition}]);
      json('trade_points/trade_points_subfunctions/cargo_manufacturing_platform_definitions/' + definitionPath + '.json', recipe);
      const definitionFile = 'trade_points/trade_points_definitions/' + definitionPath + '.json';
      const definition = JSON.parse(fs.readFileSync(path.join(data, definitionFile), 'utf8'));
      definition.modules.cargo_manufacturing_platform = binding.cargo_manufacturing_platform;
      json(definitionFile, definition);
      recipeCount = recipe.recipes.length;
    }
    published.push({code: site.code, definition: site.definition, structure: structureId, pool: poolId,
      template: site.template, source_sha256: site.sha256,
      runtime_sha256: crypto.createHash('sha256').update(released.buffer).digest('hex'),
      cleared_binding_fields: released.removed, recipes: recipeCount, worldgen});
  }
  assert.equal(published.reduce((n, s) => n + s.recipes, 0), 93);
  const {sets, tags} = queueWorldgen(json, published);
  // All inputs are checked before updating any runtime file.
  const changed = writePending(pending), retired = retireWorldgen(data);
  fs.mkdirSync(path.join(project, 'build'), {recursive: true});
  fs.writeFileSync(path.join(project, 'build/trade-point-runtime-publication.json'), JSON.stringify(published, null, 2) + '\n');
  for (const site of manifest.structures) {
    const result = published.find(p => p.code === site.code);
    site.runtime_publication = {...site.runtime_publication, structure: result.structure, start_pool: result.pool,
      template: result.template, manufacturing_recipes: result.recipes, sha256: result.runtime_sha256,
      instance_fields_cleared: true, command_binding_configured: true, natural_generation_enabled: true,
      ingame_verified: site.runtime_publication?.ingame_verified === true,
      structure_set: 'cargoverse:trade_points/' + result.worldgen.set, worldgen: result.worldgen.structure};
  }
  manifest.runtime_publication = {...manifest.runtime_publication, stations: published.length,
    structure_bindings: published.length, structure_sets: Object.keys(sets).length, biome_tags: Object.keys(tags).length};
  fs.writeFileSync(path.join(assetRoot, 'manifest.json'), JSON.stringify(manifest, null, 2) + '\n');
  console.log(JSON.stringify({stations: published.length, manufacturingRecipes: published.reduce((n, s) => n + s.recipes, 0), changedFiles: changed,
    retiredFiles: retired, naturalStructureSets: Object.keys(sets).length, biomeTags: Object.keys(tags).length}));
}
if (require.main === module) main();
module.exports = {releaseTemplate, removeRetiredEquipment};
