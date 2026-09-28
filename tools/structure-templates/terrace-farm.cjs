// Historical batch builder; retired as a new-template workflow. See README.md.
// Offline vanilla 1.21.1 structure authoring. No game control or external packages.
const fs = require('node:fs');
const path = require('node:path');
const zlib = require('node:zlib');
const args = process.argv.slice(2);
const fullValidation = args.includes('--validate');
const option = (name) => args[args.indexOf(name) + 1];
if (!args.includes('--output') || !args.includes('--client-jar')) {
  console.error('node terrace-farm.cjs --output <directory> --client-jar <Minecraft 1.21.1 client.jar> [--preview <directory>]');
  process.exit(1);
}
const output = path.resolve(option('--output'));
const previews = args.includes('--preview') ? path.resolve(option('--preview')) : null;

function zipEntries(file) {
  const b = fs.readFileSync(file), entries = new Map();
  let e = b.length - 22;
  while (e >= Math.max(0, b.length - 65557) && b.readUInt32LE(e) !== 0x06054b50) e--;
  if (e < 0) throw Error('ZIP directory missing');
  let p = b.readUInt32LE(e + 16);
  for (let n = 0; n < b.readUInt16LE(e + 10); n++) {
    if (b.readUInt32LE(p) !== 0x02014b50) throw Error('Invalid ZIP directory');
    const method = b.readUInt16LE(p + 10), size = b.readUInt32LE(p + 20);
    const nl = b.readUInt16LE(p + 28), ex = b.readUInt16LE(p + 30), co = b.readUInt16LE(p + 32);
    const name = b.toString('utf8', p + 46, p + 46 + nl), off = b.readUInt32LE(p + 42);
    entries.set(name, () => {
      const start = off + 30 + b.readUInt16LE(off + 26) + b.readUInt16LE(off + 28);
      const bytes = b.subarray(start, start + size);
      return method === 8 ? zlib.inflateRawSync(bytes) : bytes;
    });
    p += 46 + nl + ex + co;
  }
  return entries;
}
const jar = zipEntries(option('--client-jar'));
const version = JSON.parse(jar.get('version.json')());
if (version.id !== '1.21.1' || version.world_version !== 3955) throw Error('Expected Minecraft Java 1.21.1');
const knownBlocks = new Set([...jar.keys()].filter(k => /^assets\/minecraft\/blockstates\/.*\.json$/.test(k)).map(k => k.split('/').at(-1).slice(0, -5)));
knownBlocks.add('air');
const excludedMaterials = new Set(['iron_block','gold_block','diamond_block','netherite_block','emerald_block','beacon']);
// Authoring limit for external NBTs, independent of the vanilla editor's save limit.
// Legacy batch boundary only; current image-led authoring derives its own dimensions.
const maxTemplateAxis = 64;

