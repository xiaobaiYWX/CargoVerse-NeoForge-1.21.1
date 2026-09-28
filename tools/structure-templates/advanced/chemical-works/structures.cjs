// Reference-first chemical station: explicit floor plans before structure and enclosure.
module.exports=({Building})=>{
 const M={base:'stone_bricks',floor:'smooth_stone',post:'polished_deepslate',beam:'deepslate_bricks',wall:'white_terracotta',accent:'orange_terracotta',tank:'light_gray_terracotta',roof:'polished_andesite',glass:'light_gray_stained_glass'};
 const slab=(name=M.roof)=>`${name}_slab[type=bottom,waterlogged=false]`;
 const stair=f=>`stone_brick_stairs[facing=${f},half=bottom,shape=straight,waterlogged=false]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const ring=(b,r,y,m,gap=()=>false)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++)if((x===r[0]||x===r[2]||z===r[1]||z===r[3])&&!gap(x,z))b.set(x,y,z,m);};
 const perimeter=(xs,zs)=>xs.flatMap(x=>zs.filter(z=>x===xs[0]||x===xs.at(-1)||z===zs[0]||z===zs.at(-1)).map(z=>[x,z]));
 const plans=[
  {id:'building_01',title:'化学品成品仓',w:31,d:29,floorY:4,floor:[[1,1,29,27],[13,0,17,0]],gridX:[3,11,19,27],gridZ:[4,11,18,25],columns:[3,11,19,27].flatMap(x=>[4,11,18,25].map(z=>[x,z])),
   zones:[['前端营业带',[4,5,26,9]],['左侧高架预留',[4,12,10,22]],['中央干燥主路',[12,4,18,24]],['低位围堰区',[19,13,25,21]],['后端检验带',[4,23,26,24]]],routes:[[13,0,17,8],[5,8,25,10],[14,8,16,24],[5,11,7,24],[5,23,25,24],[17,15,23,17]],reserves:[['唯一主信息柜',[5,6,7,6],3],['仓库查询终端',[22,6,24,6],3],['袋装货架预留',[8,13,9,20],5],['液桶空位',[21,19,24,20],3],['端部检验台',[8,22,10,22],3]],stairs:[],levels:'甲板 Y=4；三跨单层；中央高窗只采光，不增设楼层',notes:'三跨仓以抬高的中央高窗顶组织轮廓，前部营业带接七格宽中轴，两侧分高架空位与低位围堰，后端留检验区。'},
  {id:'building_02',title:'特殊材料间',w:23,d:23,floorY:4,floor:[[1,1,21,21],[9,0,13,0]],gridX:[3,11,19],gridZ:[6,13,20],columns:perimeter([3,11,19],[6,13,20]),
   zones:[['凸出入口前室',[7,3,15,6]],['前部缓冲间',[4,7,18,12]],['后左粉料间',[4,14,10,19]],['后右样本间',[12,14,18,19]]],routes:[[10,0,12,11],[6,9,16,11],[5,12,7,18],[15,12,17,18]],reserves:[['粉料货架预留',[5,19,9,19],3],['晶簇低台预留',[13,17,13,18],3]],stairs:[],levels:'甲板 Y=4；单层双坡屋面；屋脊通风体不设楼板',notes:'凸出的小前室、窄立窗与带通风屋脊的双坡顶；缓冲间后接两间独立空材料室，通道分别进入。'},
  {id:'building_03',title:'废酸外运仓',w:25,d:25,floorY:4,floor:[[1,1,23,23],[5,0,9,0]],gridX:[3,11,21],gridZ:[3,9,15,22],columns:[[3,3],[11,3],[3,9],[11,9],[21,9],[3,15],[21,15],[3,22],[11,22],[21,22]],
   zones:[['偏置入口前室',[3,3,11,9]],['左侧干燥主路',[4,10,8,21]],['空围堰桶区',[10,13,19,18]],['后部巡查通路',[4,19,20,21]],['正面维护开口',[14,9,18,12]]],routes:[[5,0,7,21],[6,10,18,12],[5,19,19,21],[14,7,18,12]],reserves:[['废酸桶空位',[12,14,18,17],3]],stairs:[[9,15,10,17,4,5,'east'],[10,15,11,17,4,5,'west']],levels:'甲板 Y=4；围堰顶 Y=5；后高窗顶 Y=18',notes:'偏置前室接干燥侧廊；后部为空围堰，三格宽对向台阶跨越挡边。后高窗与前低坡顶形成不对称轮廓，不另设发货平台。'},
  {id:'building_04',title:'静态工艺设备区',w:33,d:29,floorY:4,floor:[[1,1,31,27],[14,0,18,0]],gridX:[4,9,14,19,24,30],gridZ:[12,17,21,25,26],columns:[[3,3],[11,3],[3,10],[11,10],...[4,14,19,30].flatMap(x=>[12,26].map(z=>[x,z])),[9,17],[9,25],[5,21],[13,21],[24,17],[24,25],[20,21],[28,21],[14,20],[14,22],[19,20],[19,22]],
   zones:[['前下方检验室',[3,3,11,10]],['正面通行院',[12,2,29,10]],['左侧高塔',[5,17,13,25]],['右侧低塔',[20,17,28,25]],['管桥支架',[14,20,19,22]],['右前上行梯',[27,7,29,11]]],routes:[[14,0,18,10],[6,1,28,2],[5,2,7,9],[27,2,29,6],[15,10,17,25]],reserves:[['检验室设备预留',[8,5,9,7],3]],stairs:[[27,7,29,11,4,8,'south']],levels:'甲板 Y=4；检修廊及双塔内部底面 Y=8；管桥 Y=19…20',upper:{floor:[[4,12,30,26]],zones:[['连续检修廊',[5,14,29,16]],['高塔空壳',[5,17,13,25]],['低塔空壳',[20,17,28,25]],['楼梯落点',[27,12,29,16]]],routes:[[5,14,29,16],[27,12,29,16],[8,16,10,22],[23,16,25,22]],reserves:[],stairs:[],levels:'上层 Y=8；塔内仅有底面；顶部封闭且不作为可达楼层'},notes:'两座有基座和竖肋的八边形空塔高低错落，横向橙色管桥落在独立框架上；前下方小检验室、右侧外梯和连贯检修廊组成可达空间。'}
 ];
 function deck(b,p){
  const inside=(x,z)=>p.floor.some(r=>x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]);
  for(let x=0;x<p.w;x++)for(let z=0;z<p.d;z++)if(inside(x,z)){
   const edge=[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz));
   b.set(x,4,z,edge?M.roof:M.floor);if(edge||x%7===3||z%7===4)b.box(x,2,z,x,3,z,M.base);
   if(x%7===3&&z%7===4)b.box(x,0,z,x,1,z,M.post);
  }
  for(const [x,z] of p.columns)b.box(x,0,z,x,3,z,M.base);
 }
 const wall=(b,r,top)=>{for(let y=5;y<top;y++)rect(b,r,y,y===5?M.base:y===6?M.accent:M.wall);};
 function room(b,r,top){wall(b,[r[0],r[1],r[2],r[1]],top);wall(b,[r[0],r[3],r[2],r[3]],top);wall(b,[r[0],r[1],r[0],r[3]],top);wall(b,[r[2],r[1],r[2],r[3]],top);}
 const post=(b,x,z,h)=>{b.box(x,5,z,x,h,z,M.post);b.set(x,5,z,M.base);};
 const bx=(b,a,c,y,z,m=M.beam)=>b.box(a,y,z,c,y,z,m);
 const bz=(b,x,y,a,c,m=M.beam)=>b.box(x,y,a,x,y,c,m);
 const opening=(b,r,y=5,h=3)=>b.clear(r[0],y,r[1],r[2],y+h-1,r[3]);
 const window=(b,r,y=7,h=3)=>b.box(r[0],y,r[1],r[2],y+h-1,r[3],M.glass);
 function entry(b,c,z,y,w=3){rect(b,[c-w,z-1,c+w,z+1],y,M.roof);bx(b,c-w,c+w,y,z-1,M.accent);for(const x of [c-w,c+w]){post(b,x,z-1,y-1);b.set(x,y-1,z,'lantern[hanging=true,waterlogged=false]');}}
 function warehouse(b,p){
  room(b,[3,4,27,25],11);
  for(const x of [3,27])for(const z of [6,13,20])window(b,[x,z,x,z+3]);
  for(const z of [4,25])for(const x of [5,21])window(b,[x,z,x+4,z]);
  for(const z of [4,25])wall(b,[11,z,19,z],18);
  for(const z of [4,25])for(const x of [12,16])window(b,[x,z,x+2,z],12,4);
  for(const [x,z] of p.columns)post(b,x,z,x===3||x===27?10:17);
  for(const x of [3,27])bz(b,x,10,4,25);
  for(const x of [11,19]){
   bz(b,x,14,4,25);bz(b,x,17,4,25);
   for(const z of [5,12,19])window(b,[x,z,x,z+5],15,2);
  }
  // Side roofs rise toward the raised central aisle; every bay has a rafter below.
  for(const [a,c,left] of [[2,10,true],[20,28,false]])for(let x=a;x<=c;x++){
   const y=11+Math.floor((left?x-a:c-x)/2);
   for(let z=3;z<=26;z++){b.set(x,y-1,z,M.roof);b.set(x,y,z,z===3||z===26||x===a||x===c?M.beam:slab());}
   for(const z of [4,11,18,25]){b.set(x,y-1,z,M.beam);if(z===4||z===25)b.box(x,11,z,x,y-2,z,M.wall);}
  }
  for(let x=10;x<=20;x++){
   const y=18+Math.floor(Math.min(x-10,20-x)/2);
   for(let z=3;z<=26;z++){b.set(x,y-1,z,M.roof);b.set(x,y,z,z===3||z===26||x===10||x===20?M.beam:slab());}
   for(const z of [4,11,18,25]){b.set(x,y-1,z,M.beam);if(z===4||z===25)b.box(x,18,z,x,y-2,z,M.wall);}
  }
  opening(b,[13,4,17,4],5,5);entry(b,15,3,10,4);
  ring(b,[19,13,25,21],5,M.base,(x,z)=>x===19&&z>=15&&z<=17);
  for(const x of [12,18])for(let z=5;z<=24;z++)b.set(x,4,z,'gray_terracotta');
 }
 function materials(b,p){
  room(b,[3,6,19,20],11);room(b,[7,3,15,6],10);wall(b,[4,13,18,13],11);wall(b,[11,14,11,19],11);
  for(const [x,z] of p.columns)post(b,x,z,10);
  for(const x of [3,19]){bz(b,x,10,6,20);for(const z of [8,11,15,18])window(b,[x,z,x,z],7,3);}
  for(const x of [5,17])window(b,[x,6,x,6],7,3);
  for(let x=2;x<=20;x++){
   const y=11+Math.floor(Math.min(x-2,20-x)/2);
   for(const z of [6,20])if(x>=3&&x<=19)b.box(x,11,z,x,y-1,z,M.wall);
   for(let z=5;z<=21;z++){b.set(x,y-1,z,M.roof);b.set(x,y,z,z===5||z===21||x===2||x===20?M.beam:slab());}
   for(const z of [6,13,20])b.set(x,y-1,z,M.beam);
  }
  // Roof monitor ventilates the single storey; no inaccessible room is implied.
  for(const x of [9,13]){bz(b,x,15,8,19,M.post);for(let z=9;z<=18;z++)b.set(x,16,z,z%3===0?M.post:'iron_bars');}
  rect(b,[9,8,13,19],17,slab());for(const z of [8,19])bx(b,9,13,16,z);
  rect(b,[6,2,16,6],10,M.roof);bx(b,7,15,10,2,M.accent);
  opening(b,[10,3,12,3]);opening(b,[10,6,12,6]);opening(b,[5,13,7,13]);opening(b,[15,13,17,13]);
  for(const x of [7,15])post(b,x,3,9);
  window(b,[10,6,12,6],11,2);
 }
 function waste(b,p){
  const roofY=z=>z<18?13+Math.floor((z-8)/5):18;
  wall(b,[3,9,21,9],13);wall(b,[3,22,21,22],18);
  for(const x of [3,21])for(let z=10;z<22;z++)wall(b,[x,z,x,z],roofY(z));
  for(const z of [9,15,22]){post(b,3,z,roofY(z)-1);post(b,21,z,roofY(z)-1);bx(b,3,21,roofY(z)-1,z);}
  for(const x of [3,21])for(const z of [11,17,20])window(b,[x,z,x,z+1],8,3);
  for(let z=8;z<=23;z++){const y=roofY(z);bx(b,2,22,y-1,z,M.roof);bx(b,2,22,y,z,z===8||z===23?M.beam:slab());b.set(2,y,z,M.beam);b.set(22,y,z,M.beam);}
  wall(b,[3,18,21,18],18);opening(b,[4,18,20,18],5,10);
  for(const x of [4,10,16])window(b,[x,18,x+3,18],15,3);
  bx(b,3,21,14,18);bx(b,3,21,17,18);
  room(b,[3,3,11,9],10);for(const [x,z] of [[3,3],[11,3],[3,9],[11,9]])post(b,x,z,9);
  for(const x of [4,9])window(b,[x,3,x,3],7,2);
  rect(b,[2,2,12,8],10,M.roof);bx(b,3,11,10,2,M.accent);
  opening(b,[5,3,7,3]);opening(b,[5,9,7,9]);opening(b,[14,9,18,9],5,4);
  ring(b,[10,13,19,18],5,M.base);
  for(let z=15;z<=17;z++){b.set(9,4,z,stair('east'));b.set(10,5,z,M.floor);b.set(11,4,z,stair('west'));}
 }
 function tower(b,cx,cz,top){
  const inside=(dx,dz,r=4)=>Math.abs(dx)<=r&&Math.abs(dz)<=r&&Math.abs(dx)+Math.abs(dz)<=Math.max(r,2*r-2);
  for(let dx=-4;dx<=4;dx++)for(let dz=-4;dz<=4;dz++)if(inside(dx,dz)){
   const edge=[[1,0],[-1,0],[0,1],[0,-1]].some(([a,c])=>!inside(dx+a,dz+c));
   if(edge){b.box(cx+dx,9,cz+dz,cx+dx,top,cz+dz,Math.abs(dx)===Math.abs(dz)||dx===0||dz===0?M.post:M.tank);b.set(cx+dx,14,cz+dz,M.accent);}
   b.set(cx+dx,top+1,cz+dz,M.roof);
  }
  for(let r=3;r>=1;r--)for(let dx=-r;dx<=r;dx++)for(let dz=-r;dz<=r;dz++)if(inside(dx,dz,r))b.set(cx+dx,top+5-r,cz+dz,r===1?slab():M.roof);
  for(const [x,z] of [[cx-4,cz],[cx+4,cz],[cx,cz-4],[cx,cz+4]])b.box(x,0,z,x,7,z,M.post);
  opening(b,[cx-1,cz-4,cx+1,cz-4],9,3);bx(b,cx-1,cx+1,12,cz-4,M.accent);
 }
 function process(b,p){
  room(b,[3,3,11,10],10);for(const [x,z] of [[3,3],[11,3],[3,10],[11,10]])post(b,x,z,9);
  opening(b,[5,3,7,3]);window(b,[9,3,9,3],7,2);window(b,[3,5,3,7],7,2);window(b,[11,5,11,7],7,2);
  rect(b,[2,2,12,11],10,M.roof);ring(b,[3,3,11,10],11,slab());bx(b,4,8,8,3,M.accent);
  for(const x of [4,14,19,30])for(const z of [12,26])b.box(x,0,z,x,7,z,M.post);
  for(const z of [12,26])bx(b,4,30,7,z);for(const x of [4,14,19,30])bz(b,x,7,12,26);
  rect(b,[4,12,30,26],8,M.floor);
  ring(b,[4,12,30,26],9,'iron_bars',(x,z)=>z===12&&x>=27&&x<=29);
  tower(b,9,21,25);tower(b,24,21,20);
  for(const x of [14,19])for(const z of [20,22])b.box(x,0,z,x,19,z,M.post);
  for(const z of [20,22]){bx(b,13,20,19,z);for(const x of [14,19])b.box(x,12,z,x,16,z,'iron_bars');}
  bx(b,13,20,19,21);bx(b,13,20,20,21,M.accent);
  for(const x of [14,19])bx(b,x,x,20,21,M.roof);
  for(let n=0;n<=4;n++){
   const z=7+n,y=4+n;b.box(27,3,z,29,y,z,M.base);bx(b,27,29,y,z,stair('south'));
   for(const x of [26,30]){b.box(x,y-1,z,x,y,z,M.post);b.set(x,y+1,z,'iron_bars');}
  }
 }
 const builders={building_01:warehouse,building_02:materials,building_03:waste,building_04:process};
 return plans.map(p=>{
  const b=new Building(p.id,p.title,p.w,p.d,p.notes);b.plan=p;b.floorY=4;b.floorDescription=p.levels;deck(b,p);builders[p.id](b,p);
  for(let z=2;z<p.d-1;z++)for(const x of [1,p.w-2])if(b.get(x,5,z)==='air')b.set(x,5,z,'iron_bars');
  for(let x=1;x<p.w-1;x++)if(b.get(x,5,p.d-2)==='air')b.set(x,5,p.d-2,'iron_bars');
  for(const [key,value] of [...b.blocks])if(value==='iron_bars'){
   const [x,y,z]=key.split(',').map(Number);b.set(x,y,z,`iron_bars[${Object.entries({north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]}).map(([s,[dx,dz]])=>`${s}=${b.get(x+dx,y,z+dz)!=='air'}`).join(',')},waterlogged=false]`);
  }
  for(const [label,r,h,level] of p.reserves){const y=level??4;b.reserved.push({label,min:[r[0],y+1,r[1]],max:[r[2],y+h,r[3]]});}
  const route=(r,y)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
   if(b.get(x,y,z)==='air')throw Error(`${p.id}: missing route floor ${x},${y},${z}`);
   for(let h=1;h<=2;h++)if(b.get(x,y+h,z)!=='air')throw Error(`${p.id}: route obstruction ${x},${y+h},${z}`);
  }};
  for(const r of p.routes)route(r,4);if(p.upper)for(const r of p.upper.routes)route(r,8);
  for(const r of p.stairs){const[x1,z1,x2,z2,y1,y2,f]=r;for(let n=0;n<=y2-y1;n++)route(f==='east'?[x1+n,z1,x1+n,z2]:f==='west'?[x2-n,z1,x2-n,z2]:[x1,z1+n,x2,z1+n],y1+n);}
  for(const a of b.reserved)for(let x=a.min[0];x<=a.max[0];x++)for(let y=a.min[1];y<=a.max[1];y++)for(let z=a.min[2];z<=a.max[2];z++)if(b.get(x,y,z)!=='air')throw Error(`${p.id}: occupied ${a.label} at ${x},${y},${z}`);
  return b;
 });
};
