// Usage: node tools/import-bio-packer-model.cjs <生物围栏 export directory> <玩家装卸区标记杆 export directory>
const fs = require('node:fs');
const path = require('node:path');
const [source, markers] = process.argv.slice(2);
if (!source || !markers) throw new Error('Expected packer and marker export directories');
const assets = path.resolve(__dirname, '../src/main/resources/assets/cargoverse');
const raw = JSON.parse(fs.readFileSync(path.join(source, 'bio_fence.json'), 'utf8').replace(/^\uFEFF/, ''));
const groups = [];
function visit(nodes) { for (const node of nodes || []) if (typeof node === 'object') { groups.push(node); visit(node.children); } }
visit(raw.groups);
const moving = new Set(groups.filter(g => ['rotating_parts_core', 'telescopic_parts2'].includes(g.name)).flatMap(g => g.children));
if (moving.size !== 9 || [...moving].some(i => !Number.isInteger(i) || !raw.elements[i])) throw new Error('Unrecognized rotor layout; update the shared marker placement before importing');
const model = { render_type: 'minecraft:cutout', textures: Object.fromEntries(Object.keys(raw.textures).map(k => [k, 'cargoverse:block/player_bio_packer'])), elements: raw.elements };
const contexts = new Set(['thirdperson_righthand', 'thirdperson_lefthand', 'firstperson_righthand', 'firstperson_lefthand', 'head', 'gui', 'ground', 'fixed']);
model.display = Object.fromEntries(Object.entries(raw.display || {}).filter(([key]) => contexts.has(key)));
function write(relative, data) {
    const target = path.join(assets, relative);
    fs.mkdirSync(path.dirname(target), {recursive:true});
    fs.writeFileSync(target, JSON.stringify(data, null, 2) + '\n');
}
write('models/block/player_bio_packer/item.json', model);
delete model.display;
model.elements = raw.elements.filter((e, i) => !moving.has(i));
write('models/block/player_bio_packer/body.json', model);
fs.copyFileSync(path.join(source, 'bio_fence.png'), path.join(assets, 'textures/block/player_bio_packer.png'));
fs.copyFileSync(path.join(markers, 'marker_mob.png'), path.join(assets, 'textures/block/player_biological_area_marker.png'));
console.log('Imported creature packer body/item and yellow marker texture; runtime rotor uses the shared mechanism.');