// All properties authored by this generator are explicitly checked, including non-rendered states.
function validateState(name, props) {
  if (!knownBlocks.has(name)) throw Error('Unknown vanilla 1.21.1 block: ' + name);
  if (excludedMaterials.has(name)) throw Error('Excluded template material: ' + name);
  const allowed = {};
  const add = (key, values) => allowed[key] = values.map(String);
  const bool = (key) => add(key, ['true', 'false']);
  const ints = (key, max, min = 0) => add(key, Array.from({length: max - min + 1}, (_, i) => i + min));
  if (name.endsWith('_log') || name.endsWith('_wood') || name === 'quartz_pillar' || name === 'hay_block' || name === 'chain') add('axis', ['x','y','z']);
  if (name.endsWith('_stairs')) { add('facing',['north','south','east','west']); add('half',['top','bottom']); add('shape',['straight','inner_left','inner_right','outer_left','outer_right']); bool('waterlogged'); }
  if (name.endsWith('_slab')) { add('type',['top','bottom','double']); bool('waterlogged'); }
  if (name.endsWith('_door')) { add('facing',['north','south','east','west']); add('half',['upper','lower']); add('hinge',['left','right']); bool('open'); bool('powered'); }
  if (name.endsWith('_trapdoor')) { add('facing',['north','south','east','west']); add('half',['top','bottom']); bool('open'); bool('powered'); bool('waterlogged'); }
  if (name.endsWith('_fence')) { for (const side of ['north','east','south','west']) bool(side); bool('waterlogged'); }
  if (name.endsWith('_pane') || name==='iron_bars') { for (const side of ['north','east','south','west']) bool(side); bool('waterlogged'); }
  if (name.endsWith('_leaves')) { ints('distance',7,1); bool('persistent'); bool('waterlogged'); }
  if (name === 'lantern') { bool('hanging'); bool('waterlogged'); }
  if (name === 'chain') bool('waterlogged');
  if (name === 'barrel') { add('facing',['north','south','east','west','up','down']); bool('open'); }
  if (name === 'farmland') ints('moisture',7);
  if (['wheat','carrots','potatoes'].includes(name)) ints('age',7);
  if (['beetroots','sweet_berry_bush'].includes(name)) ints('age',3);
  if (name === 'water') ints('level',15);
  if (name === 'composter') ints('level',8);
  for (const [k,v] of Object.entries(props)) if (!allowed[k]?.includes(v)) throw Error(`Invalid state ${name}[${k}=${v}]`);
}
function parseState(text) {
  const match = /^(?:minecraft:)?([a-z0-9_]+)(?:\[(.*)\])?$/.exec(text);
  if (!match) throw Error('Invalid block string: ' + text);
  const props = Object.fromEntries((match[2] || '').split(',').filter(Boolean).map(p => p.split('=')));
  validateState(match[1],props);
  return {Name:'minecraft:'+match[1], ...(Object.keys(props).length ? {Properties:props} : {})};
}
const stateCache = new Map();
function canonical(text) {
  if (!stateCache.has(text)) stateCache.set(text, parseState(text));
  return stateCache.get(text);
}
const M = {base:'stone_bricks', floor:'birch_planks', post:'stripped_birch_log[axis=y]', beam:'stripped_oak_log[axis=x]', white:'smooth_quartz', trim:'green_terracotta', glass:'glass', roof:'dark_prismarine'};
class Building {
  constructor(id,title,w,d,notes) { Object.assign(this,{id,title,w,d,notes}); this.blocks=new Map(); this.reserved=[]; this.crops=[]; this.routes=[]; }
  set(x,y,z,block) {
    if (![x,y,z].every(Number.isInteger) || x<0 || x>=this.w || y<0 || z<0 || z>=this.d) throw Error(`${this.id}: out of bounds ${x},${y},${z}`);
    canonical(block); this.blocks.set(`${x},${y},${z}`,block); return this;
  }
  get(x,y,z) { return this.blocks.get(`${x},${y},${z}`) || 'air'; }
  box(x1,y1,z1,x2,y2,z2,b) { for(let y=y1;y<=y2;y++)for(let z=z1;z<=z2;z++)for(let x=x1;x<=x2;x++)this.set(x,y,z,b); return this; }
  clear(x1,y1,z1,x2,y2,z2) { return this.box(x1,y1,z1,x2,y2,z2,'air'); }
  post(x,z,top,b=M.post,bottom=1) { return this.box(x,bottom,z,x,top,z,b); }
  reserve(label,x1,z1,x2,z2,height=3) { this.reserved.push({label,min:[x1,1,z1],max:[x2,height,z2]}); }
  route(x1,z1,x2,z2,y=1) { this.routes.push({min:[x1,y,z1],max:[x2,y+1,z2]}); }
}
function foundation(b) {
  b.box(0,0,1,b.w-1,0,b.d-1,M.base).box(1,0,2,b.w-2,0,b.d-2,M.floor);
  const c=Math.floor(b.w/2);
  b.box(c-2,0,0,c+2,0,0,'stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');
  b.box(c-2,0,1,c+2,0,3,'smooth_stone');
  for(const x of [0,b.w-1])for(let z=3;z<b.d;z+=5)b.set(x,0,z,'mossy_stone_bricks');
}
function shell(b,x1,z1,x2,z2,h=6) {
  for(const x of [x1,x2]) { b.box(x,1,z1,x,h,z2,'calcite'); b.box(x,1,z1,x,1,z2,'oak_planks'); b.box(x,h,z1,x,h,z2,'stripped_oak_log[axis=z]'); }
  for(const z of [z1,z2]) { b.box(x1,1,z,x2,h,z,'calcite'); b.box(x1,1,z,x2,1,z,'oak_planks'); b.box(x1,h,z,x2,h,z,M.beam); }
  for(const x of [x1,x2])for(const z of [z1,z2])b.post(x,z,h);
  for(let z=z1+3;z<z2-1;z+=6)for(const x of [x1,x2]){ b.box(x,2,z,x,4,Math.min(z+2,z2-2),M.glass); b.box(x,1,z,x,1,Math.min(z+2,z2-2),'birch_planks'); }
  for(let x=x1+3;x<x2-1;x+=6)for(const z of [z1,z2])b.box(x,2,z,Math.min(x+2,x2-2),4,z,M.glass);
}
function doubleDoor(b,x,z,name='birch') {
  for(let i=0;i<2;i++)for(const half of ['lower','upper'])b.set(x+i,half==='lower'?1:2,z,`${name}_door[facing=north,half=${half},hinge=${i?'right':'left'},open=false,powered=false]`);
  b.box(x-1,3,z,x+2,3,z,M.beam);
}
function gable(b,x1,x2,z1,z2,eave,roof=M.roof,skylight=()=>false) {
  for(let x=x1;x<=x2;x++) {
    const n=Math.min(x-x1,x2-x), y=eave+Math.floor(n/2);
    const edge=x===x1||x===x2;
    const block=n%2===0?`${roof}_slab[type=bottom,waterlogged=false]`:(['spruce','oak','birch'].includes(roof)?`${roof}_planks`:roof);
    for(let z=z1;z<=z2;z++)b.set(x,y,z,skylight(x,z)?'glass':block);
    for(const z of [z1+1,z2-1])if(!edge) {
      b.box(x,eave-1,z,x,y-1,z,'calcite');
      if(n>=3 && y>eave)b.set(x,eave,z,'glass');
    }
  }
}
function hanger(b,x,z,roofY,lightY) {
  for(let y=lightY+1;y<roofY;y++)b.set(x,y,z,'chain[axis=y,waterlogged=false]');
  b.set(x,lightY,z,'lantern[hanging=true,waterlogged=false]');
}
function lampOnPost(b,x,z,height=3) { b.post(x,z,height,'oak_fence[north=false,east=false,south=false,west=false,waterlogged=false]'); b.set(x,height+1,z,'lantern[hanging=false,waterlogged=false]'); }
function planter(b,x1,z1,x2,z2) {
  b.box(x1,1,z1,x2,1,z2,'moss_block');
  for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)b.set(x,2,z,(x+z)%3?'azalea':'flowering_azalea');
}
function pallet(b,x,z,w=3,d=3,material='hay_block[axis=y]',height=2) {
  b.box(x,1,z,x+w-1,1,z+d-1,'spruce_slab[type=top,waterlogged=false]');
  b.box(x,2,z,x+w-1,1+height,z+d-1,material);
  b.set(x,2+height,z,'spruce_slab[type=bottom,waterlogged=false]');
}
function barrel(b,x,y,z) { b.set(x,y,z,'barrel[facing=north,open=false]'); }
function leafBadge(b,c,y,z) {
  b.box(c-2,y-1,z,c+2,y+2,z,M.trim);
  for(const [dx,dy] of [[-1,0],[0,0],[0,1],[1,1]])b.set(c+dx,y+dy,z,'white_concrete');
}
function fenceLine(b,x1,z1,x2,z2,y=1) {
  for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)b.set(x,y,z,'oak_fence');
}

