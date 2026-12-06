// Mechanical temporary structure extension, not a new product or a dedicated finished model.
const fs=require('node:fs'),path=require('node:path'),zlib=require('node:zlib'),assert=require('node:assert/strict');
const {decode}=require('./structure-templates/trade-point-nbt.cjs');
const dir=path.resolve(__dirname,'../src/main/resources/data/cargoverse/structure/cargo/aui/atlas');
const source=decode(fs.readFileSync(path.join(dir,'aui_atlas_sd_x.nbt')));
assert.equal(source.entities.length,0);
const middle=Math.floor(source.size[0]/2),blocks=[];
for(const b of source.blocks) {
 const x=b.pos[0];blocks.push({...b,pos:[x>=middle?x+2:x,b.pos[1],b.pos[2]]});
 if(x===middle)for(let offset=0;offset<2;offset++) {
  assert(!b.nbt,'Do not duplicate functional block entities');
  // Repeat the shell, not the numbered affix marker slots on the side walls.
  const shell=source.palette[b.state].Name==='cargoverse:affix_decal_marker'
   ? source.blocks.find(v=>v.pos[0]===2&&v.pos[1]===b.pos[1]&&v.pos[2]===b.pos[2]) : b;
  assert(shell);blocks.push({...shell,pos:[middle+offset,b.pos[1],b.pos[2]]});
 }
}
const integer=n=>{let b=Buffer.alloc(4);b.writeInt32BE(n);return b;};
const string=s=>{let b=Buffer.from(s,'utf8'),n=Buffer.alloc(2);n.writeUInt16BE(b.length);return Buffer.concat([n,b]);};
const compound=fields=>Buffer.concat([...fields.map(([t,k,v])=>Buffer.concat([Buffer.from([t]),string(k),v])),Buffer.from([0])]);
const list=(t,values)=>Buffer.concat([Buffer.from([t]),integer(values.length),...values]);
const vec=v=>list(3,v.map(integer));
function be(o) {return compound(Object.entries(o).map(([k,v])=>{
 if(k==='AssignedMass'){const b=Buffer.alloc(8);b.writeDoubleBE(v);return[6,k,b];}
 if(k==='RedstonePowered')return[1,k,Buffer.from([v])];
 assert.equal(typeof v,'string');return[8,k,string(v)];
}));}
const root=compound([[3,'DataVersion',integer(source.DataVersion)],[9,'size',vec([source.size[0]+2,...source.size.slice(1)])],
 [9,'palette',list(10,source.palette.map(s=>compound([[8,'Name',string(s.Name)],...(s.Properties?[[10,'Properties',compound(Object.entries(s.Properties).map(([k,v])=>[8,k,string(v)]))]]:[])])))],
 [9,'blocks',list(10,blocks.map(b=>compound([[9,'pos',vec(b.pos)],[3,'state',integer(b.state)],...(b.nbt?[[10,'nbt',be(b.nbt)]]:[])])))],
 [9,'entities',list(10,[])]]);
const output=zlib.gzipSync(Buffer.concat([Buffer.from([10,0,0]),root]),{level:9});
const target=path.join(dir,'aui_atlas_sd_xl.nbt');
if(process.argv.includes('--write'))fs.writeFileSync(target,output);
else assert(fs.existsSync(target)&&fs.readFileSync(target).equals(output),'Regenerate XL temporary template');
console.log(JSON.stringify({template:'aui_atlas_sd_xl',size:decode(output).size,blocks:blocks.length}));
