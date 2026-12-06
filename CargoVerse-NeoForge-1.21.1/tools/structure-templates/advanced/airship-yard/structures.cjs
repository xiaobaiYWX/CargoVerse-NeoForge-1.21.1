// Advanced image-first case: reference.png panels 01–04, then explicit plans and frames.
module.exports=({Building})=>{
 const M={base:'stone_bricks',post:'polished_andesite',beam:'polished_deepslate',wall:'white_terracotta',color:'cyan_terracotta',floor:'smooth_stone',glass:'light_gray_stained_glass',light:'lantern[hanging=true,waterlogged=false]'};
 const slab=(n,t='bottom')=>`${n}_slab[type=${t},waterlogged=false]`;
 const stair=(f,half='bottom')=>`polished_andesite_stairs[facing=${f},half=${half},shape=straight,waterlogged=false]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const ring=(b,r,y,m,gap=()=>false)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++)if((x===r[0]||x===r[2]||z===r[1]||z===r[3])&&!gap(x,z))b.set(x,y,z,m);};
 const perimeter=(xs,zs)=>xs.flatMap(x=>zs.filter(z=>x===xs[0]||x===xs.at(-1)||z===zs[0]||z===zs.at(-1)).map(z=>[x,z]));
 const plans=[
  {id:'building_01',title:'飞艇总装坞',w:33,d:39,floorY:4,floor:[[1,1,31,37],[3,0,9,0],[14,0,20,0]],
   gridX:[3,9,23,29],gridZ:[4,11,18,25,32],columns:[3,9,23,29].flatMap(x=>[4,11,18,25,32].map(z=>[x,z])),
   zones:[['前端接待间',[3,3,9,9]],['左侧高架廊',[3,10,9,32]],['露天龙骨整备区',[14,12,18,28]],['中央右侧主路',[19,2,21,30]],['右侧高架廊',[23,3,29,32]],['后端横向工房',[3,32,29,36]],['检修楼梯',[10,8,12,15]]],
   routes:[[5,0,7,8],[10,2,21,6],[8,6,12,7],[19,2,21,30],[11,20,13,30],[11,29,22,31],[15,31,17,35],[5,34,27,35]],
   reserves:[['唯一主信息柜',[4,4,4,5],3],['仓库查询终端',[8,4,8,5],3],['龙骨支架上方',[15,18,17,26],5,6],['后工房设备位',[5,33,9,33],3]],
   stairs:[[10,8,12,15,4,11,'south']],levels:'甲板 Y=4；两翼检修廊及后部连接面 Y=11；外侧桁架向后升高',
   upper:{floor:[[3,3,9,32],[23,3,29,32],[3,29,29,37],[9,16,13,19]],zones:[['左检修廊',[4,4,8,31]],['右检修廊',[24,4,28,31]],['后端连接步道',[4,30,28,36]],['楼梯落点',[9,16,13,19]]],routes:[[5,5,7,34],[25,5,27,34],[5,31,27,33],[7,16,12,18]],reserves:[],stairs:[],levels:'上层 Y=11；跨坞连接仅位于后端，前部与中部不封顶'},
   notes:'露天 U 形长轴船坞由两翼渐高桁架、侧向检修廊和后工房围合；入口不封门头，左前接待间独立到达，中央仅设置低矮空龙骨托架。'},
  {id:'building_02',title:'推进检修棚',w:25,d:25,floorY:4,floor:[[1,1,23,23],[10,0,14,0]],
   gridX:[3,12,21],gridZ:[4,10,16,21],columns:[3,21].flatMap(x=>[4,10,16,21].map(z=>[x,z])),
   zones:[['五格检修主路',[10,1,14,20]],['左侧立式空架',[5,9,8,17]],['右侧空基台',[17,11,19,17]],['侧向大件通路',[4,6,22,8]],['后部高窗墙',[3,21,21,21]]],
   routes:[[10,0,14,20],[4,6,23,8],[15,9,16,20],[5,19,19,20]],
   reserves:[['左前架内空位',[6,10,7,10],4,5],['左后架内空位',[6,16,7,16],4,5],['发动机基台上方',[17,11,19,17],4,5]],stairs:[],levels:'甲板 Y=4；基台 Y=5；单坡屋面从前 Y=12 向后升至 Y=18',
   notes:'后高前低的单坡屋面由分跨门架支承，正面与侧检修口敞开；立式构件架和侧基台保持空置，中央五格主路连续。'},
  {id:'building_03',title:'航电检查室',w:25,d:23,floorY:4,floor:[[1,1,23,21],[10,0,14,0]],
   gridX:[3,8,12,17],gridZ:[5,12,20],columns:perimeter([3,8,12,17],[5,12,20]).concat([[22,20]]),
   zones:[['前部验收室',[4,6,16,11]],['后部仪器间',[4,13,16,19]],['入口缓冲坪',[7,2,14,4]],['右后外梯',[19,10,21,16]],['上层落点 Y=10',[18,17,22,20]]],
   routes:[[10,0,14,2],[9,2,11,19],[5,8,15,10],[5,15,15,17],[11,2,21,3],[19,3,21,9]],
   reserves:[['验收设备预留',[5,6,7,7],3],['仪器柜预留',[13,13,15,14],3]],stairs:[[19,10,21,16,4,10,'south']],levels:'首层 Y=4；观察廊及前侧阳台 Y=10；右后外梯连接两层',
   upper:{floor:[[2,1,18,21],[18,17,22,20]],zones:[['上层观察廊',[4,6,16,19]],['前侧观测阳台',[3,2,17,4]],['楼梯落点',[18,17,22,20]]],routes:[[9,2,11,19],[5,7,15,9],[9,17,21,19]],reserves:[],stairs:[],levels:'上层 Y=10；前侧窗带及阳台朝向 -Z'},
   notes:'双层航电房首层分验收室与仪器间，上层为有前侧窗带和阳台的观察廊；三格宽外梯位于右后侧，楼梯落点直接接入上层。'},
  {id:'building_04',title:'港区作业场',w:33,d:25,floorY:4,floor:[[1,1,27,23],[28,11,31,15],[14,0,18,0]],
   gridX:[3,9,11,18,25,31],gridZ:[4,10,17,21,22],columns:[[3,4],[9,4],[3,10],[9,10],[3,17],[9,17],[3,21],[9,21],...[11,18,25].flatMap(x=>[17,22].map(z=>[x,z])),[31,11],[31,15]],
   zones:[['高窗地勤房',[3,4,9,21]],['前侧转运空院',[10,3,25,15]],['后侧车位棚',[11,17,25,22]],['第一空车位',[12,18,16,21]],['第二空车位',[20,18,24,21]],['侧向检修挑台',[28,11,31,15]]],
   routes:[[14,0,18,16],[6,7,18,9],[5,7,7,20],[10,12,30,14],[12,15,24,16]],
   reserves:[['地勤设备预留',[4,5,7,6],3],['牵引车空位一',[12,18,16,21],4],['牵引车空位二',[20,18,24,21],4]],stairs:[],levels:'甲板与检修挑台 Y=4；地勤房为单层高窗空间；车位棚保持低矮',
   notes:'高窗地勤房与后侧低棚围成 L 形空院，后部两处车位留空；侧挑台由下方支点承托，仅作检修步道，不增加货柜装卸平台。'}
 ];
 function deck(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)){
   const boundary=[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz));
   b.set(x,4,z,boundary?M.post:M.floor);
   if(boundary||x%6===3||z%7===4)b.box(x,2,z,x,3,z,M.base);
   if(x%6===3&&z%7===4)b.box(x,0,z,x,1,z,M.beam);
  }
  for(const [x,z] of p.columns)b.box(x,0,z,x,3,z,M.base);
 }
 function wall(b,r,top){for(let y=5;y<top;y++)rect(b,r,y,y===5?M.base:y===8?M.color:M.wall);}
 function room(b,r,top){wall(b,[r[0],r[1],r[2],r[1]],top);wall(b,[r[0],r[3],r[2],r[3]],top);wall(b,[r[0],r[1],r[0],r[3]],top);wall(b,[r[2],r[1],r[2],r[3]],top);}
 const opening=(b,r,y=5,h=3)=>b.clear(r[0],y,r[1],r[2],y+h-1,r[3]);
 const window=(b,r,y=7,h=2)=>b.box(r[0],y,r[1],r[2],y+h-1,r[3],M.glass);
 function post(b,x,z,h){b.box(x,5,z,x,h,z,M.post);b.set(x,5,z,M.base);b.set(x,8,z,M.color);}
 const bx=(b,x1,x2,y,z)=>b.box(x1,y,z,x2,y,z,M.beam);
 const bz=(b,x,y,z1,z2)=>b.box(x,y,z1,x,y,z2,M.beam);
 function canopy(b,c,z,y){rect(b,[c-3,z-1,c+3,z],y,slab(M.post));for(const x of [c-3,c+3]){b.set(x,y-1,z,stair(x<c?'east':'west','top'));b.set(x,y-2,z,M.light);}}
 function steps(b,r){
  const [x1,z1,x2,z2,y1,y2]=r;
  for(let n=0;n<=y2-y1;n++){
   const y=y1+n,z=z1+n;b.box(x1,3,z,x2,y,z,M.base);b.box(x1,y,z,x2,y,z,stair('south'));
   for(const x of [x1-1,x2+1]){b.box(x,y-1,z,x,y,z,M.beam);b.set(x,y+1,z,'iron_bars');}
  }
 }
 function dock(b,p){
  room(b,[3,3,9,9],11);opening(b,[5,3,7,3]);opening(b,[9,6,9,8]);
  window(b,[3,5,3,7]);window(b,[9,4,9,5]);canopy(b,6,2,9);
  room(b,[3,32,29,36],11);opening(b,[15,32,17,32]);
  for(const z of [32,36])for(const x of [5,11,21,25])window(b,[x,z,x+2,z],7,2);
  for(const [x,z] of p.columns)post(b,x,z,10);
  for(const x of [3,9,23,29])bz(b,x,10,3,36);
  for(const z of [4,11,18,25,32]){bx(b,3,9,10,z);bx(b,23,29,10,z);}
  for(const r of p.upper.floor)rect(b,r,11,M.floor);
  for(const x of [3,29]){
   bz(b,x,12,3,36);
   for(const z of [4,11,18,25,32])b.box(x,12,z,x,15+Math.floor((z-4)*8/28),z,M.beam);
   for(let z=4;z<=32;z++){const h=15+Math.floor((z-4)*8/28);b.set(x,h,z,M.beam);b.set(x,h+1,z,slab(M.beam));}
   for(const start of [4,11,18,25]){
    const endHeight=15+Math.floor((start+7-4)*8/28);
    for(let i=1;i<7;i++){
     const lo=12+Math.floor((i-1)*(endHeight-12)/7),hi=12+Math.floor(i*(endHeight-12)/7);
     b.box(x,lo,start+i,x,hi,start+i,M.beam);
    }
   }
  }
  for(const x of [9,23])bz(b,x,12,3,28);
  // Inner rails are open at the left stair landing; the middle of the dock stays open to sky.
  b.clear(9,12,16,9,12,18);
  for(const r of [[3,3,9,3],[23,3,29,3],[10,29,22,29],[3,37,29,37]])rect(b,r,12,'iron_bars');
  for(const x of [3,29])bz(b,x,12,32,37);
  steps(b,p.stairs[0]);
  for(const x of [10,13])b.box(x,0,19,x,10,19,M.beam);
  rect(b,[9,16,13,19],11,M.floor);
  rect(b,[13,16,13,19],12,'iron_bars');rect(b,[10,19,12,19],12,'iron_bars');
  opening(b,[9,16,9,18],12,2);
  // A low open keel cradle, with no ship or valuable parts supplied.
  for(const x of [15,17])for(const z of [18,24])b.set(x,5,z,M.post);
  for(const x of [15,17])bz(b,x,6,17,27);
  for(const z of [18,24])bx(b,15,17,6,z);
  for(const x of [3,29])for(const z of [11,25]){b.set(x,9,z+1,M.light);b.set(x,10,z+1,M.beam);}
 }
 function propulsion(b,p){
  const roofY=z=>12+Math.floor((z-3)/3);
  wall(b,[3,21,21,21],18);
  for(const [x,z] of p.columns){post(b,x,z,roofY(z)-1);b.box(x-1,5,z,x+1,5,z,M.base);}
  for(const z of [4,10,16,21]){
   const h=roofY(z)-1;bx(b,3,21,h,z);
   for(let k=1;k<=3;k++){b.set(3+k,h-k,z,M.beam);b.set(21-k,h-k,z,M.beam);}
  }
  for(let z=3;z<=22;z++){
   const h=roofY(z);b.box(2,h-1,z,22,h-1,z,M.post);b.box(2,h,z,22,h,z,slab(M.post));
   for(const x of [3,21])b.set(x,h-2,z,M.beam);
  }
  for(const r of [[5,21,10,21],[14,21,19,21]])window(b,r,14,3);
  for(const z of [10,16]){
   for(const x of [5,8])b.box(x,5,z,x,10,z,M.beam);
   bx(b,5,8,5,z);bx(b,5,8,10,z);
  }
  rect(b,[17,11,19,17],5,M.post);
  for(const x of [5,19])b.set(x,10,4,M.light);
  for(const x of [9,15])for(let z=4;z<=20;z++)b.set(x,4,z,M.color);
 }
 function avionics(b,p){
  room(b,[3,5,17,20],16);wall(b,[4,12,16,12],10);
  for(const [x,z] of p.columns)if(x<19)post(b,x,z,15);
  opening(b,[9,5,11,5]);opening(b,[9,12,11,12]);
  for(const r of [[4,5,6,5],[14,5,16,5],[3,7,3,10],[17,7,17,10],[3,14,3,17],[17,14,17,16]])window(b,r,7,2);
  rect(b,[2,1,18,21],10,M.floor);
  for(const x of [3,8,12,17]){b.set(x,9,4,stair('south','top'));b.set(x,9,3,stair('south','top'));}
  bx(b,3,17,9,3);
  for(const r of [[4,5,7,5],[9,5,11,5],[13,5,16,5],[3,6,3,11],[17,6,17,11],[3,13,3,19],[5,20,8,20],[12,20,15,20]])window(b,r,12,3);
  opening(b,[9,5,11,5],11,3);opening(b,[17,17,17,19],11,3);
  ring(b,[2,1,18,21],11,'iron_bars',(x,z)=>x===18&&z>=17&&z<=19);
  rect(b,[2,4,18,21],16,M.post);ring(b,[3,5,17,20],17,M.color);
  rect(b,[4,6,16,19],17,slab(M.post));
  canopy(b,10,4,9);
  steps(b,p.stairs[0]);
  rect(b,[18,17,22,20],10,M.floor);
  for(const x of [19,22])b.box(x,0,20,x,9,20,M.beam);
  ring(b,[18,17,22,20],11,'iron_bars',(x,z)=>x===18&&z<=19||z===17&&x>=19&&x<=21);
  b.clear(18,11,17,18,13,19);
 }
 function yard(b,p){
  room(b,[3,4,9,21],14);wall(b,[4,14,8,14],14);opening(b,[9,7,9,9]);opening(b,[5,14,7,14]);
  for(const [x,z] of p.columns)if(x===3||x===9)post(b,x,z,13);
  for(const z of [6,11,17]){window(b,[3,z,3,z+1],7,2);window(b,[9,z,9,z+1],7,2);}
  for(const x of [3,9])for(const z of [5,11,18])window(b,[x,z,x,z+1],11,2);
  rect(b,[2,3,10,22],14,M.post);ring(b,[2,3,10,22],15,slab(M.post));
  for(const x of [11,18,25])for(const z of [17,22])post(b,x,z,10);
  for(const z of [17,22])bx(b,11,25,10,z);
  for(const x of [11,18,25])bz(b,x,10,17,22);
  rect(b,[10,16,26,23],11,M.post);rect(b,[11,17,25,22],12,slab(M.post));
  b.box(11,11,16,25,11,16,M.color);
  for(const x of [11,18,25])b.set(x,9,17,M.light);
  // Side finger is a supported maintenance walk, never a second cargo pad.
  for(const z of [11,15]){bx(b,27,31,3,z);b.box(31,0,z,31,3,z,M.beam);}
  for(const x of [13,23])for(let z=5;z<=15;z++)b.set(x,4,z,M.color);
 }
 const builders={building_01:dock,building_02:propulsion,building_03:avionics,building_04:yard};
 return plans.map(p=>{
  const b=new Building(p.id,p.title,p.w,p.d,p.notes);b.plan=p;b.floorY=4;b.floorDescription=p.levels;
  deck(b,p);builders[p.id](b,p);
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)&&b.get(x,5,z)==='air'&&[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz))){
   const front=z<=1&&(p.id==='building_01'?(x>=3&&x<=9||x>=10&&x<=22):p.id==='building_04'?x>=14&&x<=18:x>=10&&x<=14);
   const side=p.id==='building_02'&&x===23&&z>=6&&z<=8;
   if(!front&&!side)b.set(x,5,z,'iron_bars');
  }
  for(const [key,value] of [...b.blocks])if(value==='iron_bars'){
   const [x,y,z]=key.split(',').map(Number);
   b.set(x,y,z,`iron_bars[${Object.entries({north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]}).map(([s,[dx,dz]])=>`${s}=${b.get(x+dx,y,z+dz)!=='air'}`).join(',')},waterlogged=false]`);
  }
  for(const [label,r,h,level] of p.reserves){const y=level??4;b.reserved.push({label,min:[r[0],y+1,r[1]],max:[r[2],y+h,r[3]]});}
  const route=(r,y)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
   if(b.get(x,y,z)==='air')throw Error(`${p.id}: missing route floor ${x},${y},${z}`);
   for(let h=1;h<=2;h++)if(b.get(x,y+h,z)!=='air')throw Error(`${p.id}: route obstruction ${x},${y+h},${z}`);
  }};
  for(const r of p.routes)route(r,4);
  if(p.upper)for(const r of p.upper.routes)route(r,p.id==='building_01'?11:10);
  for(const r of p.stairs)for(let n=0;n<=r[5]-r[4];n++)route([r[0],r[1]+n,r[2],r[1]+n],r[4]+n);
  for(const a of b.reserved)for(let x=a.min[0];x<=a.max[0];x++)for(let y=a.min[1];y<=a.max[1];y++)for(let z=a.min[2];z<=a.max[2];z++)if(b.get(x,y,z)!=='air')throw Error(`${p.id}: occupied ${a.label} at ${x},${y},${z}`);
  return b;
 });
};
