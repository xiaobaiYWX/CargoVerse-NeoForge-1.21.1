// Security Works structural templates, based on the per-building design documents.
// Shared cargo handling stays in one separate common template.
module.exports=({Building},station)=>{
 const M={base:'deepslate_bricks',beam:'polished_deepslate',post:'polished_andesite',wall:'light_gray_concrete',white:'white_concrete',blue:'blue_concrete',floor:'smooth_stone',glass:'light_blue_stained_glass'};
 const slab=(n,type='bottom')=>`${n}_slab[type=${type},waterlogged=false]`;
 const stair=(n,f)=>`${n}_stairs[facing=${f},half=bottom,shape=straight,waterlogged=false]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const perimeter=(xs,zs)=>xs.flatMap(x=>zs.filter(z=>x===xs[0]||x===xs.at(-1)||z===zs[0]||z===zs.at(-1)).map(z=>[x,z]));
 const plans=[
  {id:'building_01',title:'安防系统展示墙',w:29,d:25,floorY:4,
   floor:[[1,1,27,23]],gridX:[3,8,13,18,22,26],gridZ:[5,13,19,21,22],
   columns:[[3,19],[8,19],[13,19],[18,19],[3,22],[8,22],[13,22],[17,22],...perimeter([18,22,26],[5,13,21])],
   zones:[['前部营业入口',[3,1,25,4]],['墙前观察与通行',[7,5,16,17]],['值班营业前厅',[19,6,25,12]],['后部空值守室',[19,14,25,20]],['样板墙／高位检修廊',[3,18,17,22]]],
   routes:[[12,0,16,17],[12,2,23,4],[21,4,23,20]],
   reserves:[['唯一主信息柜',[19,7,20,9],3],['仓库查询终端',[24,7,25,9],3],['墙前设备安装预留',[8,16,16,17],3]],
   stairs:[[3,12,5,17,4,9]],levels:'甲板 Y=4；样板墙检修廊 Y=9',
   notes:'分段样板墙与蓝白值班屋形成折角，墙前保持连续通路；三格宽楼梯连接墙后检修廊。营业前厅和后部值守室分隔，终端仅留安装空间。'},
  {id:'building_02',title:'预制工事装配场',w:25,d:21,floorY:4,
   floor:[[1,1,23,19]],gridX:[3,9,15,21],gridZ:[5,10,14,18],
   columns:[[3,5],[9,5],[3,10],[9,10],[15,9],[21,9],...[3,9,15,21].flatMap(x=>[14,18].map(z=>[x,z]))],
   zones:[['掩体主体样件',[3,5,9,10]],['五格观察通道',[10,1,14,18]],['预制墙主体样件',[15,9,21,10]],['后部低构件棚',[3,14,21,18]]],
   routes:[[10,0,14,18],[3,11,21,13]],reserves:[['小构件空放置区',[4,15,8,17],3],['后棚空作业区',[16,15,20,17],3]],stairs:[],levels:'甲板 Y=4；掩体内净高 3 格',
   notes:'露天院落中错位布置可进入的掩体空壳与一段预制墙，中央留五格观察通道；后方是独立低棚，不设置货柜泊位。'},
  {id:'building_03',title:'巡逻艇检修泊位',w:25,d:21,floorY:4,
   floor:[[1,1,23,19]],gridX:[3,8,16,21],gridZ:[5,7,11,15,17],
   columns:[3,21].flatMap(x=>[5,11,17].map(z=>[x,z])),
   zones:[['前部检修入口',[4,1,20,4]],['空艇架与架下通道',[8,7,16,15]],['左侧高位检修廊',[4,7,6,16]],['右侧地面维护带',[18,6,20,16]],['后部连通带',[4,16,20,17]]],
   routes:[[10,0,14,17],[10,2,20,4],[18,3,20,17]],reserves:[['艇体布置空间',[8,7,16,15],3,6],['维护设备空位',[18,8,20,10],3]],
   stairs:[[4,4,6,6,4,6]],levels:'甲板 Y=4；检修廊及艇架上沿 Y=6',
   notes:'横向单坡大棚下保留空艇架，双纵梁之间可通行；左侧升高两格的检修廊由三格宽台阶接入。艇艏朝北，面向站外；不是第二座货柜平台。'},
  {id:'building_04',title:'污染材料返运间',w:25,d:21,floorY:4,
   floor:[[1,1,23,19]],gridX:[3,9,15,21],gridZ:[4,11,18],
   columns:perimeter([3,9,15,21],[4,11,18]),
   zones:[['入口缓冲前室',[4,5,20,8]],['污染材料空仓',[4,10,14,17]],['清洁器材隔间',[16,10,20,17]]],
   routes:[[10,0,12,17],[5,6,19,8],[10,12,23,14]],reserves:[['污染材料布置区',[5,11,8,16],3],['清洁器材布置区',[17,15,19,16],3]],
   stairs:[],levels:'甲板与各隔间地面 Y=4',
   notes:'低矮封闭仓设置格栅前室，后部实墙分开污染材料与清洁器材；三格门洞保持通行，侧门通向人员路。仓内不放容器或工艺设备。'}
 ];
 const shared={id:'shared_cargo_platform',title:'共用收发货平台',w:43,d:35,floorY:4,
  floor:[[3,1,39,34],[1,3,41,32]],gridX:[4,12,20,28,33,40],gridZ:[4,12,16,20,28,32],
  columns:[[33,4],[40,4],[40,16],[33,28],[40,28]],
  zones:[['收发共用作业面',[4,4,28,28]],['装载设备预留',[34,6,39,12]],['卸载设备预留',[34,20,39,26]],['右侧人员通道',[30,5,32,29]],['后侧交接通道',[4,30,38,34]]],
  routes:[[30,5,32,33],[4,30,38,32],[34,30,38,34]],
  reserves:[['共用作业面上方净空',[4,4,28,28],20],['装载设备预留',[34,6,39,12],5],['卸载设备预留',[34,20,39,26],5]],
  marker:[4,4,28,28],stairs:[],levels:'甲板 Y=4；梁架与支点 Y=0…3；后侧 +Z 接口',
  notes:'25×25格共用作业面保留齐平H标识，右侧分别预留装载与卸载设备；人员经右侧通道绕行至后侧五格接口。作业面上方预留20格净空。'};
 function deck(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)){
   const edge=[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz));
   b.set(x,4,z,edge?M.beam:M.floor);
   if(edge||x%7===3||z%7===4)b.box(x,2,z,x,3,z,M.base);
   if(x%7===3&&z%7===4)b.box(x,0,z,x,1,z,M.post);
  }
  // Bridge mouth shares the working level, rather than inventing a local ground level.
  if(p.id!=='shared_cargo_platform'){
   const cx=Math.floor(p.w/2);rect(b,[cx-2,0,cx+2,0],4,M.beam);rect(b,[cx-2,0,cx+2,0],3,M.base);
  }
  for(const [x,z] of p.columns)b.box(x,0,z,x,3,z,M.base);
 }
 function post(b,x,z,top){b.box(x,4,z,x,5,z,M.beam);b.box(x,6,z,x,top,z,M.post);}
 const bx=(b,x1,x2,y,z)=>b.box(x1,y,z,x2,y,z,M.beam);
 const bz=(b,x,y,z1,z2)=>b.box(x,y,z1,x,y,z2,M.beam);
 function infill(b,x1,z1,x2,z2,top,mat=M.wall){
  for(let y=5;y<top;y++)for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)if(b.get(x,y,z)==='air')b.set(x,y,z,y===5?M.beam:mat);
 }
 function walls(b,r,top){const [a,c,e,f]=r;infill(b,a,c,e,c,top);infill(b,a,f,e,f,top);infill(b,a,c,a,f,top);infill(b,e,c,e,f,top);}
 function opening(b,r,h=3){b.clear(r[0],5,r[1],r[2],4+h,r[3]);}
 function window(b,r,y1=7,y2=8){b.box(r[0],y1,r[1],r[2],y2,r[3],M.glass);}
 function bars(b,r,y){rect(b,r,y,'iron_bars');}
 function guard(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  const cx=Math.floor(p.w/2);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)&&[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz))){
   if(p.id==='shared_cargo_platform'){
    if(z===1&&x>=4&&x<=28||z===34&&x>=34&&x<=38)continue;
   }else if(z===1&&x>=cx-2&&x<=cx+2||p.id==='building_04'&&x===23&&z>=12&&z<=14)continue;
   if(b.get(x,5,z)==='air')b.set(x,5,z,'iron_bars');
  }
 }
 function steps(b,x1,x2,z1,rise){
  for(let n=0;n<=rise;n++){
   b.box(x1,4,z1+n,x2,4+n,z1+n,M.beam);
   b.box(x1,4+n,z1+n,x2,4+n,z1+n,stair('polished_andesite','south'));
   for(const x of [x1-1,x2+1]){b.set(x,4+n,z1+n,M.beam);b.set(x,5+n,z1+n,'iron_bars');}
  }
 }
 function office(b,p){
  for(const [x,z] of p.columns)post(b,x,z,x>=18&&z<=21?10:8);
  for(const z of [5,13,21])bx(b,18,26,10,z);for(const x of [18,26])bz(b,x,10,5,21);
  for(const z of [19,22])bx(b,3,18,8,z);for(const x of [3,8,13,17])bz(b,x,8,18,22);
  walls(b,[18,5,26,21],10);infill(b,19,13,25,13,10);
  opening(b,[21,5,23,5]);opening(b,[21,13,23,13]);opening(b,[21,21,23,21]);
  window(b,[19,5,20,5]);window(b,[24,5,25,5]);window(b,[26,7,26,10]);window(b,[26,15,26,18]);
  window(b,[18,7,18,10]);
  for(const z of [5,21])b.box(19,9,z,25,9,z,M.blue);
  for(const x of [18,26])b.box(x,9,6,x,9,20,M.blue);
  // Three structurally framed blank sample bays, ready for later equipment installation.
  for(const [a,c] of [[4,7],[9,12],[14,17]]){b.box(a,5,19,c,8,19,M.wall);b.box(a,7,19,c,7,19,M.white);}
  rect(b,[3,18,17,22],9,M.floor);bars(b,[3,18,17,18],10);bars(b,[3,22,17,22],10);bars(b,[17,18,17,22],10);
  b.clear(3,10,18,5,10,18);steps(b,3,5,12,5);
  rect(b,[17,4,27,22],11,slab('smooth_stone'));
  rect(b,[20,8,24,17],11,M.glass);
  bx(b,20,24,8,3);for(const x of [20,24])bz(b,x,8,3,5);rect(b,[19,2,25,4],9,slab('smooth_stone'));
  b.set(20,8,3,'sea_lantern');b.set(24,8,3,'sea_lantern');
 }
 function yard(b,p){
  for(const [x,z] of p.columns)post(b,x,z,z>=14?9:8);
  walls(b,[3,5,9,10],8);opening(b,[5,5,7,5]);window(b,[3,7,3,8],6,6);
  for(const z of [5,10])bx(b,3,9,8,z);for(const x of [3,9])bz(b,x,8,5,10);
  rect(b,[2,4,10,10],9,slab('deepslate_brick'));
  b.box(15,5,9,21,7,10,M.wall);b.box(16,6,9,20,6,9,M.white);bx(b,15,21,8,9);
  for(const z of [14,18])bx(b,3,21,9,z);for(const x of [3,9,15,21])bz(b,x,9,14,18);
  rect(b,[2,13,22,19],10,slab('smooth_stone'));
  for(let x=15;x<=21;x++)b.set(x,4,8,x%2?'yellow_concrete':'black_concrete');
 }
 function patrol(b,p){
  const roofY=x=>11+Math.floor((x-2)/7);
  for(const [x,z] of p.columns)post(b,x,z,roofY(x)-1);
  for(const x of [3,9,15,21])bz(b,x,roofY(x)-1,5,17);
  for(const z of [5,11,17])for(let x=3;x<=21;x++)b.set(x,roofY(x)-1,z,M.beam);
  // Side screens protect the service lanes; the central bay remains clear.
  for(const x of [3,21]){infill(b,x,6,x,16,7);for(const z of [6,12])b.box(x,7,z,x,8,z+3,'iron_bars');}
  infill(b,3,18,21,18,10);
  for(const x of [8,16]){
   for(const z of [7,11,15])b.set(x,5,z,M.beam);
   b.box(x,6,7,x,6,15,M.post);
  }
  for(const x of [4,6])for(const z of [7,11,16])b.set(x,5,z,M.beam);
  rect(b,[4,7,6,16],6,M.floor);steps(b,4,6,4,2);
  bars(b,[7,7,7,16],7);b.set(7,6,7,M.beam);b.set(7,6,16,M.beam);
  for(let z=7;z<=15;z++)for(const x of [7,17])b.set(x,4,z,z%2?'yellow_concrete':'black_concrete');
  for(let x=2;x<=22;x++)for(let z=4;z<=19;z++)b.set(x,roofY(x),z,(x-2)%7===6?stair('stone_brick','east'):slab('stone_brick'));
  b.set(3,9,5,'sea_lantern');b.set(21,9,5,'sea_lantern');
 }
 function returns(b,p){
  for(const [x,z] of p.columns)post(b,x,z,10);
  for(const z of [4,11,18])bx(b,3,21,10,z);for(const x of [3,9,15,21])bz(b,x,10,4,18);
  walls(b,[3,4,21,18],10);
  b.box(4,5,9,20,9,9,'iron_bars');infill(b,15,10,15,17,10);
  opening(b,[10,4,12,4]);opening(b,[10,9,12,9]);opening(b,[15,12,15,14]);opening(b,[21,12,21,14]);
  for(const x of [3,21]){window(b,[x,6,x,7],8,8);window(b,[x,15,x,16],8,8);}
  window(b,[5,18,7,18],8,8);window(b,[17,18,19,18],8,8);
  for(const z of [4,18])b.box(4,9,z,20,9,z,M.blue);
  rect(b,[2,3,22,19],11,slab('smooth_stone'));
  for(const x of [9,13])b.set(x,4,8,'yellow_concrete');b.set(9,8,3,'sea_lantern');b.set(13,8,3,'sea_lantern');
  bx(b,9,13,9,3);rect(b,[8,2,14,3],10,slab('smooth_stone'));
 }
 function platform(b,p){
  for(const [x,z] of p.columns)post(b,x,z,10);
  for(const z of [4,16,28])bx(b,33,40,10,z);for(const x of [33,40])bz(b,x,10,4,28);
  rect(b,[32,3,41,29],11,slab('smooth_stone'));
  for(let x=4;x<=28;x++)for(const z of [4,28])b.set(x,4,z,M.white);
  for(let z=4;z<=28;z++)for(const x of [4,28])b.set(x,4,z,M.white);
  const cx=16,cz=16;
  for(const r of [[cx-4,cz-5,cx-3,cz+5],[cx+3,cz-5,cx+4,cz+5],[cx-2,cz-1,cx+2,cz+1]])rect(b,r,4,M.white);
  for(const z of [5,13,19,27])for(let x=34;x<=39;x++)b.set(x,4,z,x%2?'yellow_concrete':'black_concrete');
  for(const z of [6,26]){b.set(2,4,z,'sea_lantern');b.set(40,4,z,'sea_lantern');}
 }
 function connections(b){
  const dirs={north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]};
  for(const [key,block] of [...b.blocks])if(block==='iron_bars'){
   const [x,y,z]=key.split(',').map(Number);
   const props=Object.entries(dirs).map(([d,[dx,dz]])=>`${d}=${b.get(x+dx,y,z+dz)!=='air'}`);
   b.set(x,y,z,`iron_bars[${props.join(',')},waterlogged=false]`);
  }
 }
 const builders={building_01:office,building_02:yard,building_03:patrol,building_04:returns,shared_cargo_platform:platform};
 return (station==='shared_cargo_platform'?[shared]:plans).map(p=>{
  const b=new Building(p.id,p.title,p.w,p.d,p.notes);b.plan=p;b.floorY=4;b.floorDescription=p.levels;
  if(p.id==='shared_cargo_platform')b.entrance='south (+Z), personnel bridge; north (-Z), open approach';
  deck(b,p);builders[p.id](b,p);guard(b,p);connections(b);
  for(const [label,r,h,level] of p.reserves){const y=level??4;b.reserved.push({label,min:[r[0],y+1,r[1]],max:[r[2],y+h,r[3]]});}
  // One focused construction check, limited to declared circulation and equipment spaces.
  for(const r of p.routes)for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
   if(b.get(x,4,z)==='air')throw Error(`${p.id}: missing route floor ${x},${z}`);
   for(const y of [5,6])if(b.get(x,y,z)!=='air')throw Error(`${p.id}: obstructed route ${x},${y},${z}`);
  }
  for(const area of b.reserved)for(let x=area.min[0];x<=area.max[0];x++)for(let z=area.min[2];z<=area.max[2];z++)for(let y=area.min[1];y<=area.max[1];y++)if(b.get(x,y,z)!=='air')throw Error(`${p.id}: obstructed reserve ${area.label} ${x},${y},${z}`);
  return b;
 });
};
