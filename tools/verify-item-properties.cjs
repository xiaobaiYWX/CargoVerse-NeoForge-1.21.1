// Read-only validation. Per-item JSON is the authority; never overwrite a hand-tuned property from a group or Markdown table.
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const project=path.resolve(__dirname,'..'),data=path.join(project,'src/main/resources/data');
const walk=root=>fs.readdirSync(root,{withFileTypes:true}).flatMap(e=>e.isDirectory()?walk(path.join(root,e.name)):[path.join(root,e.name)]);
const rows=[],ids=new Set(),forms=new Set(['solid','liquid','gas','living']),fields=new Set(['schema_version','form','unit_mass','decal','admission_policy','transport_requirements']);
const read=f=>JSON.parse(fs.readFileSync(f,'utf8'));
for(const ns of fs.readdirSync(data)){const root=path.join(data,ns,'cargoverse_item_properties');if(!fs.existsSync(root))continue;
 for(const file of walk(root).filter(f=>f.endsWith('.json'))){const relative=path.relative(root,file).replaceAll('\\','/').slice(0,-5),split=relative.indexOf('/'),form=relative.slice(0,split),id=ns+':'+relative.slice(split+1),v=read(file);
  assert(split>0&&forms.has(form),file);assert.equal(v.form,form,file);assert.equal(v.schema_version,1,file);assert(!ids.has(id)&&id!=='minecraft:air',id);ids.add(id);
  assert.deepEqual(new Set(Object.keys(v)),fields,id);assert(Number.isFinite(v.unit_mass)&&v.unit_mass>=0&&v.unit_mass<=1_000_000,id);
  // Shipped balance values use tenths. Addon snapshots may retain their own precision in the Java runtime.
  assert(Number.isInteger(v.unit_mass*10),id);
  assert(['standard','empty_storage','blocked'].includes(v.admission_policy),id);
  assert(/^[a-z0-9_.-]+:[a-z0-9_/.-]+$/.test(v.decal),id);const [decalNs,decalId]=v.decal.split(':');assert(fs.existsSync(path.join(project,'src/main/resources/assets',decalNs,'blockstates',decalId+'.json')),id+' missing decal');
  assert(Array.isArray(v.transport_requirements)&&v.transport_requirements.length<=5,id);const risks=new Set();
  for(const risk of v.transport_requirements){assert(!risks.has(risk.id),id);risks.add(risk.id);assert(/^[a-z0-9_.-]+:[a-z0-9_/.-]+$/.test(risk.id),id);
   if(risk.id!=='cargoverse:radioactive'){assert(Number.isInteger(risk.loss_count)&&risk.loss_count>0,id);if(risk.id!=='cargoverse:fragile')assert(Number.isInteger(risk.loss_interval_ticks)&&risk.loss_interval_ticks>0,id);}
   if(risk.id==='cargoverse:time_limit')assert(Number.isInteger(risk.protection_ticks)&&risk.protection_ticks>=0,id);
  }
  rows.push({id,...v});
 }
}
assert(rows.length>0);const adapters=read(path.join(data,'cargoverse/item_storage_adapters.json'));assert.equal(adapters.schema_version,1);assert.equal(new Set(adapters.items).size,adapters.items.length);
for(const id of adapters.items)assert(ids.has(id),'Unknown reviewed storage adapter '+id);
for(const row of rows.filter(r=>r.admission_policy==='empty_storage'))assert(adapters.items.includes(row.id),'Unreviewed empty-storage adapter '+row.id);
for(const dir of ['item_transport_profiles','tags/item/transport']){const old=path.join(data,'cargoverse',dir);assert(!fs.existsSync(old)||!walk(old).some(f=>f.endsWith('.json')),'Retired grouped properties still exist');}
const byNamespace={},byForm={},policies={};for(const row of rows){const ns=row.id.split(':')[0];byNamespace[ns]=(byNamespace[ns]||0)+1;byForm[row.form]=(byForm[row.form]||0)+1;policies[row.admission_policy]=(policies[row.admission_policy]||0)+1;}
console.log(JSON.stringify({items:rows.length,byNamespace,byForm,policies,reviewedAdapters:adapters.items.length,distinctDecals:new Set(rows.map(r=>r.decal)).size,valid:true},null,2));
