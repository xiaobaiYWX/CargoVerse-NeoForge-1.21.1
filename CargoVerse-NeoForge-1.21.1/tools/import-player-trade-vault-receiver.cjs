// Import only the current export, never the retired designs in its subdirectories.
// Usage: node tools/import-player-trade-vault-receiver.cjs <export directory> [--display-only]
const fs = require('node:fs');
const path = require('node:path');
const source = process.argv[2];
if (!source || !fs.statSync(source).isDirectory()) throw new Error('Expected the receiver export directory');
const assets = path.resolve(__dirname, '../src/main/resources/assets/cargoverse');
const name = 'player_trade_vault_receiver';
const raw = JSON.parse(fs.readFileSync(path.join(source, 'cargo_transceiver.json'), 'utf8'));
const displayContexts = new Set(['thirdperson_righthand', 'thirdperson_lefthand',
    'firstperson_righthand', 'firstperson_lefthand', 'head', 'gui', 'ground', 'fixed']);
const display = Object.fromEntries(Object.entries(raw.display || {}).filter(([key]) => displayContexts.has(key)));
if (process.argv.includes('--display-only')) {
    const target = 'models/block/' + name + '_off.json';
    const model = JSON.parse(fs.readFileSync(path.join(assets, target), 'utf8'));
    model.display = display;
    write(target, model);
    console.log('Updated receiver display only; item and active model inherit the shared transforms.');
    process.exit(0);
}
if (!Array.isArray(raw.elements) || raw.elements.length === 0) throw new Error('Missing receiver geometry');
const textures = ['cargo_transceiver.png', 'cargo_transceiver_on.png'];
for (const file of textures) if (!fs.existsSync(path.join(source, file))) throw new Error('Missing texture ' + file);
const model = { ...raw, display, render_type: 'minecraft:cutout' };
// The export's local parent is not a project resource; geometry is self-contained.
delete model.parent;
delete model.format_version;
delete model.groups;
model.textures = Object.fromEntries(Object.keys(raw.textures).map(key => [key, 'cargoverse:block/' + name + '_off']));
const active = { parent: 'cargoverse:block/' + name + '_off',
    textures: Object.fromEntries(Object.keys(raw.textures).map(key => [key, 'cargoverse:block/' + name + '_on'])) };
function write(relative, data) {
    const target = path.join(assets, relative);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, JSON.stringify(data, null, 2) + '\n');
}
write('models/block/' + name + '_off.json', model);
write('models/block/' + name + '_on.json', active);
for (let i = 0; i < textures.length; i++) fs.copyFileSync(path.join(source, textures[i]),
    path.join(assets, 'textures/block/' + name + (i ? '_on' : '_off') + '.png'));
console.log('Imported receiver geometry and OFF/ON textures; existing six-facing blockstates and item parent retained.');