function registration() {
  const b=new Building('registration_house','农林营业屋',25,23,'浅木白墙、绿色缓坡屋顶、前廊、营业柜台、档案办公区；两处业务终端空间留空。');
  foundation(b); shell(b,3,5,21,20,6); gable(b,2,22,4,21,7,'dark_prismarine',(x,z)=>x>=8&&x<=16&&[11,12].includes(z));
  doubleDoor(b,11,5); b.box(4,4,1,20,4,4,'birch_slab[type=bottom,waterlogged=false]');
  for(const x of [4,8,16,20]){b.post(x,2,3,M.white);hanger(b,x,3,4,2);}
  b.box(7,1,12,10,1,12,'oak_planks').box(14,1,12,17,1,12,'oak_planks');
  b.box(7,2,12,10,2,12,'birch_slab[type=bottom,waterlogged=false]').box(14,2,12,17,2,12,'birch_slab[type=bottom,waterlogged=false]');
  for(const x of [5,19])for(let z=7;z<=10;z++)b.set(x,1,z,`birch_stairs[facing=${x===5?'west':'east'},half=bottom,shape=straight,waterlogged=false]`);
  for(const x of [5,18]){b.box(x,1,18,x+1,3,19,'bookshelf');b.box(x,1,15,x+2,1,16,'oak_planks');b.set(x+1,2,16,'potted_fern');barrel(b,x,1,17);}
  for(const x of [8,16]){b.set(x,1,15,'birch_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');hanger(b,x,9,7+Math.floor(Math.min(x-2,22-x)/2),5);}
  b.box(11,1,7,12,1,18,'green_carpet'); planter(b,1,2,2,4);planter(b,22,2,23,4);
  leafBadge(b,12,7,5);b.reserve('信息柜预留',7,9,9,10);b.reserve('注册终端预留',15,9,17,10);
  b.route(11,6,12,18);return b;
}
function cropBed(b,x1,z1,x2,z2,y,crop,wx,wz) {
  b.box(x1,y,z1,x2,y,z2,'farmland[moisture=7]');
  b.box(x1,y+1,z1,x2,y+1,z2,`${crop}[age=${crop==='beetroots'?3:7}]`);
  b.set(wx,y,wz,'oak_slab[type=top,waterlogged=true]').set(wx,y+1,wz,'air');
  b.crops.push({min:[x1,y,z1],max:[x2,y,z2],water:[wx,y,wz]});
}
function greenhouse() {
  const b=new Building('greenhouse','果蔬育种温室',25,31,'白色拱形玻璃温室、六片灌溉种植床、中央三格走道、后部育种工作台；作物使用原版替代。');
  foundation(b);
  for(const x of [2,22])b.box(x,1,3,x,6,28,'glass').box(x,1,3,x,1,28,'birch_planks');
  for(const z of [3,28])b.box(2,1,z,22,7,z,'glass').box(2,1,z,22,1,z,'birch_planks');
  const heights=[7,8,9,10,10,11,11,12,12,12,12,12,12,12,11,11,10,10,9,8,7];
  for(let x=2;x<=22;x++)for(let z=3;z<=28;z++) {
    b.set(x,heights[x-2],z,[3,9,16,23,28].includes(z)?'smooth_quartz':'glass');
    if(z===3||z===28)b.box(x,7,z,x,heights[x-2]-1,z,'glass');
  }
  for(const x of [2,22])for(const z of [3,9,16,23,28])b.post(x,z,7,'quartz_pillar[axis=y]');
  b.box(2,6,3,2,6,28,'quartz_pillar[axis=z]').box(22,6,3,22,6,28,'quartz_pillar[axis=z]');
  doubleDoor(b,11,3,'oak');leafBadge(b,12,5,3);
  b.box(10,4,1,14,4,2,'birch_slab[type=bottom,waterlogged=false]');hanger(b,12,2,4,3);
  const types=['wheat','carrots','potatoes','beetroots','carrots','wheat'];let i=0;
  for(const z of [5,13,21])for(const x of [4,15])cropBed(b,x,z,x+5,z+5,0,types[i++],x+2,z+2);
  for(const x of [6,18])for(const z of [6,9,14,17,22,25])hanger(b,x,z,heights[x-2],3);
  for(const x of [4,5,6,18,19,20]){b.set(x,1,27,'oak_planks');b.set(x,2,27,x%2?'potted_fern':'potted_azalea_bush');}
  for(const x of [8,16]){barrel(b,x,1,27);b.set(x,2,27,'potted_poppy');}
  for(const x of [1,23]){b.set(x,1,5,'composter[level=0]');planter(b,x,1,x,2);}
  b.route(11,4,13,27);return b;
}
function timber() {
  const b=new Building('timber_shed','林木板材与织物棚',29,23,'开放式木构大棚、原木堆、分层板材架和独立织物货架；中央宽走道与后部木工作台。');
  foundation(b);gable(b,1,27,2,21,6,'spruce',(x,z)=>x>=12&&x<=16&&z>=6&&z<=17);
  for(const x of [2,8,20,26])for(const z of [3,11,20])b.post(x,z,5);
  for(const x of [2,26])b.box(x,5,3,x,5,20,'stripped_oak_log[axis=z]');
  for(const z of [3,11,20])b.box(2,5,z,26,5,z,M.beam);
  // Remove gable infill at the ends for an open industrial shed; retain roof and timber trusses.
  for(const z of [3,20])for(let x=2;x<=26;x++)for(let y=5;y<6+Math.floor(Math.min(x-1,27-x)/2);y++)if(['calcite','glass'].includes(b.get(x,y,z)))b.set(x,y,z,'air');
  for(const [x,wood] of [[4,'spruce'],[19,'oak']]){
    b.box(x,1,5,x+5,1,9,`${wood}_log[axis=z]`);b.box(x+1,2,5,x+4,2,9,`${wood}_log[axis=z]`);b.box(x+2,3,5,x+3,3,9,`${wood}_log[axis=z]`);
  }
  for(const x of [3,10])for(const z of [14,18])b.post(x,z,5,'stripped_spruce_log[axis=y]');
  for(const y of [1,3,5])b.box(3,y,14,10,y,18,'oak_slab[type=bottom,waterlogged=false]');
  pallet(b,20,14,3,3,'white_wool',2);pallet(b,24,15,2,3,'green_wool',1);
  b.box(12,1,18,16,1,19,'crafting_table');b.set(12,2,18,'potted_fern');barrel(b,17,1,19);
  for(const z of [6,13,19])hanger(b,14,z,12,5);
  leafBadge(b,14,6,3);b.route(12,1,16,17);return b;
}
function tank(b,x,z) {
  b.box(x,1,z,x+4,1,z+4,'smooth_quartz').box(x,2,z,x+4,4,z+4,'cyan_stained_glass');
  b.box(x+1,2,z+1,x+3,4,z+3,'water[level=0]').box(x,5,z,x+4,5,z+4,'smooth_quartz');
  for(const dx of [0,4])for(const dz of [0,4])b.box(x+dx,2,z+dz,x+dx,4,z+dz,'quartz_pillar[axis=y]');
}
function ecology() {
  const b=new Building('ecology_receiving','生态物资接收库',27,25,'错层平屋顶、独立到货雨棚、封闭营养液储罐、肥料与种粮分区；水培设备和种群箱留空位。');
  foundation(b);shell(b,2,11,24,22,6);shell(b,2,4,10,11,4);
  b.box(1,7,10,25,7,23,'smooth_quartz_slab[type=bottom,waterlogged=false]');
  for(const z of [10,23])b.box(1,7,z,25,7,z,'dark_prismarine_slab[type=bottom,waterlogged=false]');
  for(const x of [1,25])b.box(x,7,10,x,7,23,'dark_prismarine_slab[type=bottom,waterlogged=false]');
  b.box(1,5,3,11,5,10,'birch_slab[type=bottom,waterlogged=false]');
  b.box(16,5,3,24,5,10,'birch_slab[type=bottom,waterlogged=false]');
  for(const x of [16,24])for(const z of [3,10])b.post(x,z,4,M.white);
  b.clear(12,1,11,14,4,11);doubleDoor(b,5,4);b.clear(5,1,11,6,3,11);
  for(const x of [7,18])b.box(x,7,14,x+2,7,19,'glass');
  tank(b,4,15);b.box(3,6,15,3,6,19,'polished_andesite');
  pallet(b,18,14,3,3,'lime_terracotta',1);pallet(b,18,19,3,2,'white_terracotta',2);
  for(const z of [15,18,21])barrel(b,22,1,z);
  b.box(3,1,7,8,1,8,'oak_planks');for(const x of [3,5,7])b.set(x,2,8,'potted_fern');
  b.set(9,1,6,'composter[level=0]');b.box(12,0,4,14,0,21,'smooth_stone');
  hanger(b,13,14,7,5);hanger(b,13,20,7,5);hanger(b,23,6,5,3);leafBadge(b,13,5,11);
  b.reserve('水培设备到货区',17,5,22,8);b.reserve('种群箱操作区',10,15,11,19);
  planter(b,1,1,4,2);planter(b,22,1,25,2);b.route(12,1,14,21);return b;
}
function terraces() {
  const b=new Building('grain_terraces','粮棉梯田与晒场',29,27,'三级低矮梯田、中央台阶、独立灌溉、农具小棚和棉包晒场；白色羊毛用于棉包陈列。');
  foundation(b);b.box(1,1,11,27,1,25,'dirt').box(1,2,19,27,2,25,'dirt');
  for(const [z,y] of [[11,1],[19,2]])b.box(1,y,z,27,y,z,'stone_bricks');
  for(const [z,y] of [[4,0],[12,1],[20,2]]){
    b.box(13,y,z-1,15,y,z+5,'birch_planks');
    cropBed(b,3,z,11,z+4,y,'wheat',7,z+2);
    if(y<2)cropBed(b,17,z,25,z+4,y,y?'potatoes':'carrots',21,z+2);
    else {b.box(17,y,z,25,y,z+4,'birch_planks');for(const x of [18,22]){b.box(x,3,21,x+2,3,23,'spruce_slab[type=top,waterlogged=false]');b.box(x,4,21,x+2,5,23,'white_wool');}}
    for(const x of [1,27])fenceLine(b,x,z-1,x,z+5,y+1);
  }
  for(const [z,y] of [[10,0],[18,1]])b.box(13,y,z,15,y,z,'stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');
  b.box(2,4,0,9,4,2,'birch_slab[type=bottom,waterlogged=false]');for(const x of [2,9])b.post(x,1,3);
  for(const x of [3,5,7])barrel(b,x,1,2);b.set(8,1,2,'crafting_table');hanger(b,6,1,4,3);
  for(const z of [8,16,24])for(const x of [12,16]){
    const floor=z>18?2:z>10?1:0;b.set(x,floor,z,'birch_planks');b.post(x,z,floor+2,'oak_fence',floor+1);b.set(x,floor+3,z,'lantern[hanging=false,waterlogged=false]');
  }
  for(const x of [21,23,25])b.set(x,1,2,'composter[level=0]');
  b.box(17,1,1,18,1,2,'hay_block[axis=y]');b.route(13,1,15,9);b.route(13,11,15,17,2);b.route(13,19,15,25,3);return b;
}
function depot() {
  const b=new Building('agricultural_depot','农产品装卸仓',31,27,'双装卸开口、中央调度隔间、粮棉货位、宽通道与采光屋顶；装卸设备位置留空。');
  foundation(b);shell(b,2,5,28,24,7);gable(b,1,29,4,25,8,'spruce',(x,z)=>((x>=7&&x<=10)||(x>=20&&x<=23))&&z>=10&&z<=19);
  for(const x of [5,19]){b.clear(x,1,5,x+6,6,5);b.box(x-1,7,5,x+7,7,5,M.trim);b.box(x,0,1,x+6,0,19,'smooth_stone');}
  b.box(3,5,2,27,5,3,'birch_slab[type=bottom,waterlogged=false]');for(const x of [3,15,27])b.post(x,3,4,M.white);
  for(const x of [13,17]){b.box(x,1,7,x,2,13,'birch_planks');b.box(x,3,7,x,4,13,'glass');}
  b.box(13,1,13,17,2,13,'birch_planks').box(13,3,13,17,4,13,'glass');
  b.box(14,1,10,16,1,10,'oak_planks');barrel(b,14,1,12);b.set(16,1,12,'crafting_table');
  for(const x of [4,10,19,25])pallet(b,x,20,2,3,x<16?'hay_block[axis=y]':'white_wool',2);
  for(const x of [3,27])for(const z of [9,13,17])barrel(b,x,1,z);
  for(const x of [8,22])for(const z of [8,16,22])hanger(b,x,z,8+Math.floor(Math.min(x-1,29-x)/2),7);
  leafBadge(b,15,7,5);b.reserve('装货设备预留',5,7,11,11,6);b.reserve('卸货设备预留',19,7,25,11,6);
  b.route(6,1,10,19);b.route(20,1,24,19);return b;
}

