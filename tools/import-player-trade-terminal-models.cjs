// Import authored terminal bodies without baking runtime controls or the beacon rotor twice.
// Usage: node tools/import-player-trade-terminal-models.cjs <模型文件 directory> [terminal id]
const fs = require('node:fs');
const path = require('node:path');
const source = process.argv[2];
const selected = process.argv[3];
if (!source || !fs.statSync(source).isDirectory()) throw new Error('Expected the exported model directory');
const assets = path.resolve(__dirname, '../src/main/resources/assets/cargoverse');
const entries = [
  // Keep authored Y=-16..32: the BER adds one block at render time. Baking +16
  // into the vertices pushes the mast to Y=47 and invalidates the whole JSON model.
  { folder: '玩家货柜装载机', source: 'player_container_loader', id: 'player_container_loader', offset: [0, 0, 16], parts: ['complete'] },
  { folder: '玩家货物卸载机', source: 'player_container_unloader', id: 'player_cargo_unloader', parts: ['complete'] },
  { folder: '玩家贸易点终端', source: 'player_trade_point', id: 'player_trade_point', parts: ['complete', 'display'], authoredDisplay: true },
  { folder: '玩家仓库终端', source: 'player_warehouse_terminal', id: 'player_trade_inventory_terminal', texture: 'player_warehouse_terminal', parts: ['body'], authoredDisplay: true },
  { folder: '玩家仓库信息柜', source: 'player_warehouse_information_cabinet', id: 'player_warehouse_information_cabinet', parts: ['body', 'complete'] },
  { folder: '玩家贸易点航标塔', source: 'player_navigation_mark', fullSource: 'player_navigation_mark_display', id: 'player_trade_beacon', textureDirectory: 'player_trade_beacon', parts: ['body', 'rotor', 'complete'] }
];
function groupIndices(groups, name) {
  for (const group of groups || []) {
    if (typeof group !== 'object') continue;
    if (group.name === name) return group.children.flatMap(child => typeof child === 'number' ? [child] : groupIndices([child], child.name));
    const result = groupIndices(group.children, name);
    if (result.length) return result;
  }
  return [];
}
if (selected && !entries.some(entry => entry.id === selected)) throw new Error('Unknown terminal id: ' + selected);
for (const entry of entries.filter(entry => !selected || entry.id === selected)) {
  const folder = path.join(source, entry.folder);
  const sourceName = entry.fullSource || entry.source;
  const exports = fs.existsSync(path.join(folder, sourceName + '.json')) ? folder : path.join(folder, '二进制模型');
  const raw = JSON.parse(fs.readFileSync(path.join(exports, sourceName + '.json'), 'utf8'));
  const texture = entry.texture || entry.id;
  const texturePath = original => entry.textureDirectory ? entry.textureDirectory + '/' + original : texture;
  for (const original of new Set(Object.values(raw.textures))) {
    const target = path.join(assets, 'textures/block', texturePath(original) + '.png');
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.copyFileSync(path.join(folder, original + '.png'), target);
  }
  const rotor = new Set(groupIndices(raw.groups, 'signal_tower'));
  for (const part of entry.parts) {
    const target = path.join(assets, 'models/block', entry.id, part + '.json');
    const previous = JSON.parse(fs.readFileSync(target, 'utf8'));
    const partSource = part === 'display'
      ? JSON.parse(fs.readFileSync(path.join(exports, entry.source + '_display.json'), 'utf8')) : raw;
    const model = { ...partSource, render_type: 'minecraft:cutout' };
    delete model.format_version;
    delete model.groups;
    model.textures = Object.fromEntries(Object.entries(partSource.textures).map(([key, original]) => [key, 'cargoverse:block/' + texturePath(original)]));
    model.textures.particle = 'cargoverse:block/' + texturePath(Object.values(partSource.textures)[0]);
    model.elements = partSource.elements.filter((element, index) => {
      if (part === 'rotor') return rotor.has(index);
      if (part === 'body') return !rotor.has(index) && !/^(WorldUiButtonComponents|WorldUiSliderComponents)/.test(element.name || '');
      return true;
    }).map(element => {
      const result = structuredClone(element);
      if (entry.offset) {
        for (const key of ['from', 'to']) result[key] = result[key].map((value, i) => value + entry.offset[i]);
        if (result.rotation) result.rotation.origin = result.rotation.origin.map((value, i) => value + entry.offset[i]);
      }
      for (const key of ['from', 'to']) if (result[key].some(value => value < -16 || value > 32))
        throw new Error(entry.id + '/' + part + ': element ' + key + ' outside vanilla model bounds');
      return result;
    });
    // Existing hand/item framing is independent from the source's world-space origin.
    if (!entry.authoredDisplay && previous.display) model.display = previous.display;
    if (entry.authoredDisplay && model.display) delete model.display.on_shelf;
    fs.writeFileSync(target, JSON.stringify(model, null, 2) + '\n');
  }
  console.log('Imported ' + entry.id);
}
