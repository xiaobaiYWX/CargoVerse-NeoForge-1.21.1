// Usage: node tools/import-enclosure-models.cjs <生物围场 directory>
const fs = require('node:fs');
const path = require('node:path');
const source = process.argv[2];
if (!source) throw new Error('Expected the enclosure source directory');
const exportsDirectory = path.join(source, '二进制模型');
const project = path.resolve(__dirname, '..');
const assets = path.join(project, 'src/main/resources/assets/cargoverse');
const read = name => JSON.parse(fs.readFileSync(path.join(exportsDirectory, name + '.json'), 'utf8').replace(/^\uFEFF/, ''));
const write = (name, model) => {
  const target = path.join(assets, 'models', name + '.json');
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.writeFileSync(target, JSON.stringify(model, null, 2) + '\n');
};
function model(raw, elements = raw.elements, display = false) {
  const result = structuredClone(raw);
  delete result.format_version;
  delete result.groups;
  if (!display) delete result.display;
  else if (result.display) delete result.display.on_shelf;
  result.render_type = 'minecraft:cutout';
  result.textures = Object.fromEntries(Object.entries(raw.textures).map(([key, texture]) => {
    const relative = 'block/enclosure/' + texture.toLowerCase();
    const target = path.join(assets, 'textures', relative + '.png');
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.copyFileSync(path.join(source, texture + '.png'), target);
    return [key, 'cargoverse:' + relative];
  }));
  result.elements = structuredClone(elements);
  return result;
}

const core = read('enclosure_core');
for (let index = 1; index <= 4; index++) {
  if (!core.elements.some(element => element.name === String(index)))
    throw new Error('Missing instrument base ' + index + '; check the surface anchors before importing');
}
const body = model(core);
const turnoverBox = body.elements.find(element => element.name === 'turnover_box');
if (!turnoverBox) throw new Error('Missing turnover_box in the enclosure body');
turnoverBox.to[2] = 29;
delete turnoverBox.faces.south;
body.textures.interior = 'minecraft:block/black_concrete';
body.elements.push({
  // The closing leaves overtravel into the housing before settling.
  from: [-10, 0.1, 26.4], to: [26, 32, 26.5],
  faces: {south: {uv: [0, 0, 16, 16], texture: '#interior'}},
});
write('block/enclosure_core/body', body);
const coreDisplay = read('enclosure_core_display');
const doorTexture = 'enclosure_core_door';
const doorKey = Object.keys(coreDisplay.textures).find(key => coreDisplay.textures[key] === doorTexture);
if (!doorKey) throw new Error('Missing door texture in the assembled enclosure model');
const doorElements = coreDisplay.elements.filter(element =>
  Object.values(element.faces).some(face => face.texture === '#' + doorKey));
for (const [side, isLeft] of [['left', true], ['right', false]]) {
  // Use the assembled coordinates directly: translating the standalone hinges puts them past Z=32.
  const leaf = doorElements.filter(element => (element.from[0] < 8) === isLeft);
  if (leaf.length === 0) throw new Error('Missing ' + side + ' door in the assembled enclosure model');
  for (const element of leaf) {
    if ([...element.from, ...element.to].some(value => value < -16 || value > 32))
      throw new Error('Door element exceeds Minecraft model bounds: ' + side);
  }
  write('block/enclosure_core/door_' + side,
    model({textures: {[doorKey]: doorTexture, particle: doorTexture}, elements: leaf}));
}
write('item/enclosure_core', model(coreDisplay, coreDisplay.elements, true));
const fence = read('enclosure_fence');
for (const name of ['core', 'north', 'east', 'south', 'west'])
  write('block/enclosure_fence/' + name, model(fence, fence.elements.filter(element => element.name === name)));
const display = read('enclosure_fence_display');
write('item/enclosure_fence', model(display, display.elements, true));
const markings = read('fence_markings');
for (const name of ['core', 'north', 'east', 'south', 'west']) {
  const part = model(markings, markings.elements.filter(element => name === 'core' ? !element.name : element.name === name));
  for (const element of part.elements) {
    element.from[1] += 18;
    element.to[1] += 18;
    if (element.rotation) element.rotation.origin[1] += 18;
  }
  write('block/enclosure_fence/markings_' + name, part);
}

// Bake thin strips for tilted elements once; runtime collision only selects a cached cell.
const solids = [];
for (const element of core.elements) {
  const from = [...element.from], to = [...element.to];
  if (from[1] === to[1]) from[1] -= 0.1;
  const rotation = element.rotation;
  if (!rotation || rotation.angle === 0) { solids.push([...from, ...to].map(value => value / 16)); continue; }
  if (rotation.axis !== 'x' || rotation.rescale) throw new Error('Unsupported collision rotation; review hull generation');
  const angle = rotation.angle * Math.PI / 180;
  const [ox, oy, oz] = rotation.origin;
  for (let z = from[2]; z < to[2]; z += 1) {
    const points = [];
    for (const x of [from[0], to[0]]) for (const y of [from[1], to[1]]) for (const depth of [z, Math.min(z + 1, to[2])])
      points.push([x, oy + (y - oy) * Math.cos(angle) - (depth - oz) * Math.sin(angle),
        oz + (y - oy) * Math.sin(angle) + (depth - oz) * Math.cos(angle)]);
    solids.push([0, 1, 2].map(axis => Math.min(...points.map(point => point[axis])) / 16)
      .concat([0, 1, 2].map(axis => Math.max(...points.map(point => point[axis])) / 16)));
  }
}
const shapePath = path.join(project, 'src/main/java/cn/or15/cargoverse/block/EnclosureCoreShapes.java');
const shape = fs.readFileSync(shapePath, 'utf8');
const rows = solids.map(box => '        {' + box.map(value => value.toFixed(8)).join(', ') + '}').join(',\n');
fs.writeFileSync(shapePath, shape.replace(/(private static final double\[\]\[\] SOLIDS = \{)[\s\S]*?(\n    \};)/, '$1\n' + rows + '$2'));
console.log('Imported enclosure body, doors, four bases, fence, boundary markings, item displays and collision hull.');