// Materialize fence connections rather than relying on neighbor updates after loading.
function fixConnections(b) {
  for(const [key,block] of b.blocks)if(block==='oak_fence'){
    const [x,y,z]=key.split(',').map(Number), dirs={north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]};
    const props=Object.entries(dirs).map(([name,[dx,dz]])=>`${name}=${b.get(x+dx,y,z+dz).includes('_fence')}`);
    b.set(x,y,z,`oak_fence[${props.join(',')},waterlogged=false]`);
  }
}

// Minimal standard big-endian NBT codec; lists carry their element type explicitly.
const tag=(type,value)=>({type,value}), str=v=>tag(8,v), int=v=>tag(3,v), compound=v=>tag(10,v), list=(type,values)=>tag(9,{type,values});
const i32=n=>{const b=Buffer.alloc(4);b.writeInt32BE(n);return b;};
const utf=s=>{const b=Buffer.from(s,'utf8'),n=Buffer.alloc(2);n.writeUInt16BE(b.length);return Buffer.concat([n,b]);};
function payload(t) {
  if(t.type===3)return i32(t.value);
  if(t.type===8)return utf(t.value);
  if(t.type===9)return Buffer.concat([Buffer.from([t.value.type]),i32(t.value.values.length),...t.value.values.map(v=>payload(tag(t.value.type,v)))]);
  if(t.type===10)return Buffer.concat([...Object.entries(t.value).map(([k,v])=>Buffer.concat([Buffer.from([v.type]),utf(k),payload(v)])),Buffer.from([0])]);
  throw Error('Unsupported NBT type');
}
function decode(b) {
  let p=0;const byte=()=>b[p++],num=()=>{const v=b.readInt32BE(p);p+=4;return v;},text=()=>{const n=b.readUInt16BE(p);p+=2;const v=b.toString('utf8',p,p+n);p+=n;return v;};
  const value=t=>{if(t===3)return num();if(t===8)return text();if(t===9){const c=byte(),n=num();return Array.from({length:n},()=>value(c));}if(t===10){const r={};for(let c;(c=byte());){const k=text();r[k]=value(c);}return r;}throw Error('Unexpected tag '+t);};
  if(byte()!==10||text()!=='')throw Error('Invalid NBT root');const result=value(10);if(p!==b.length)throw Error('Trailing NBT data');return result;
}
function encodeBuilding(b) {
  let height=0;
  for(const key of b.blocks.keys())height=Math.max(height,1+Number(key.split(',')[1]));
  if(Math.max(b.w,b.d,height)>maxTemplateAxis)throw Error('Exceeds project NBT design limit of 64 blocks per axis');
  const palette=[],lookup=new Map(),blocks=[];
  for(let y=0;y<height;y++)for(let z=0;z<b.d;z++)for(let x=0;x<b.w;x++){
    const s=canonical(b.get(x,y,z)),key=JSON.stringify(s);let index=lookup.get(key);
    if(index===undefined){index=palette.length;lookup.set(key,index);palette.push(s);}
    const row={pos:list(3,[x,y,z]),state:int(index)};
    if(s.Name==='minecraft:barrel')row.nbt=compound({id:str('minecraft:barrel'),Items:list(10,[])});
    blocks.push(row);
  }
  const root={DataVersion:int(3955),size:list(3,[b.w,height,b.d]),palette:list(10,palette.map(s=>({Name:str(s.Name),...(s.Properties?{Properties:compound(Object.fromEntries(Object.entries(s.Properties).map(([k,v])=>[k,str(v)])))}:{})}))),blocks:list(10,blocks),entities:list(10,[])};
  const raw=Buffer.concat([Buffer.from([10,0,0]),payload(compound(root))]),compressed=zlib.gzipSync(raw,{level:9});
  const solids=blocks.reduce((count,block)=>count+(palette[block.state.value].Name!=='minecraft:air'?1:0),0);
  if(fullValidation){
  const saved=decode(zlib.gunzipSync(compressed));
  if(saved.DataVersion!==3955||saved.blocks.length!==b.w*height*b.d||saved.entities.length)throw Error('NBT roundtrip failed');
  for(const block of saved.blocks){if(!saved.palette[block.state])throw Error('Invalid palette index');const s=saved.palette[block.state];validateState(s.Name.slice(10),s.Properties||{});if(block.nbt && Object.keys(block.nbt).some(k=>/uuid|tradePoint/i.test(k)))throw Error('Runtime identity');}
  // Reserve volumes and walking routes must be physically clear; carpet is passable.
  for(const area of [...b.reserved,...b.routes])for(let x=area.min[0];x<=area.max[0];x++)for(let y=area.min[1];y<=area.max[1];y++)for(let z=area.min[2];z<=area.max[2];z++)if(!['air','green_carpet'].includes(b.get(x,y,z)))throw Error(`${b.id}: blocked ${area.label||'route'} at ${x},${y},${z}: ${b.get(x,y,z)}`);
  for(const bed of b.crops)for(let x=bed.min[0];x<=bed.max[0];x++)for(let z=bed.min[2];z<=bed.max[2];z++){
    if(Math.max(Math.abs(x-bed.water[0]),Math.abs(z-bed.water[2]))>4)throw Error('Unirrigated farmland');
    if(!b.get(...bed.water).includes('waterlogged=true'))throw Error('Missing irrigation');
  }
  }
  return {compressed,size:[b.w,height,b.d],solidBlocks:solids,palette:palette.length};
}

