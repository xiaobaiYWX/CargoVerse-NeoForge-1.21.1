// Far Reach structural shells: floor plan -> column grid -> frame -> enclosure.
// Interior fittings, displays and decorative equipment are intentionally absent.
module.exports=({Building})=>{
 const M={post:'stripped_dark_oak_log',foot:'polished_deepslate',wall:'end_stone_bricks',floor:'spruce_planks',glass:'gray_stained_glass',roof:'deepslate_tile'};
 const slab=(n,type='bottom')=>`${n}_slab[type=${type},waterlogged=false]`;
 const stair=(n,facing)=>`${n}_stairs[facing=${facing},half=bottom,shape=straight,waterlogged=false]`;
 const log=axis=>`${M.post}[axis=${axis}]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const bx=(b,x1,x2,y,z)=>b.box(x1,y,z,x2,y,z,log('x'));
 const bz=(b,x,y,z1,z2)=>b.box(x,y,z1,x,y,z2,log('z'));
 const plans=[
  {id:'stable_trade_cabin',title:'折翼营业与值守屋',w:21,d:19,floorY:0,
   notes:'主厅与右侧值守翼形成折角平面，前方有低檐门廊；5格横向柱距，6格纵向柱距，侧翼通过3格门洞连通。室内为空房。',
   floor:[[1,2,13,17],[14,7,19,17]],gridX:[2,7,12,18],gridZ:[2,4,8,10,12,16],
   columns:[[2,4],[12,4],[2,10],[12,10],[2,16],[7,16],[12,16],[18,8],[18,12],[18,16],[2,2],[12,2]],
   zones:[['接待主厅',[3,5,11,15]],['侧翼值守／业务室',[13,9,17,15]],['入口门廊',[3,2,11,3]]],
   routes:[[6,2,8,15],[9,11,17,13]],reserves:[['信息柜安装空间',[3,6,4,8],3],['仓库终端安装空间',[15,13,16,14],3]],
   levels:'主厅、侧翼及门廊地面 Y=0',stairs:[]},
  {id:'finite_anomaly_vaults',title:'高窗中廊双库保管所',w:29,d:25,floorY:0,
   notes:'中央7格净宽高廊贯通前后，两侧各7格净宽库间；库间通过3格门洞接入中廊，高窗与三级屋面区分主次空间。库内不设展柜。',
   floor:[[1,1,27,23]],gridX:[2,10,18,26],gridZ:[4,10,16,22],
   columns:[2,10,18,26].flatMap(x=>[4,10,16,22].map(z=>[x,z])),
   zones:[['前部交接场',[3,1,25,3]],['非欧构件库间',[3,5,9,21]],['高窗中廊',[11,5,17,21]],['时滞晶簇库间',[19,5,25,21]]],
   routes:[[12,1,16,23],[5,11,23,13]],reserves:[['左库可布置区',[4,6,8,9],3],['右库可布置区',[20,6,24,9],3]],
   levels:'库间、中廊及交接场地面 Y=0',stairs:[]},
  {id:'phase_receiving_cabin',title:'双侧货位开放接收棚',w:25,d:25,floorY:0,
   notes:'左右纵向货棚围绕7格净宽露天通道，后部横棚连接两翼；两侧外柱5格高、内柱6格高，屋面朝外降低，作业区不设设备。',
   floor:[[1,3,8,23],[9,1,15,23],[16,3,23,23]],gridX:[2,8,16,22],gridZ:[5,13,21],
   columns:[2,8,16,22].flatMap(x=>[5,13,21].map(z=>[x,z])),
   zones:[['桶装物资接收位',[3,6,7,20]],['露天交接通道',[9,2,15,18]],['晶粒物资接收位',[17,6,21,20]],['后部连通区',[9,19,15,22]]],
   routes:[[10,1,14,23],[4,9,20,11]],reserves:[['桶装物资预留',[3,14,6,18],3],['晶粒物资预留',[18,14,21,18],3]],
   levels:'货位与通道地面 Y=0',stairs:[]},
  {id:'anomaly_outer_shell',title:'高位观测平台与外部楼梯',w:17,d:21,floorY:0,
   notes:'3格净宽直跑楼梯接入Y=6的高位平台；后半部设屋盖，前半部为开敞观察区，下方保留可进入空间。仅含承重架、楼板、楼梯和防护栏。',
   floor:[[2,9,14,18],[6,1,10,8]],gridX:[2,8,14],gridZ:[9,13,18],
   columns:[[2,9],[14,9],[2,13],[14,13],[2,18],[8,18],[14,18]],
   zones:[['地面入口与直跑楼梯',[7,1,9,8]],['高位露天观察区 Y=6',[3,10,13,12]],['有顶观察区 Y=6',[3,13,13,17]]],
   routes:[[6,10,10,17]],reserves:[['高位观察空间',[6,10,10,12],3,6]],
   levels:'下层地面 Y=0；观测楼板 Y=6；楼梯由北向南上行',stairs:[[7,2,9,8,0,6]],upperDeck:[2,9,14,18,6]},
  {id:'finite_goods_shipping_apron',title:'侧棚式有限物资出货平台',w:35,d:33,floorY:2,
   notes:'23×23格露天停机区位于西侧，东侧设独立纵向空货棚，后侧保留装载操作带；甲板下设梁格与支点，北侧3格进深台阶接入。中央嵌入白色H标识，与甲板齐平。',
   floor:[[4,1,30,31],[1,4,33,28]],gridX:[28,32],gridZ:[7,15,23],
   columns:[28,32].flatMap(x=>[7,15,23].map(z=>[x,z])),
   zones:[['露天起降区',[4,3,26,25]],['侧边空货棚',[29,7,31,23]],['装载操作带',[5,28,26,30]]],
   routes:[[5,26,27,27],[5,28,26,30]],reserves:[['航空起降净空',[4,3,26,25],14],['装载设备预留',[8,28,23,30],4]],
   levels:'甲板方块 Y=2；梁格 Y=1；支点 Y=0',stairs:[[13,0,17,2,0,2]]},
  {id:'phase_receiving_apron',title:'后棚式相位物资接收平台',w:33,d:35,floorY:2,
   notes:'23×23格露天停机区后方为横向空接收棚；东侧留通行带，横棚各跨保持通透。甲板下设梁格与支点，起降区上方无遮挡。中央嵌入白色H标识，与甲板齐平。',
   floor:[[3,1,29,33],[1,4,31,30]],gridX:[3,11,21,29],gridZ:[29,33],
   columns:[3,11,21,29].flatMap(x=>[29,33].map(z=>[x,z])),
   zones:[['露天起降区',[3,3,25,25]],['后部接收棚',[4,29,28,32]],['东侧通行带',[27,5,30,27]]],
   routes:[[4,26,29,28],[27,6,28,28]],reserves:[['航空起降净空',[3,3,25,25],14],['卸载设备预留',[12,29,20,31],4]],
   levels:'甲板方块 Y=2；梁格 Y=1；支点 Y=0',stairs:[[13,0,17,2,0,2]]}
 ];
 function post(b,x,z,h,floor=0){b.set(x,floor,z,M.foot);b.box(x,floor+1,z,x,h,z,log('y'));}
 function infill(b,x1,z1,x2,z2,top){
  for(let y=1;y<top;y++)for(let z=z1;z<=z2;z++)for(let x=x1;x<=x2;x++)if(b.get(x,y,z)==='air')b.set(x,y,z,y===1?M.foot:M.wall);
 }
 function glazing(b,x1,z1,x2,z2,y1=2,y2=3){b.box(x1,y1,z1,x2,y2,z2,M.glass);}
 function opening(b,x1,z1,x2,z2,h=3){b.clear(x1,1,z1,x2,h,z2);}
 function shellRect(b,x1,z1,x2,z2,h){infill(b,x1,z1,x2,z1,h);infill(b,x1,z2,x2,z2,h);infill(b,x1,z1,x1,z2,h);infill(b,x2,z1,x2,z2,h);}
 function gableFrame(b,x1,x2,z1,z2,eave,rafters){
  const c=Math.floor((x1+x2)/2);
  for(const z of rafters){
   bx(b,x1+1,x2-1,eave-1,z);
   for(let x=x1+1;x<x2;x++)b.set(x,eave+Math.floor(Math.min(x-x1,x2-x)/2)-1,z,log('x'));
  }
  bz(b,c,eave+Math.floor((c-x1)/2)-1,z1,z2);
 }
 function gableCover(b,x1,x2,z1,z2,eave,gables){
  for(let x=x1;x<=x2;x++){
   const n=Math.min(x-x1,x2-x),y=eave+Math.floor(n/2);
   const material=n%2?stair(M.roof,x<(x1+x2)/2?'east':'west'):slab(M.roof);
   for(let z=z1;z<=z2;z++)b.set(x,y,z,material);
   if(x>x1&&x<x2)for(const z of gables)for(let yy=eave-1;yy<y;yy++)if(b.get(x,yy,z)==='air')b.set(x,yy,z,M.wall);
  }
 }
 function lean(b,x1,x2,z1,z2,low,highAtRight,rafters,gables=[],run=3){
  const distance=x=>highAtRight?x-x1:x2-x;
  const height=x=>low+Math.floor(distance(x)/run);
  for(const z of rafters)for(let x=x1+1;x<x2;x++)b.set(x,height(x)-1,z,log('x'));
  for(let x=x1;x<=x2;x++){
   const y=height(x),material=distance(x)%run===run-1?stair('waxed_weathered_cut_copper',highAtRight?'east':'west'):slab('waxed_weathered_cut_copper');
   for(let z=z1;z<=z2;z++)b.set(x,y,z,material);
   for(const z of gables)for(let yy=low-1;yy<y;yy++)if(b.get(x,yy,z)==='air')b.set(x,yy,z,M.wall);
  }
 }
 function office(b,p){
  for(const [x,z] of p.columns)post(b,x,z,z===2?3:x===18?3:5);
  for(const z of [4,10,16])bx(b,2,12,5,z);
  for(const x of [2,12])bz(b,x,5,4,16);
  for(const z of [8,12,16])bx(b,12,18,3,z);
  bz(b,18,3,8,16);bx(b,2,12,3,2);bz(b,2,3,2,4);bz(b,12,3,2,4);
  gableFrame(b,1,13,3,17,6,[4,10,16]);
  shellRect(b,2,4,12,16,5);infill(b,12,8,18,8,4);infill(b,18,8,18,16,4);infill(b,12,16,18,16,4);
  opening(b,6,4,8,4);opening(b,12,11,12,13);opening(b,14,16,16,16);
  for(const z of [4,16])for(const r of [[3,5],[9,11]])glazing(b,r[0],z,r[1],z);
  for(const z of [6,12])glazing(b,2,z,2,z+2);
  glazing(b,18,9,18,10,2,2);glazing(b,18,13,18,14,2,2);glazing(b,14,8,16,8,2,2);
  gableCover(b,1,13,3,17,6,[4,16]);lean(b,13,19,7,17,4,false,[8,12,16],[8,16]);
  rect(b,[1,1,13,3],4,slab('waxed_weathered_cut_copper'));
 }
 function vault(b,p){
  for(const [x,z] of p.columns)post(b,x,z,x===10||x===18?8:4);
  for(const x of [2,10,18,26])bz(b,x,x===10||x===18?8:4,4,22);
  for(const z of [4,10,16,22]){bx(b,2,10,4,z);bx(b,18,26,4,z);bx(b,10,18,8,z);}
  gableFrame(b,9,19,3,23,9,[4,10,16,22]);
  shellRect(b,2,4,26,22,4);
  for(const x of [10,18])infill(b,x,4,x,22,8);
  for(const z of [4,22])infill(b,10,z,18,z,8);
  for(const x of [10,18]){opening(b,x,11,x,13);for(const z of [5,11,17])glazing(b,x,z,x,z+3,6,7);}
  for(const z of [4,22]){opening(b,12,z,16,z,4);glazing(b,12,z,16,z,6,7);}
  for(const x of [2,26])for(const z of [6,12,18])glazing(b,x,z,x,z+2,2,2);
  lean(b,1,9,3,23,5,true,[4,10,16,22],[4,22]);lean(b,19,27,3,23,5,false,[4,10,16,22],[4,22]);
  gableCover(b,9,19,3,23,9,[4,22]);
 }
 function receiving(b,p){
  for(const [x,z] of p.columns)post(b,x,z,x===8||x===16?6:5);
  for(const x of [2,8,16,22])bz(b,x,x===8||x===16?6:5,5,21);
  for(const z of [5,13,21]){bx(b,2,8,5,z);bx(b,16,22,5,z);}
  bx(b,2,22,6,21);
  infill(b,2,5,2,21,4);infill(b,22,5,22,21,4);infill(b,2,21,22,21,5);opening(b,11,21,13,21);
  lean(b,1,8,4,23,6,true,[5,13,21],[],4);lean(b,16,23,4,23,6,false,[5,13,21],[],4);
  rect(b,[8,19,16,23],7,slab('waxed_weathered_cut_copper'));
 }
 function rails(b,r,y,gap=()=>false){
  const [x1,z1,x2,z2]=r;
  for(let x=x1;x<=x2;x++)for(const z of [z1,z2])if(!gap(x,z)&&b.get(x,y,z)==='air')b.set(x,y,z,'dark_oak_fence');
  for(let z=z1+1;z<z2;z++)for(const x of [x1,x2])if(!gap(x,z)&&b.get(x,y,z)==='air')b.set(x,y,z,'dark_oak_fence');
 }
 function observation(b,p){
  for(const [x,z] of p.columns)post(b,x,z,z===9?6:11);
  for(const z of [9,13,18])bx(b,2,14,5,z);for(const x of [2,8,14])bz(b,x,5,9,18);
  rect(b,[2,9,14,18],6,M.floor);
  for(const z of [13,18])bx(b,2,14,11,z);for(const x of [2,14])bz(b,x,11,13,18);
  gableFrame(b,1,15,12,19,12,[13,18]);gableCover(b,1,15,12,19,12,[]);
  for(let step=0;step<=6;step++){
   const z=2+step;b.box(6,0,z,10,step,z,M.foot);b.box(7,step,z,9,step,z,stair('polished_deepslate','south'));
   for(const x of [6,10])b.set(x,step+1,z,M.wall);
  }
  rails(b,[2,9,14,18],7,(x,z)=>z===9&&x>=6&&x<=10);
 }
 function apron(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=1;x<p.w-1;x++)for(let z=1;z<p.d-1;z++)if(inside(x,z)){
   if(x%8===4||z%8===4||[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz)))b.set(x,1,z,M.foot);
   if(x%8===4&&z%8===4)b.set(x,0,z,M.foot);
  }
  for(const [x,z] of p.columns){b.box(x,0,z,x,1,z,M.foot);post(b,x,z,6,2);}
  if(p.id==='finite_goods_shipping_apron'){
   for(const x of [28,32])bz(b,x,6,7,23);for(const z of [7,15,23])bx(b,28,32,6,z);
   rect(b,[28,6,33,24],7,slab('waxed_weathered_cut_copper'));
  }else{
   for(const z of [29,33])bx(b,3,29,6,z);for(const x of [3,11,21,29])bz(b,x,6,29,33);
   rect(b,[2,28,30,34],7,slab('waxed_weathered_cut_copper'));
  }
  b.clear(13,0,0,17,2,2);
  for(let step=0;step<=2;step++){b.box(13,0,step,17,step,step,M.foot);b.box(13,step,step,17,step,step,stair('polished_deepslate','south'));}
  // Operational landing marker, flush with the deck and centered on the clear area.
  const area=p.zones.find(([label])=>label==='露天起降区')[1];
  const cx=(area[0]+area[2])/2,cz=(area[1]+area[3])/2;
  for(const r of [[cx-4,cz-5,cx-3,cz+5],[cx+3,cz-5,cx+4,cz+5],[cx-2,cz-1,cx+2,cz+1]])rect(b,r,p.floorY,'white_concrete');
 }
 function connectRails(b){
  const dirs={north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]};
  for(const [key,n] of [...b.blocks])if(n==='dark_oak_fence'){
   const [x,y,z]=key.split(',').map(Number);
   const props=Object.entries(dirs).map(([d,[dx,dz]])=>`${d}=${b.get(x+dx,y,z+dz)!=='air'}`);
   b.set(x,y,z,`dark_oak_fence[${props.join(',')},waterlogged=false]`);
  }
 }
 const builders={stable_trade_cabin:office,finite_anomaly_vaults:vault,phase_receiving_cabin:receiving,anomaly_outer_shell:observation};
 return plans.map(p=>{
  const b=new Building(p.id,p.title,p.w,p.d,p.notes);b.plan=p;b.floorY=p.floorY;b.floorDescription=p.levels;
  for(const r of p.floor)rect(b,r,p.floorY,p.floorY===2?'smooth_stone':M.floor);
  (builders[p.id]||apron)(b,p);connectRails(b);
  for(const [label,r,h,level] of p.reserves){const y=level??p.floorY;b.reserved.push({label,min:[r[0],y+1,r[1]],max:[r[2],y+h,r[3]]});}
  return b;
 });
};
