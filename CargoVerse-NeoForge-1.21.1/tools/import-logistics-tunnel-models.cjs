// Deterministic Blockbench resource import and valid-layout multipart assembly.
// Usage: node tools/import-logistics-tunnel-models.cjs <export directory> [--textures-only]
const fs = require('node:fs');
const path = require('node:path');
const source = process.argv[2];
if (!source || !fs.statSync(source).isDirectory()) throw new Error('Expected the exported tunnel model directory');
const assets = path.resolve(__dirname, '../src/main/resources/assets/cargoverse');
const prefix = 'player_trade_logistics_tunnel';
const texturePrefix = 'cargoverse:block/logistics_tunnel/';
function write(relative, data) {
  const target = path.join(assets, relative);
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.writeFileSync(target, JSON.stringify(data, null, 2) + '\n');
}
function textureFile(name, required = true) {
  const matches = [path.join(source, name + '.png'), path.join(source, '中断接口', name + '.png'), path.join(source, '斜通', name + '.png'), path.join(source, '斜向连接器', name + '.png')];
  const file = matches.find(file => fs.existsSync(file));
  if (!file && required) throw new Error('Missing texture ' + name);
  return file;
}
// Texture-only refresh must not regenerate model geometry or multipart layouts.
if (process.argv.includes('--textures-only')) {
  const directory = path.join(assets, 'textures/block/logistics_tunnel');
  const files = fs.readdirSync(directory).filter(file => file.endsWith('.png'));
  const copies = files.map(file => [textureFile(file.slice(0, -4)), path.join(directory, file)]);
  for (const [from, to] of copies) fs.copyFileSync(from, to);
  console.log('Refreshed ' + copies.length + ' referenced tunnel textures; models unchanged.');
  process.exit(0);
}
function importModel(folder, file, suffix, item = false) {
  const raw = JSON.parse(fs.readFileSync(path.join(source, folder, file + '.json'), 'utf8'));
  const model = { ...raw, render_type: 'minecraft:cutout' };
  delete model.format_version;
  delete model.groups;
  const textures = {};
  for (const [key, original] of Object.entries(raw.textures)) {
    // The joint JSON kept an older texture basename; its BB project and dedicated
    // 16x16 export both identify oblique_fixture, not the ramp's 64x64 atlas.
    const name = folder === '斜向连接器' ? 'logistics_tunnel_oblique_fixture' : original.replace(/_on$/, '');
    textures[key] = texturePrefix + name;
    const target = path.join(assets, 'textures/block/logistics_tunnel', name + '.png');
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.copyFileSync(textureFile(name), target);
  }
  model.textures = textures;
  const id = prefix + suffix;
  write('models/' + (item ? 'item/' : 'block/') + id + '.json', model);
  const activeTextures = {};
  if (!item) for (const [key, value] of Object.entries(textures)) {
    const name = value.slice(texturePrefix.length) + '_on';
    const activeFile = textureFile(name, false);
    if (!activeFile) continue;
    activeTextures[key] = texturePrefix + name;
    fs.copyFileSync(activeFile, path.join(assets, 'textures/block/logistics_tunnel', name + '.png'));
  }
  if (Object.keys(activeTextures).length) {
    write('models/block/' + id + '_on.json', { parent: 'cargoverse:block/' + id, textures: activeTextures });
  }
}
importModel('直通', 'logistics_tunnel_core', '_straight');
importModel('转角', 'logistics_tunnel_core_2', '_corner');
importModel('三通', 'logistics_tunnel_3', '_tee');
importModel('四通', 'logistics_tunnel_4', '_cross');
importModel('连接法兰', 'logistics_tunnel_interface', '_connector');
importModel('中断接口', 'logistics_tunnel_flange', '_cap');
importModel('物品栏模型', 'logistics_tunnel_item', '', true);
importModel('斜通', 'logistics_tunnel_oblique', '_ramp');
// Both endpoint joints use the same exported placement; only yaw follows the inclined arm.
importModel('斜向连接器', 'logistics_tunnel_oblique_over', '_joint');
const directions = ['north', 'east', 'south', 'west'];
const multipart = [];
function add(when, suffix, rotation, activeVariant = true) {
  for (const active of activeVariant ? [false, true] : [null]) {
    multipart.push({ when: { ...when, ...(active === null ? {} : { active: String(active) }) },
      apply: { model: 'cargoverse:block/' + prefix + suffix + (active ? '_on' : ''), ...(rotation ? { y: rotation } : {}) } });
  }
}
function core(mask, axis) {
  const ports = directions.filter((_, i) => mask & (1 << i));
  if (ports.length < 2 || mask === 5 || mask === 10)
    return ['_straight', (ports.length ? ['east', 'west'].includes(ports[0]) : axis === 'x') ? 90 : 0];
  if (ports.length === 4) return ['_cross', 0];
  if (ports.length === 3) return ['_tee', ({ 13: 0, 11: 90, 7: 180, 14: 270 })[mask]];
  return ['_corner', ({ 9: 0, 3: 90, 6: 180, 12: 270 })[mask]];
}
for (let mask = 0; mask < 16; mask++) {
  for (const axis of mask === 0 ? ['x', 'z'] : [null]) {
    const name = mask === 0 ? 'isolated_' + axis : mask === 15 ? 'cross' : directions.filter((_, i) => mask & (1 << i)).join('_');
    const when = { shape: name };
    const [suffix, rotation] = core(mask, axis);
    add(when, suffix, rotation);
    for (let i = 0; i < 4; i++) {
      if (mask & (1 << i)) add(when, '_connector', i * 90);
      else if (mask === 0 && (axis === 'z') === (i % 2 === 0) || mask === (1 << ((i + 2) % 4)))
        add(when, '_cap', (i * 90 + 180) % 360, false);
    }
  }
}
for (let i = 0; i < 4; i++) {
  const rotation = (i * 90 + 180) % 360; // ramp export rises south
  add({ shape: 'rising_' + directions[i] }, '_ramp', rotation);
  for (const kind of ['lower', 'upper']) {
    const grade = kind === 'lower' ? i : (i + 2) % 4;
    for (let planarMask = 0; planarMask < 16; planarMask++) {
      if (planarMask & (1 << grade)) continue;
      const when = { shape: kind + '_' + directions[i] + '_' + planarMask };
      const mask = planarMask | (1 << grade);
      const [suffix, rotation] = core(mask, null);
      add(when, suffix, rotation);
      for (let port = 0; port < 4; port++) {
        if (mask & (1 << port)) add(when, '_connector', port * 90);
        else if (mask === (1 << ((port + 2) % 4))) add(when, '_cap', (port * 90 + 180) % 360, false);
      }
      add(when, '_joint', grade * 90, false);
    }
  }
}
write('blockstates/' + prefix + '.json', { multipart });
console.log('Imported planar and inclined models; generated 85 valid layouts and ACTIVE variants.');