const station=args.includes('--station')?option('--station'):'terrace_farm';
const stations={terrace_farm:{path:'resource/agriculture/terrace_farm'},aquaculture_station:{path:'resource/ecology/aquaculture_station',module:'./aquaculture-station.cjs'},deepcore_mine:{path:'resource/mining/deepcore_mine',module:'./deepcore-mine.cjs'}};
for(const [id,category] of Object.entries({field_station:'research',phase_station:'anomaly',remnant_exchange:'salvage',far_reach_exchange:'anomaly',default:'general'}))stations[id]={path:`resource/${category}/${id}`,module:'./resource-remainder.cjs'};
for(const id of ['field_station','phase_station','remnant_exchange','far_reach_exchange'])stations[id].module='./resource-redesign.cjs';
stations.far_reach_exchange.module='./far-reach-floorplan.cjs';
stations.security_works={path:'factory/security/security_works',module:'./security-works.cjs'};
stations.precision_center={path:'factory/electronics/precision_center',module:'./precision-center.cjs'};
stations.defense_arsenal={path:'factory/defense/defense_arsenal',module:'./experiments/defense-image-first/structures.cjs'};
stations.airship_yard={path:'factory/aviation/airship_yard',module:'./advanced/airship-yard/structures.cjs'};
stations.chemical_works={path:'factory/chemical/chemical_works',module:'./advanced/chemical-works/structures.cjs'};
for(const [id,category] of Object.entries({standard_assembly:'construction',biosystems_station:'biology',fuel_depot:'energy',reclamation_station:'environment',mineral_refinery:'mineral',heavy_works:'heavy',modular_equipment:'machinery'}))stations[id]={path:`factory/${category}/${id}`,module:'./factory-remaining.cjs'};
for(const id of ['standard_assembly','biosystems_station','fuel_depot'])stations[id].module='./advanced/factory-trio-v2/structures.cjs';
for(const id of ['reclamation_station','remnant_exchange','phase_station'])stations[id].module='./advanced/environment-salvage-phase/structures.cjs';
for(const id of ['field_station','far_reach_exchange','aquaculture_station'])stations[id].module='./advanced/field-frontier-aquaculture/structures.cjs';
stations.shared_cargo_platform={path:'common',module:'./security-works.cjs'};
for(const [id,category] of Object.entries({civic_distribution:'logistics',longhaul_port:'logistics',heritage_gallery:'valuables',skycity_market:'settlement',frontier_garrison:'defense'}))stations[id]={path:`market/${category}/${id}`,module:'./advanced/market/structures.cjs'};
if(!stations[station])throw Error('Unknown station: '+station);
const stationPath=stations[station].path;
const platformDelivery=require('./station-platform.cjs')(output,stationPath,args.includes('--platform-template')?option('--platform-template'):undefined);
const buildings=stations[station].module?require(stations[station].module)({Building,M,foundation,shell,doubleDoor,gable,hanger,planter,pallet,barrel,leafBadge,fenceLine,lampOnPost,tank},station):[registration(),greenhouse(),timber(),ecology(),terraces(),depot()];
const planned=buildings.map(b=>path.join(output,b.id+'.nbt'));
const replace=args.includes('--overwrite');
const existing=planned.filter(file=>fs.existsSync(file));
if(existing.length && !replace)throw Error('Existing template; use --overwrite only for an explicitly requested regeneration: '+existing[0]);
if(previews){const rel=path.relative(output,previews);if(rel===''||(!rel.startsWith('..'+path.sep)&&rel!=='..'&&!path.isAbsolute(rel)))throw Error('Preview files must be outside the NBT delivery directory');}
const artifacts=buildings.map(b=>{fixConnections(b);return {b,...encodeBuilding(b)};});
fs.mkdirSync(output,{recursive:true});
for(const a of artifacts)fs.writeFileSync(path.join(output,a.b.id+'.nbt'),a.compressed,{flag:replace?'w':'wx'});
const platform=platformDelivery?.deliver()??null;
if(previews){fs.mkdirSync(previews,{recursive:true});fs.writeFileSync(path.join(previews,'voxels.json'),JSON.stringify(buildings.map(b=>({id:b.id,title:b.title,w:b.w,d:b.d,blocks:[...b.blocks].filter(([,v])=>v!=='air').map(([k,v])=>[...k.split(',').map(Number),v])}))));}
console.log(JSON.stringify({output,templates:artifacts.map(a=>({file:a.b.id+'.nbt',name:a.b.title,size:a.size,structureId:'cargoverse:trade_points/'+stationPath+'/'+a.b.id,entrance:a.b.entrance||'north (-Z)',floorY:a.b.floorY??0,floorDescription:a.b.floorDescription,notes:a.b.notes,reserved:a.b.reserved,...(a.b.plan?{plan:a.b.plan,planCheck:a.b.planCheck}:{})})),platform,checks:['1.21.1 vanilla block whitelist','authored property whitelist','coordinate bounds',...(fullValidation?['NBT gzip roundtrip','palette references','clear routes and reserved volumes','farmland irrigation']:[])],previews},null,2));
