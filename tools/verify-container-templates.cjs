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
 for(const key of ['cargo_mass_placeholder','cargo_type_decal_marker'])assert(counts['cargoverse:'+key]>0,row.id+' '+key);
 assert.deepEqual([...slots].sort(),['0','1','2','3','4']);blocks+=n.blocks.length;
}
const definitions=walk(path.join(data,'cargo_containers')).filter(f=>f.endsWith('.json'));
const current=definitions.filter(f=>{const d=read(f);return d.allowed_cargo_classes[0]==='solid'&&!d.tags.includes('not_manufacturable')&&!d.tags.includes('starter');});
assert.deepEqual(new Set(current.map(f=>'cargoverse:'+path.relative(path.join(data,'cargo_containers'),f).replaceAll('\\','/').slice(0,-5))),ids);
assert.equal(catalog.length,45);assert.equal(definitions.length,90);
console.log(JSON.stringify({current:ids.size,definitions:definitions.length,templates:templates.size,blocks,verified:true}));
