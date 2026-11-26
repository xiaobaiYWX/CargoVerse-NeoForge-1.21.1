// Read-only verification; never regenerate definitions from retired design drafts.
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),crypto=require('node:crypto');
const {decode}=require('./structure-templates/trade-point-nbt.cjs');
const typedNbt=require('./structure-templates/typed-nbt.cjs');
const root=path.resolve(__dirname,'..'),data=path.join(root,'src/main/resources/data/cargoverse');
const catalog=require('./container-template-catalog.json').containers;
const walk=d=>fs.readdirSync(d,{withFileTypes:true}).flatMap(e=>e.isDirectory()?walk(path.join(d,e.name)):[path.join(d,e.name)]);
const read=f=>JSON.parse(fs.readFileSync(f,'utf8'));
const ids=new Set(),templates=new Set();let blocks=0;
for(const row of catalog){
 assert(!ids.has(row.id),row.id);ids.add(row.id);assert(!templates.has(row.template),row.template);templates.add(row.template);
 const def=read(path.join(data,'cargo_containers',row.id.slice(11)+'.json'));
 assert.equal(def.template,row.template);assert.equal(def.size_class,row.size);assert(!def.tags.includes('not_manufacturable'));
 const buffer=fs.readFileSync(path.join(data,'structure',row.template.slice(11)+'.nbt'));
 assert.equal(crypto.createHash('sha256').update(buffer).digest('hex'),row.sha256,row.template);
 const n=decode(buffer);assert.deepEqual(typedNbt.read(typedNbt.write(typedNbt.read(buffer))),typedNbt.read(buffer));
 assert.deepEqual(n.size,row.dimensions);assert.equal(n.entities.length,0);
 const positions=new Set(),slots=new Set(),counts={};
 for(const b of n.blocks){
  assert(b.pos.every((v,i)=>v>=0&&v<n.size[i]));assert(!positions.has(b.pos.join(',')));positions.add(b.pos.join(','));
  const s=n.palette[b.state];assert(s);counts[s.Name]=(counts[s.Name]||0)+1;
  if(s.Name==='cargoverse:affix_decal_marker')slots.add(s.Properties.slot);
  if(b.nbt){for(const key of ['Owner','aeroclaims:Placer','Items','CargoId','PhysicsId'])assert(!(key in b.nbt),row.id+' '+key);
   assert(!b.nbt.Speed&&!b.nbt.Running&&!b.nbt.AssignedMass,row.id);}
 }
 for(const key of ['cargo_mass_placeholder','cargo_type_decal_marker','cargo_docking_port'])assert(counts['cargoverse:'+key]>0,row.id+' '+key);
 assert.deepEqual([...slots].sort(),row.decal_slots,row.id);blocks+=n.blocks.length;
}
const definitions=walk(path.join(data,'cargo_containers')).filter(f=>f.endsWith('.json'));
const current=definitions.filter(f=>{const d=read(f);return !d.tags.includes('not_manufacturable')&&!d.tags.includes('starter');});
assert.deepEqual(new Set(current.map(f=>'cargoverse:'+path.relative(path.join(data,'cargo_containers'),f).replaceAll('\\','/').slice(0,-5))),ids);
assert.equal(catalog.length,65);assert.equal(definitions.length,90);
const reserved = require('./container-template-catalog.json').reserved_templates;
assert.equal(reserved.length, 40);
for (const row of reserved) {
 const relative = row.template.slice('cargoverse:'.length);
 assert(!templates.has(row.template), row.template);
 templates.add(row.template);
 const bytes = fs.readFileSync(path.join(data, 'structure', relative + '.nbt'));
 assert.equal(crypto.createHash('sha256').update(bytes).digest('hex'), row.sha256, row.template);
 const structure = decode(bytes);
 assert.deepEqual(structure.size, row.dimensions);
 assert.equal(structure.entities.length, 0);
 assert.equal(structure.blocks.some(block =>
  structure.palette[block.state].Name === 'cargoverse:cargo_mass_placeholder'), row.has_mass_marker);
}
const expectedSizes = ['s', 'm', 'l', 'x', 'xl'];
const series = new Map();
for (const template of templates) {
 const match = /^cargoverse:cargo\/([a-z]+)\/([a-z]+)_g2\/\1_\2_g2_(s|m|l|x|xl)$/.exec(template);
 assert(match, template);
 const key = match[1] + '/' + match[2];
 if (!series.has(key)) series.set(key, new Set());
 series.get(key).add(match[3]);
}
assert.equal(series.size, 21);
for (const sizes of series.values()) assert.deepEqual(sizes, new Set(expectedSizes));
const structureRoot = path.join(data, 'structure');
const packaged = walk(path.join(structureRoot, 'cargo')).filter(file => file.endsWith('.nbt'))
 .map(file => 'cargoverse:' + path.relative(structureRoot, file).split(path.sep).join('/').slice(0, -4));
assert.deepEqual(new Set(packaged), templates);
const starters = require('./container-template-catalog.json').starter_templates;
assert.equal(starters.length, 8);
for (const row of starters) {
 const def = read(path.join(data, 'cargo_containers', row.id.slice(11) + '.json'));
 assert(def.tags.includes('starter'));
 assert.deepEqual(def.abilities, {});
 assert.equal(def.size_class, 'S');
 assert.equal(def.capacity, 2048);
 assert.equal(def.dispatch_points, 0);
 assert.equal(def.template, row.template);
 assert(!templates.has(row.template));
 templates.add(row.template);
 const bytes = fs.readFileSync(path.join(structureRoot, row.template.slice(11) + '.nbt'));
 assert.equal(crypto.createHash('sha256').update(bytes).digest('hex'), row.sha256);
 const structure = decode(bytes);
 assert.deepEqual(structure.size, row.dimensions);
 assert.equal(structure.entities.length, 0);
 const seen = new Set(), markers = new Set();
 for (const block of structure.blocks) {
  assert(block.pos.every((v, i) => v >= 0 && v < structure.size[i]));
  assert(!seen.has(block.pos.join(','))); seen.add(block.pos.join(','));
  markers.add(structure.palette[block.state].Name);
  if (block.nbt) {
   for (const key of ['Owner', 'aeroclaims:Placer', 'Items', 'CargoId', 'PhysicsId']) assert(!(key in block.nbt));
   assert(!block.nbt.AssignedMass && !block.nbt.Speed && !block.nbt.Running);
  }
 }
 for (const marker of ['cargo_mass_placeholder', 'cargo_type_decal_marker', 'cargo_docking_port'])
  assert(markers.has('cargoverse:' + marker));
}
for (const file of definitions) {
 const definition = read(file);
 if (definition.tags.includes('missing_template')) {
  assert(definition.tags.includes('not_manufacturable') && !templates.has(definition.template), file);
 } else {
  assert(templates.has(definition.template), file);
 }
}
console.log(JSON.stringify({current:ids.size, reserved:reserved.length, templates:templates.size, blocks, verified:true}));
