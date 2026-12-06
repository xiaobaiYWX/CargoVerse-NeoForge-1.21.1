// Image-first experiment only. Reference: image_first_reference.png, panels 01–04.
// The standard authoring sequence and other station modules are unchanged.
module.exports=({Building})=>{
 const M={base:'stone_bricks',frame:'polished_deepslate',rib:'deepslate_bricks',wall:'cyan_terracotta',trim:'polished_andesite',floor:'smooth_stone',roof:'deepslate_tiles',accent:'yellow_terracotta',glass:'gray_stained_glass',lamp:'lantern[hanging=true,waterlogged=false]'};
 const slab=(n,t='bottom')=>`${n==='deepslate_tiles'?'deepslate_tile':n}_slab[type=${t},waterlogged=false]`;
 const stair=(n,f,h='bottom')=>`${n}_stairs[facing=${f},half=${h},shape=straight,waterlogged=false]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const edge=(b,r,y,m,gap=()=>false)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++)if((x===r[0]||x===r[2]||z===r[1]||z===r[3])&&!gap(x,z))b.set(x,y,z,m);};
 const ring=(xs,zs)=>xs.flatMap(x=>zs.filter(z=>x===xs[0]||x===xs.at(-1)||z===zs[0]||z===zs.at(-1)).map(z=>[x,z]));
 const plans=[
  {id:'building_01',title:'制式装备库',w:29,d:25,floorY:4,floor:[[1,1,27,23],[12,0,16,0]],
   gridX:[3,9,19,25],gridZ:[4,10,16,21],columns:ring([3,9,19,25],[4,10,16,21]),
   zones:[['入口前坪',[10,1,18,3]],['五格中央通道',[12,4,16,20]],['左侧装备预留',[5,7,10,14]],['右侧装备预留',[18,7,23,14]],['后部独立隔间',[4,17,24,20]]],
   routes:[[12,0,16,15],[13,15,15,20],[5,5,23,6],[5,18,23,20]],
   reserves:[['护甲柜预留',[5,8,9,13],3],['弩架预留',[19,8,23,13],3],['后部封存区',[5,17,10,17],3]],stairs:[],levels:'甲板 Y=4；单层高厅；高窗屋脊不设楼板',
   notes:'图 01 的连续扶壁、厚门框与纵向高窗屋脊转为独立装备库；五格主通道连接两侧空置陈列带和后部封存隔间。'},
  {id:'building_02',title:'重型炮组棚',w:25,d:21,floorY:4,floor:[[1,1,23,19],[10,0,14,0]],
   gridX:[3,12,21],gridZ:[4,10,17],columns:[3,21].flatMap(x=>[4,10,17].map(z=>[x,z])),
   zones:[['通宽前部开口',[4,2,20,5]],['五格中央通路',[10,1,14,9]],['大型样件预留',[9,10,15,15]],['左侧检修通道',[5,6,7,16]],['右侧检修通道',[17,6,19,16]]],
   routes:[[10,0,14,9],[1,6,23,8],[5,6,7,16],[17,6,19,16],[7,15,17,16]],
   reserves:[['重型样件空位',[9,10,15,14],5]],stairs:[],levels:'甲板 Y=4；吊梁 Y=11；脊顶 Y=18',
   notes:'图 02 的三榀门架、双坡高棚与黄色吊梁保持外露；正面通宽敞开，两侧设检修口，中央仅预留样件空间。'},
  {id:'building_03',title:'检验与封装台',w:25,d:21,floorY:4,floor:[[1,1,23,19],[10,0,14,0]],
   gridX:[3,9,15,21],gridZ:[4,12,17],columns:ring([3,9,15,21],[4,12,17]).concat([[9,12]]),
   zones:[['左侧工具间',[4,5,8,16]],['后部封装室',[10,13,20,16]],['前部开敞工位',[10,4,20,11]],['中央工作通道',[12,3,14,16]],['角部高窗',[4,11,9,16]]],
   routes:[[12,0,14,16],[5,10,14,11],[5,6,7,15],[12,14,19,16]],
   reserves:[['左侧检验位',[10,6,11,9],3],['右侧封装位',[16,6,19,9],3],['后室箱架预留',[16,13,19,13],3]],stairs:[],levels:'甲板 Y=4；低顶 Y=11…12；角部高窗为采光井',
   notes:'图 03 的 L 形实墙与前部开放工位形成虚实对照；抬高的角部高窗只引入采光，两排工位留空，不预装台柜。'},
  {id:'building_04',title:'登记营业堡',w:25,d:21,floorY:4,floor:[[1,1,23,19],[10,0,14,0]],
   gridX:[3,10,17,22],gridZ:[4,12,17],columns:[[3,4],[17,4],[3,12],[17,12],[3,17],[10,17],[17,17],[22,16]],
   zones:[['入口前坪',[7,1,15,3]],['前部登记厅',[4,5,16,11]],['后部值守间',[4,13,16,16]],['外置三格楼梯',[19,5,21,12]],['屋顶到达平台 Y=11',[19,13,22,16]]],
   routes:[[10,0,14,2],[8,2,12,11],[9,11,11,16],[5,7,15,9],[5,14,15,15],[11,2,21,2],[19,2,21,4]],
   reserves:[['唯一主信息柜',[5,5,6,6],3],['注册终端',[14,5,15,6],3],['查询终端',[14,10,15,11],3],['值守设备预留',[5,13,7,13],3]],
   stairs:[[19,5,21,12,4,11,'south']],levels:'甲板 Y=4；屋顶步道与上层落点 Y=11',
   upper:{floor:[[2,3,18,18],[19,13,22,16]],zones:[['屋顶步道',[4,5,16,15]],['楼梯落点',[19,13,22,16]]],routes:[[9,6,11,15],[9,13,21,15]],reserves:[],stairs:[],levels:'可达屋面 Y=11；右侧落点经三格开口接入屋顶'},
   notes:'图 04 的低矮角墩、凹入入口、侧窗和右侧外置楼梯形成营业堡；登记厅与值守间分隔，屋顶步道有连续防护。'}
 ];
 function deck(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)){
   const boundary=[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz));
   b.set(x,4,z,boundary?M.trim:M.floor);
   if(boundary||x%6===3||z%6===4)b.box(x,2,z,x,3,z,M.base);
   if(x%6===3&&z%6===4)b.box(x,0,z,x,1,z,M.frame);
  }
  for(const [x,z] of p.columns)b.box(x,0,z,x,3,z,M.base);
 }
 function wall(b,r,h){for(let y=5;y<h;y++)rect(b,r,y,y===5?M.base:M.wall);}
 function room(b,r,h){wall(b,[r[0],r[1],r[2],r[1]],h);wall(b,[r[0],r[3],r[2],r[3]],h);wall(b,[r[0],r[1],r[0],r[3]],h);wall(b,[r[2],r[1],r[2],r[3]],h);}
 const door=(b,r,h=3)=>b.clear(r[0],5,r[1],r[2],4+h,r[3]);
 const window=(b,r,y=8,h=1)=>b.box(r[0],y,r[1],r[2],y+h-1,r[3],M.glass);
 function pier(b,x,z,top,wide=false){
  if(wide)b.box(x-1,5,z-1,x+1,5,z+1,M.base);
  b.box(x,5,z,x,top,z,M.rib);b.set(x,8,z,M.accent);
  b.set(x,top,z,M.trim);b.set(x,top+1,z,slab(M.trim));
 }
 function doorway(b,c,z){
  for(const x of [c-3,c+3]){b.box(x,5,z,x,8,z,M.trim);b.set(x,9,z,stair(M.trim,x<c?'east':'west'));b.set(x,7,z-1,M.lamp);b.set(x,8,z-1,slab(M.trim));}
  b.box(c-2,9,z,c+2,9,z,M.trim);b.box(c-2,10,z,c+2,10,z,slab(M.trim));
 }
 function roof(b,x1,x2,z1,z2,eave,step){
  for(let x=x1;x<=x2;x++){
   const d=Math.min(x-x1,x2-x),h=eave+Math.floor(d/step);
   b.box(x,h-1,z1,x,h-1,z2,M.roof);
   b.box(x,h,z1,x,h,z2,slab(M.roof));
   for(const z of [z1,z2])b.set(x,h,z,slab(M.trim));
  }
 }
 function armory(b,p){
  room(b,[3,4,25,21],12);wall(b,[4,16,24,16],12);
  door(b,[12,4,16,4],4);door(b,[13,16,15,16]);
  for(const [x,z] of p.columns)pier(b,x,z,12);
  // Projecting ribs and stepped feet turn the image's thick wall into real depth.
  for(const x of [2,26])for(const z of [4,10,16,21]){
   b.box(x,5,z-1,x,6,z+1,M.base);b.box(x,7,z,x,11,z,M.rib);b.set(x,8,z,M.accent);
   b.set(x,12,z,slab(M.trim));
   b.set(x===2?1:27,5,z,stair(M.trim,x===2?'east':'west'));
  }
  for(const x of [3,9,19,25])for(const z of [3,22]){
   b.box(x,5,z,x,11,z,M.rib);b.set(x,8,z,M.accent);b.set(x,12,z,M.trim);
   b.set(x,13,z,slab(M.trim));
  }
  edge(b,[3,4,25,21],11,M.trim);
  for(const x of [3,25])for(const z of [6,12,18])window(b,[x,z,x,z+1],9,1);
  for(const z of [4,21])for(const x of [5,7,21,23])window(b,[x,z,x,z],9,1);
  doorway(b,14,3);
  roof(b,2,26,3,22,12,3);
  // Longitudinal daylight monitor, with a true opening and no false upper floor.
  b.clear(12,12,7,16,18,18);
  for(const x of [11,17])b.box(x,16,6,x,18,19,M.frame);
  for(const z of [6,19])b.box(11,16,z,17,18,z,M.frame);
  for(const x of [11,17])window(b,[x,7,x,18],17,1);
  rect(b,[11,6,17,19],19,slab(M.trim));
 }
 function shed(b,p){
  for(const [x,z] of p.columns){pier(b,x,z,13,true);b.box(x,11,z,x,12,z,M.frame);}
  for(const x of [3,21])b.box(x,12,4,x,12,17,M.frame);
  wall(b,[3,17,21,17],11);for(const [x,z] of p.columns)if(z===17)pier(b,x,z,13,true);
  for(const r of [[6,17,9,17],[15,17,18,17]]){window(b,r,8,2);rect(b,r,7,M.trim);rect(b,r,10,M.trim);}
  for(const x of [3,21])for(let z=5;z<=16;z++)if(z<6||z>8){b.set(x,5,z,M.base);b.set(x,6,z,'iron_bars');}
  roof(b,2,22,3,18,13,2);
  for(const z of [4,10,17]){
   for(let x=3;x<=21;x++){const h=13+Math.floor(Math.min(x-2,22-x)/2);b.set(x,h-1,z,M.frame);}
   b.box(3,13,z,21,13,z,M.frame);b.box(12,14,z,12,17,z,M.frame);
  }
  // Supported crane rails and one empty crossbeam, not a functional lifting machine.
  for(const x of [5,19])b.box(x,12,4,x,12,17,M.frame);
  b.box(4,11,6,20,11,6,M.accent);
  for(const x of [5,19])b.set(x,10,6,M.lamp);
  for(const x of [8,16])for(let z=4;z<=15;z++)b.set(x,4,z,z%2?'yellow_concrete':'black_concrete');
 }
 function workshop(b,p){
  room(b,[3,4,9,17],11);room(b,[9,12,21,17],11);
  for(const [x,z] of p.columns)pier(b,x,z,10);
  door(b,[9,9,9,11]);door(b,[12,12,14,12]);
  for(const r of [[5,4,7,4],[3,7,3,8],[3,13,3,14],[21,14,21,15],[11,17,13,17],[17,17,19,17]])window(b,r,8,1);
  for(const z of [4,12,17])b.box(3,10,z,21,10,z,M.frame);
  for(const x of [3,9,21])b.box(x,10,4,x,10,17,M.frame);
  rect(b,[2,3,22,18],11,M.trim);
  rect(b,[3,4,21,17],12,slab(M.roof));
  // A roof lantern admits light into the L wing; there is no inaccessible room above it.
  b.clear(5,11,12,8,15,15);
  edge(b,[4,11,9,16],12,M.frame);edge(b,[4,11,9,16],13,M.glass);edge(b,[4,11,9,16],14,M.glass);
  for(const x of [4,9])for(const z of [11,16])b.box(x,12,z,x,14,z,M.frame);
  rect(b,[3,10,10,17],15,slab(M.trim));
  for(const x of [10,20])for(let z=6;z<=9;z++)b.set(x,4,z,M.accent);
  for(const x of [10,20])b.set(x,9,4,M.lamp);
 }
 function bastion(b,p){
  room(b,[3,4,17,17],11);wall(b,[4,12,16,12],11);
  for(const [x,z] of p.columns)if(x<19)pier(b,x,z,10);
  door(b,[8,4,12,4],4);door(b,[9,12,11,12]);
  for(const r of [[3,7,3,9],[17,7,17,9],[6,17,8,17],[12,17,14,17]])window(b,r,7,2);
  doorway(b,10,3);
  rect(b,[2,3,18,18],11,M.trim);
  rect(b,[3,4,17,17],11,M.floor);
  edge(b,[2,3,18,18],12,'iron_bars',(x,z)=>x===18&&z>=13&&z<=15);
  // Broad squat corner shoulders and caps reproduce the reference's bastion silhouette.
  for(const x of [3,17])for(const z of [4,17]){
   b.box(x-1,5,z-1,x+1,6,z+1,M.base);
   b.box(x,7,z,x,12,z,M.rib);b.set(x,8,z,M.accent);
   rect(b,[x-1,z-1,x+1,z+1],12,M.rib);
   b.set(x,13,z,M.trim);b.set(x-1,13,z,stair(M.trim,'east'));b.set(x+1,13,z,stair(M.trim,'west'));
   b.set(x,13,z-1,stair(M.trim,'south'));b.set(x,13,z+1,stair(M.trim,'north'));
  }
  // Three-wide straight stair, clear above every tread and open to the sky.
  for(let n=0;n<=7;n++){
   const y=4+n,z=5+n;b.box(19,3,z,21,y,z,M.rib);b.box(19,y,z,21,y,z,stair(M.trim,'south'));
   for(const x of [18,22]){b.box(x,3,z,x,y,z,M.base);b.set(x,y+1,z,'iron_bars');}
  }
  rect(b,[19,13,22,16],11,M.floor);
  for(const x of [19,22])b.box(x,0,16,x,10,16,M.rib);
  b.box(18,10,13,22,10,13,M.frame);b.box(18,10,16,22,10,16,M.frame);
  edge(b,[18,13,22,16],12,'iron_bars',(x,z)=>x===18&&z<=15||z===13&&x>=19&&x<=21);
  // The passage into the roof is exactly three blocks wide; leave the rear corner pier intact.
  b.clear(18,12,13,18,14,15);
 }
 const builders={building_01:armory,building_02:shed,building_03:workshop,building_04:bastion};
 return plans.map(p=>{
  const b=new Building(p.id,p.title,p.w,p.d,p.notes);b.plan=p;b.floorY=4;b.floorDescription=p.levels;
  deck(b,p);builders[p.id](b,p);
  const c=Math.floor(p.w/2);
  edge(b,p.floor[0],5,'iron_bars',(x,z)=>b.get(x,5,z)!=='air'||z===1&&x>=c-2&&x<=c+2||p.id==='building_02'&&(x===1||x===23)&&z>=6&&z<=8);
  // NBT must carry bar connections explicitly, rather than rely on placement updates.
  for(const [key,block] of [...b.blocks])if(block==='iron_bars'){
   const [x,y,z]=key.split(',').map(Number);
   const sides=Object.entries({north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]});
   b.set(x,y,z,`iron_bars[${sides.map(([side,[dx,dz]])=>`${side}=${b.get(x+dx,y,z+dz)!=='air'}`).join(',')},waterlogged=false]`);
  }
  // Decorative fixtures and complete hull boundaries are authored once; only named access is checked.
  for(const [label,r,h] of p.reserves)b.reserved.push({label,min:[r[0],5,r[1]],max:[r[2],4+h,r[3]]});
  const access=(r,y)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
   if(b.get(x,y,z)==='air')throw Error(`${p.id}: missing route floor ${x},${y},${z}`);
   for(let k=1;k<=2;k++)if(b.get(x,y+k,z)!=='air')throw Error(`${p.id}: route headroom ${x},${y+k},${z}`);
  }};
  for(const r of p.routes)access(r,4);
  if(p.upper)for(const r of p.upper.routes)access(r,11);
  for(const r of p.stairs)for(let n=0;n<=r[5]-r[4];n++)access([r[0],r[1]+n,r[2],r[1]+n],r[4]+n);
  for(const a of b.reserved)for(let x=a.min[0];x<=a.max[0];x++)for(let y=a.min[1];y<=a.max[1];y++)for(let z=a.min[2];z<=a.max[2];z++)if(b.get(x,y,z)!=='air')throw Error(`${p.id}: occupied reserve ${a.label}`);
  return b;
 });
};
