// Precision Electronics: plan-led shells, usable mezzanine and switchback stairs.
module.exports=({Building})=>{
 // Low-value architectural palette: muted terracotta, stone and basic fixtures.
 const M={base:'stone_bricks',beam:'cyan_terracotta',foot:'polished_andesite',wall:'white_terracotta',floor:'smooth_stone',glass:'blue_stained_glass',trim:'orange_terracotta',roof:'polished_andesite',light:'lantern[hanging=true,waterlogged=false]'};
 const slab=(n,type='bottom')=>`${n}_slab[type=${type},waterlogged=false]`;
 const stair=(f)=>`polished_andesite_stairs[facing=${f},half=bottom,shape=straight,waterlogged=false]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const perimeter=(xs,zs)=>xs.flatMap(x=>zs.filter(z=>x===xs[0]||x===xs.at(-1)||z===zs[0]||z===zs.at(-1)).map(z=>[x,z]));
 const plans=[
  {id:'building_01',title:'电子设备仓',w:29,d:25,floorY:4,
   floor:[[1,1,27,23]],gridX:[3,8,13,19,25],gridZ:[4,10,14,16,21],
   columns:[...perimeter([3,8,13,19,25],[4,10,16,21]).filter(([x,z])=>!(x===13&&z===4)),[8,14],[19,14]],
   zones:[['前厅与营业入口',[4,5,24,9]],['通高设备仓主路',[9,10,18,16]],['左侧设备预留',[4,10,7,16]],['右侧设备预留',[20,10,24,16]],['后墙楼梯区',[9,18,17,20]]],
   routes:[[12,0,16,3],[12,3,14,16],[5,6,23,9],[7,16,10,17],[7,17,10,20]],
   reserves:[['唯一主信息柜',[5,6,7,7],3],['仓库查询终端',[21,6,23,7],3],['左设备柜空间',[5,11,7,13],3],['右设备柜空间',[21,11,23,13],3]],
   stairs:[[10,18,16,20,4,10,'east']],levels:'主甲板 Y=4；后部浅夹层 Y=10',
   upper:{floor:[[4,14,24,20],[4,6,8,13]],voids:[[10,18,16,20]],zones:[['后部浅夹层',[4,14,24,17]],['左侧回廊',[4,6,8,13]],['上楼落点',[17,18,24,20]]],routes:[[5,8,7,17],[5,15,23,16],[17,16,23,20]],reserves:[],levels:'夹层楼板 Y=10；灰色斜线范围为楼梯开口'},
   notes:'高底层设备仓带后部浅夹层和左侧回廊，后墙三格宽直跑楼梯上行；前厅集中预留两类终端，中央空间通高，设备柜与室内布置留空。'},
  {id:'building_02',title:'光学与硅材室',w:25,d:21,floorY:4,
   floor:[[1,1,23,19]],gridX:[3,9,12,15,21],gridZ:[4,9,13,17],
   columns:[[3,4],[9,4],[15,4],[21,4],[3,9],[12,9],[21,9],[3,13],[21,13],[3,17],[12,17],[21,17]],
   zones:[['共用前室',[4,5,20,8]],['大窗光学室',[4,10,11,16]],['细窗硅材室',[13,10,20,16]]],
   routes:[[10,0,14,3],[11,3,13,8],[5,6,19,8],[6,8,8,15],[16,8,18,15]],
   reserves:[['光学材料布置区',[9,11,10,14],3],['硅材布置区',[14,11,15,14],3]],stairs:[],levels:'前室与双室地面 Y=4',
   notes:'两间材料室共用入口前室；光学室抬高屋面并采用分跨大窗，硅材室采用低屋面和高位细窗。实墙分隔两种材料，检验台和货架仅预留位置。'},
  {id:'building_03',title:'测绘无人机工位',w:25,d:21,floorY:4,
   floor:[[1,1,23,19]],gridX:[3,10,17],gridZ:[4,9,14,18],
   columns:[3,17].flatMap(x=>[4,9,14,18].map(z=>[x,z])),
   zones:[['前部整备入口',[4,1,16,3]],['五格主通道',[8,3,12,17]],['左侧空支架',[4,6,6,14]],['右侧空支架',[14,6,16,14]],['外置小停放架',[20,8,22,12]]],
   routes:[[10,0,14,2],[8,2,12,17],[8,2,20,3],[18,3,19,17]],
   reserves:[['左前支架上方',[4,6,6,8],3,6],['左后支架上方',[4,12,6,14],3,6],['右前支架上方',[14,6,16,8],3,6],['右后支架上方',[14,12,16,14],3,6],['外置支架上方',[20,8,22,12],3,6]],
   stairs:[],levels:'甲板 Y=4；空支架上沿位于 Y=6',
   notes:'长向开敞整备棚以四道青灰色陶瓦拱肋承托浅拱屋面，中央留五格通道；两边及外侧设置低矮空支架，后端为工具安装墙，不放无人机实体或第二座货柜平台。'},
  {id:'building_04',title:'通信观测塔',w:25,d:21,floorY:4,
   floor:[[2,2,22,19],[10,0,14,1]],gridX:[3,10,12,15,21],gridZ:[3,7,10,16,19],
   columns:[[3,3],[10,3],[3,7],[10,7],[15,10],[21,10],[15,16],[21,16],[3,19],[12,19],[13,12]],
   zones:[['侧置空机房',[4,4,9,6]],['楼梯前接近区',[4,8,14,10]],['外部折返楼梯',[4,11,11,16]],['折返平台 Y=9',[3,17,12,19]],['观察台 Y=14',[13,8,22,17]]],
   routes:[[11,0,14,10],[5,2,14,2],[5,2,7,6],[4,8,14,10]],
   reserves:[['机房设备空间',[8,4,9,6],3],['塔脚维护空间',[16,11,19,14],3],['观察台可用区域',[14,9,17,12],3,14]],
   stairs:[[4,11,6,16,4,9,'south'],[9,11,11,16,9,14,'north']],levels:'甲板 Y=4；折返平台 Y=9；观察台 Y=14',
   upper:{floor:[[8,7,12,10],[13,7,22,17]],zones:[['楼梯到达与连接',[8,7,12,10]],['前部观察区',[13,7,22,12]],['后置天线基架',[17,14,20,16]]],routes:[[9,8,21,10],[14,10,16,16]],reserves:[],levels:'观察台 Y=14；天线基架位于后侧',stairs:[]},
   notes:'侧置空机房与窄塔架分开，三格宽外部折返楼梯经中间平台到达观察台；天线骨架靠后设置，塔脚与主通道分离。天线是静态构筑物。'}
 ];
 function deck(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)){
   const edge=[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz));
   b.set(x,4,z,edge?'polished_andesite':M.floor);
   if(edge||x%6===3||z%6===4)b.box(x,2,z,x,3,z,M.base);
   if(x%6===3&&z%6===4)b.box(x,0,z,x,1,z,M.foot);
  }
  const cx=Math.floor(p.w/2);rect(b,[cx-2,0,cx+2,1],4,M.foot);rect(b,[cx-2,0,cx+2,1],3,M.base);
  for(const [x,z] of p.columns)b.box(x,0,z,x,3,z,M.base);
 }
 const bx=(b,x1,x2,y,z)=>b.box(x1,y,z,x2,y,z,M.beam);
 const bz=(b,x,y,z1,z2)=>b.box(x,y,z1,x,y,z2,M.beam);
 function post(b,x,z,h){b.set(x,4,z,M.foot);b.box(x,5,z,x,h,z,M.beam);}
 function infill(b,r,top){for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++)for(let y=5;y<top;y++)if(b.get(x,y,z)==='air')b.set(x,y,z,M.wall);}
 function shell(b,r,top){const [x,z,a,c]=r;infill(b,[x,z,a,z],top);infill(b,[x,c,a,c],top);infill(b,[x,z,x,c],top);infill(b,[a,z,a,c],top);}
 const opening=(b,r,h=3)=>b.clear(r[0],5,r[1],r[2],4+h,r[3]);
 const window=(b,r,lo=7,hi=8)=>b.box(r[0],lo,r[1],r[2],hi,r[3],M.glass);
 const bars=(b,r,y)=>rect(b,r,y,'iron_bars');
 function edgeRail(b,r,y,gap=()=>false){
  const [x1,z1,x2,z2]=r;
  for(let x=x1;x<=x2;x++)for(const z of [z1,z2])if(!gap(x,z)&&b.get(x,y,z)==='air')b.set(x,y,z,'iron_bars');
  for(let z=z1+1;z<z2;z++)for(const x of [x1,x2])if(!gap(x,z)&&b.get(x,y,z)==='air')b.set(x,y,z,'iron_bars');
 }
 function steps(b,r,openUnder=false){
  const [x1,z1,x2,z2,y1,y2,f]=r;
  for(let n=0;n<=y2-y1;n++){
   const y=y1+n,x=f==='east'?x1+n:x1,z=f==='north'?z2-n:z1+(f==='south'?n:0);
   const endX=f==='east'?x:x2,endZ=f==='east'?z2:z;
   if(!openUnder)b.box(x,4,z,endX,y,endZ,M.foot);
   b.box(x,y,z,endX,y,endZ,stair(f));
   if(openUnder)for(const xx of [x1-1,x2+1]){b.box(xx,y-1,z,xx,y,z,M.beam);b.set(xx,y+1,z,'iron_bars');}
  }
 }
 function warehouse(b,p){
  for(const [x,z] of p.columns)post(b,x,z,z===14?9:15);
  for(const z of [4,10,16,21])bx(b,3,25,15,z);for(const x of [3,8,19,25])bz(b,x,15,4,21);
  for(const z of [14,21])bx(b,3,25,9,z);bz(b,8,9,6,21);bz(b,19,9,14,21);
  shell(b,[3,4,25,21],16);opening(b,[12,4,14,4],4);
  for(const z of [4,21])for(const r of [[4,7],[9,11],[15,18],[20,24]]){window(b,[r[0],z,r[1],z],7,8);window(b,[r[0],z,r[1],z],12,13);}
  for(const x of [3,25])for(const r of [[5,9],[11,15],[17,20]]){window(b,[x,r[0],x,r[1]],7,8);window(b,[x,r[0],x,r[1]],12,13);}
  for(const r of p.upper.floor)rect(b,r,10,M.floor);
  b.clear(10,5,18,16,14,20);steps(b,p.stairs[0]);
  bars(b,[9,14,24,14],11);bars(b,[8,6,8,13],11);bars(b,[4,6,7,6],11);
  bars(b,[10,17,16,17],11);bars(b,[9,18,9,20],11);
  rect(b,[2,3,26,22],16,slab(M.roof));
  // Roof glazing follows the void; there is no unsupported imitation floor.
  rect(b,[10,7,17,12],16,M.glass);
  for(const x of [10,16])bz(b,x,9,2,4);bx(b,10,16,9,2);rect(b,[9,1,17,3],10,slab(M.roof));
  for(const x of [10,16])b.set(x,9,2,M.light);
  b.box(3,10,5,3,10,20,M.trim);b.box(25,10,5,25,10,20,M.trim);
 }
 function optics(b,p){
  for(const [x,z] of p.columns)post(b,x,z,z>=9&&x<=12?12:10);
  bx(b,3,21,10,4);for(const z of [9,17]){bx(b,3,12,12,z);bx(b,12,21,10,z);}
  for(const x of [3,12])bz(b,x,12,9,17);bz(b,21,10,4,17);
  // Room heights intentionally differ; the common vestibule stays low.
  shell(b,[3,4,21,17],11);infill(b,[3,9,3,17],13);infill(b,[3,17,12,17],13);
  infill(b,[12,9,12,17],13);infill(b,[3,9,12,9],13);infill(b,[13,9,20,9],11);
  opening(b,[11,4,13,4]);opening(b,[6,9,8,9]);opening(b,[16,9,18,9]);
  for(const z of [10,14])window(b,[3,z,3,z+2],6,10);
  window(b,[5,17,10,17],6,10);window(b,[21,10,21,12],8,8);window(b,[21,14,21,16],8,8);window(b,[14,17,19,17],8,8);
  window(b,[5,4,8,4],7,8);window(b,[16,4,19,4],7,8);
  rect(b,[2,3,22,8],11,slab(M.roof));rect(b,[13,9,22,18],11,slab(M.roof));
  rect(b,[2,8,12,18],13,slab(M.roof));
  b.box(4,12,9,11,12,9,M.glass);
  for(const x of [10,14])b.set(x,8,4,M.light);
 }
 function rack(b,r){
  const [x1,z1,x2,z2]=r;
  for(const x of [x1,x2])for(const z of [z1,z2])b.set(x,5,z,M.foot);
  for(const z of [z1,z2])rect(b,[x1,z,x2,z],6,slab(M.roof));
 }
 function drones(b,p){
  const profile=x=>10+Math.floor(Math.min(x-2,18-x,6)/2);
  for(const [x,z] of p.columns)post(b,x,z,9);
  for(const x of [3,17])bz(b,x,9,4,18);
  for(let x=2;x<=18;x++)for(let z=3;z<=19;z++){
   const n=Math.min(x-2,18-x),h=profile(x),mat=n<6&&n%2?stair(x<10?'east':'west'):slab(M.roof);
   b.set(x,h,z,mat);
  }
  for(const z of [4,9,14,18])for(let x=3;x<=17;x++)b.box(x,profile(x)-1,z,x,profile(x),z,M.beam);
  infill(b,[3,18,17,18],10);
  for(const r of [[4,6,6,8],[4,12,6,14],[14,6,16,8],[14,12,16,14],[20,8,22,12]])rack(b,r);
  for(const x of [3,17])b.set(x,8,4,M.light);
 }
 function tower(b,p){
  for(const [x,z] of p.columns)post(b,x,z,x===15||x===21||x===13?13:z===19?8:10);
  for(const z of [3,7])bx(b,3,10,10,z);for(const x of [3,10])bz(b,x,10,3,7);
  shell(b,[3,3,10,7],11);opening(b,[5,3,7,3]);window(b,[3,4,3,6],7,8);window(b,[10,4,10,6],7,8);
  rect(b,[2,2,11,8],11,slab(M.roof));
  for(const z of [10,16])bx(b,15,21,13,z);for(const x of [15,21])bz(b,x,13,10,16);
  for(const z of [17,19])bx(b,3,12,8,z);for(const x of [3,12])bz(b,x,8,17,19);
  rect(b,[3,17,12,19],9,M.floor);
  for(const r of p.upper.floor)rect(b,r,14,M.floor);
  bx(b,8,21,13,8);bz(b,13,13,8,16);
  steps(b,p.stairs[0],true);steps(b,p.stairs[1],true);
  edgeRail(b,[3,17,12,19],10,(x,z)=>z===17&&(x>=4&&x<=6||x>=9&&x<=11));
  edgeRail(b,[13,7,22,17],15,(x,z)=>x===13&&z>=8&&z<=10);
  bars(b,[8,7,12,7],15);bars(b,[8,8,8,10],15);
  // Rear antenna base and lattice are structural shapes, with no functional electronics.
  rect(b,[17,14,20,16],15,M.foot);
  for(const x of [17,20])for(const z of [14,16])b.box(x,16,z,x,22,z,'iron_bars');
  for(const y of [18,22]){
   for(const z of [14,16])b.box(17,y,z,20,y,z,M.trim);
   for(const x of [17,20])b.box(x,y,14,x,y,16,M.trim);
  }
  b.box(18,16,15,18,26,15,M.foot);b.box(15,24,15,21,24,15,M.trim);
  for(const x of [15,21])b.box(x,23,15,x,25,15,'iron_bars');
  b.set(4,9,3,M.light);b.set(8,9,3,M.light);
 }
 function connections(b){
  const dirs={north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]};
  for(const [key,block] of [...b.blocks])if(block==='iron_bars'){
   const [x,y,z]=key.split(',').map(Number);
   b.set(x,y,z,`iron_bars[${Object.entries(dirs).map(([d,[dx,dz]])=>`${d}=${b.get(x+dx,y,z+dz)!=='air'}`).join(',')},waterlogged=false]`);
  }
 }
 function guard(b,p){
  const r=p.floor[0],cx=Math.floor(p.w/2);
  edgeRail(b,r,5,(x,z)=>z===r[1]&&x>=cx-2&&x<=cx+2||p.id==='building_04'&&z===2&&x>=5&&x<=14);
 }
 const builders={building_01:warehouse,building_02:optics,building_03:drones,building_04:tower};
 return plans.map(p=>{
  const b=new Building(p.id,p.title,p.w,p.d,p.notes);b.plan=p;b.floorY=4;b.floorDescription=p.levels;
  deck(b,p);builders[p.id](b,p);guard(b,p);connections(b);
  for(const [label,r,h,level] of p.reserves){const y=level??4;b.reserved.push({label,min:[r[0],y+1,r[1]],max:[r[2],y+h,r[3]]});}
  // One limited check of named circulation, reservations and stair headroom.
  const check=(r,y)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
   if(b.get(x,y,z)==='air')throw Error(`${p.id}: missing route floor ${x},${y},${z}`);
   for(let h=1;h<=2;h++)if(b.get(x,y+h,z)!=='air')throw Error(`${p.id}: obstructed route ${x},${y+h},${z}`);
  }};
  for(const r of p.routes)check(r,4);
  if(p.upper)for(const r of p.upper.routes)check(r,p.id==='building_01'?10:14);
  for(const r of p.stairs){const [x1,z1,x2,z2,y1,y2,f]=r;for(let n=0;n<=y2-y1;n++){
   const x=f==='east'?x1+n:x1,z=f==='north'?z2-n:z1+(f==='south'?n:0);
   check([x,z,f==='east'?x:x2,f==='east'?z2:z],y1+n);
  }}
  for(const a of b.reserved)for(let x=a.min[0];x<=a.max[0];x++)for(let z=a.min[2];z<=a.max[2];z++)for(let y=a.min[1];y<=a.max[1];y++)if(b.get(x,y,z)!=='air')throw Error(`${p.id}: blocked ${a.label} ${x},${y},${z}`);
  return b;
 });
};
