// Advanced image-first rebuilds for biology, energy and standard construction stations.
// The standard-flow plan is retained where it already satisfies circulation, then its massing,
// roof hierarchy, structural rhythm and access are rebuilt from the station reference board.
module.exports=(ctx,station)=>{
 const buildings=require('../../factory-remaining.cjs')(ctx,station);
 const slab=n=>`${n}_slab[type=bottom,waterlogged=false]`;
 const stair=(n,f)=>`${n}_stairs[facing=${f},half=bottom,shape=straight,waterlogged=false]`;
 const rect=(b,r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
 const ring=(b,r,y,m,gap=()=>false)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++)if((x===r[0]||x===r[2]||z===r[1]||z===r[3])&&!gap(x,z))b.set(x,y,z,m);};
 const post=(b,x,z,a,c,m='polished_deepslate')=>b.box(x,a,z,x,c,z,m);
 const rail=(b,r,y,gap=()=>false)=>ring(b,r,y,'iron_bars',gap);
 const lineX=(b,a,c,y,z,m)=>b.box(a,y,z,c,y,z,m);
 const lineZ=(b,x,y,a,c,m)=>b.box(x,y,a,x,y,c,m);
 const clear=(b,r,a,c)=>b.clear(r[0],a,r[1],r[2],c,r[3]);
 const note=(b,text)=>{b.notes=text;b.plan.notes=text;};
 function connectBars(b){for(const [key,value] of [...b.blocks])if(value==='iron_bars'){
   const [x,y,z]=key.split(',').map(Number);b.set(x,y,z,`iron_bars[${Object.entries({north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]}).map(([s,[dx,dz]])=>`${s}=${b.get(x+dx,y,z+dz)!=='air'}`).join(',')},waterlogged=false]`);
 }}
 function bio(){
  let b=buildings[0];
  // Cross-shaped glazed clerestory makes the four-wing plan legible without creating a false floor.
  for(const r of [[12,4,16,23],[3,9,25,13]]){
   ring(b,r,13,'stripped_spruce_log[axis=y]');
   for(let x=r[0]+1;x<r[2];x++)for(let z=r[1]+1;z<r[3];z++)if(x===r[0]+1||x===r[2]-1||z===r[1]+1||z===r[3]-1)b.set(x,13,z,'glass');
   rect(b,r,14,slab('polished_andesite'));
  }
  for(const [x,z] of [[11,4],[17,4],[11,9],[17,9],[3,8],[25,8],[3,14],[25,14]])post(b,x,z,5,13,'stripped_spruce_log[axis=y]');
  rect(b,[9,2,19,5],12,'polished_andesite');lineX(b,10,18,13,2,'green_terracotta');for(const x of [9,19])post(b,x,2,5,11,'stripped_spruce_log[axis=y]');
  note(b,'四个不等药品翼围绕十字采光脊与连续走廊；前端营业门廊独立抬高，后部避光翼保持低窗，中央采光构件不作为楼层。');
  b.plan.levels='主甲板 Y=4；单层四翼；十字采光脊顶 Y=14，不设夹层';b.floorDescription=b.plan.levels;
  b=buildings[1];
  // Two repeated greenhouse monitors over separate culture bays, leaving the centre aisle open.
  for(const [x1,x2] of [[4,9],[15,20]])for(let z=9;z<=20;z++){
   const rib=(z-9)%4===0;for(let x=x1;x<=x2;x++){
    const y=16+Math.floor(Math.min(x-x1,x2-x));b.set(x,y-1,z,rib?'stripped_spruce_log[axis=y]':'glass');b.set(x,y,z,rib?'stripped_spruce_log[axis=y]':'glass');
   }
  }
  for(const x of [4,9,15,20])for(const z of [9,13,17,20])post(b,x,z,12,16,'stripped_spruce_log[axis=y]');
  lineX(b,4,20,15,9,'green_terracotta');lineX(b,4,20,15,20,'green_terracotta');
  note(b,'前部封闭观察廊后接双列高玻璃培养厅，两组重复屋架夹出宽中轴；低墙和窗带分隔参观与操作空间，内部容器继续留空。');
  b.plan.levels='主甲板 Y=4；观察廊单层；双培养跨玻璃屋脊最高 Y=18';b.floorDescription=b.plan.levels;
  b=buildings[2];
  // Taller nave plus lower glazed aisles and articulated external buttresses.
  for(let z=4;z<=23;z++){
   const rib=(z-4)%5===0;for(let x=8;x<=14;x++){
    const y=15+Math.floor(Math.min(x-8,14-x)/2);b.set(x,y-1,z,rib?'stripped_spruce_log[axis=y]':'glass');b.set(x,y,z,rib?'stripped_spruce_log[axis=y]':'glass');
   }
  }
  for(const x of [3,19])for(const z of [5,10,15,20]){post(b,x,z,5,13,'stripped_spruce_log[axis=y]');b.set(x,8,z,'green_terracotta');}
  for(const x of [8,14])lineZ(b,x,14,4,23,'stripped_spruce_log[axis=y]');
  note(b,'长轴温室由高中央玻璃中殿和两条低侧廊组成，五格节奏扶壁与实体屋带稳定轮廓；两处低围边空床分列中轴两侧。');
  b.plan.levels='主甲板 Y=4；两侧温室低顶；中央玻璃中殿最高 Y=18';b.floorDescription=b.plan.levels;
  b=buildings[3];
  // Raise only the rear handling hall and add a supported side personnel canopy.
  for(const x of [6,12])for(const z of [12,19])post(b,x,z,11,15,'stripped_spruce_log[axis=y]');
  for(let z=11;z<=20;z++)for(let x=5;x<=13;x++){const edge=x===5||x===13||z===11||z===20;b.set(x,15,z,edge?'stripped_spruce_log[axis=y]':slab('polished_andesite'));}
  for(const z of [12,15,18])lineX(b,5,13,14,z,'stripped_spruce_log[axis=y]');
  rect(b,[14,6,17,18],10,'polished_andesite');for(const z of [6,12,18])post(b,17,z,5,9,'stripped_spruce_log[axis=y]');
  note(b,'前端突出接待前室、较高后操作厅和东侧有柱人员雨廊形成不对称体量；样本位沿三面墙预留，通往后场不穿越实验建筑。');
  b.plan.levels='主甲板 Y=4；前室单层；后操作厅屋面 Y=15；东侧人员雨廊 Y=10';b.floorDescription=b.plan.levels;
 }
 function fuel(){
  let b=buildings[0];
  // Accessible raised maintenance spine between the two tank shells.
  rect(b,[14,13,18,25],10,'smooth_stone');for(const x of [14,18])for(const z of [13,19,25])post(b,x,z,0,9);
  rail(b,[14,13,18,25],11,(x,z)=>z===13&&x>=15&&x<=17||x===14&&z>=18&&z<=21||x===18&&z>=18&&z<=21);
  for(let n=0;n<=6;n++){const y=4+n,z=7+n;rect(b,[15,z,17,z],y,stair('stone_brick','south'));for(const x of [14,18]){post(b,x,z,y-1,y,'polished_deepslate');b.set(x,y+1,z,'iron_bars');}}
  // Pipe bridges sit on their own piers and stay clear of the main route below.
  for(const [a,c,z] of [[5,18,12],[18,27,14]]){for(const x of [a,c])post(b,x,z,0,13);lineX(b,a,c,14,z,'orange_terracotta');lineX(b,a,c,15,z,'orange_terracotta');}
  note(b,'两个不等封闭罐壳置于同一干式围堰；罐间 Y=10 检修脊由前侧三格楼梯到达，橙色管桥均有独立落地支架，前部固体燃料棚保持分离。');
  b.plan.levels='主甲板 Y=4；罐间检修脊 Y=10；管桥 Y=14…15；罐体为空壳';b.floorDescription=b.plan.levels;
  b=buildings[1];
  // Raised central clerestory and alternating roof folds.
  clear(b,[9,5,15,19],12,20);for(const x of [9,15]){b.box(x,12,5,x,15,19,'polished_deepslate');for(const z of [6,10,14,18])b.box(x,12,z,x,14,Math.min(z+2,19),'light_gray_stained_glass');}
  for(const z of [5,10,15,19])lineX(b,9,15,15,z,'polished_deepslate');rect(b,[8,4,16,20],16,'polished_andesite');ring(b,[8,4,16,20],17,slab('polished_andesite'));
  for(const x of [4,8,16,20])lineZ(b,x,12,5,19,'polished_deepslate');lineX(b,4,20,11,20,'iron_bars');
  note(b,'两条长设备湾夹五格中轴，抬高高窗跨贯穿屋面；低屋面以深色肋分段，后墙通风格栅和橙色外槽形成能源设备库特征。');
  b.plan.levels='主甲板 Y=4；设备湾单层；中轴高窗顶 Y=17，无上层楼板';b.floorDescription=b.plan.levels;
  b=buildings[2];
  // Layered bunker roof and offset side inspection alcove.
  rect(b,[3,3,15,18],12,'polished_andesite');ring(b,[3,3,15,18],13,slab('polished_andesite'));rect(b,[5,5,13,16],13,'smooth_stone');ring(b,[5,5,13,16],14,slab('polished_andesite'));
  b.box(8,14,13,11,16,16,'polished_deepslate');rect(b,[8,13,11,16],17,slab('polished_andesite'));
  b.box(15,8,18,17,9,14,'light_gray_terracotta');for(const z of [8,14])post(b,18,z,5,9);rect(b,[14,7,18,15],10,'polished_andesite');b.clear(15,6,10,15,8,12);
  note(b,'双折入口后的无窗封存仓采用两级加厚屋顶与封闭后通风体；东侧小检视凹间有独立雨棚和支柱，不与后仓设备位冲突。');
  b.plan.levels='主甲板 Y=4；两级加固屋顶 Y=12…14；封闭通风体顶 Y=17';b.floorDescription=b.plan.levels;
  b=buildings[3];
  // Central lantern over reception with two lower rear wings and a deeper arcade.
  b.box(8,11,7,16,14,13,'light_gray_terracotta');for(const z of [7,13])for(const x of [9,12,15])b.box(x,12,z,x,13,z,'light_gray_stained_glass');
  rect(b,[7,6,17,14],15,'polished_andesite');ring(b,[7,6,17,14],16,slab('polished_andesite'));
  rect(b,[5,2,19,6],10,'polished_andesite');for(const x of [5,9,15,19])post(b,x,2,5,9);lineX(b,6,18,9,2,'orange_terracotta');
  note(b,'宽前廊、中央抬高登记灯厅和后部双翼组成清晰营业核心；注册角靠门，员工与设备间分开，东侧人员出口不承担货柜装卸。');
  b.plan.levels='主甲板 Y=4；两翼单层；中央登记高窗顶 Y=16；前部等待廊 Y=10';b.floorDescription=b.plan.levels;
 }
 function construction(){
  let b=buildings[0];
  // Rear leaning wall gains real buttresses and the two canopies receive distinct pitches.
  for(const x of [3,9,15,21,27]){post(b,x,23,5,16);for(let n=0;n<5;n++)b.set(x,5+n,22-n,'polished_deepslate');}
  lineX(b,3,27,16,23,'polished_deepslate');for(const x of [6,12,18,24])b.box(x,8,23,x,14,23,'cyan_terracotta');
  for(let x=2;x<=12;x++)for(let z=5;z<=20;z++){const y=11+Math.floor((x-2)/5);b.set(x,y,z,z%6===5?'polished_deepslate':slab('polished_andesite'));}
  for(let x=18;x<=28;x++)for(let z=9;z<=23;z++){const y=13-Math.floor((x-18)/5);b.set(x,y,z,z%6===3?'polished_deepslate':slab('polished_andesite'));}
  for(const [x,z] of [[2,5],[2,20],[12,5],[12,20],[18,9],[18,23],[28,9],[28,23]])post(b,x,z,5,12);
  note(b,'开放三跨堆场以五格主路分隔四处低围边空材料位；左右棚采用相反坡向，后部高靠架由重复扶壁支承，整体保持非封闭院落。');
  b.plan.levels='主甲板 Y=4；左棚檐 Y=11…13；右棚檐 Y=11…13；后靠架顶 Y=16';b.floorDescription=b.plan.levels;
  b=buildings[1];
  // High-bay portal and transverse open trusses, plus a more transparent side aisle.
  clear(b,[13,4,20,4],5,15);for(const x of [13,20])post(b,x,4,5,16);lineX(b,13,20,16,4,'polished_deepslate');
  for(const z of [4,9,14,19,24]){
   lineX(b,3,23,13,z,'polished_deepslate');for(let n=1;n<=5;n++){b.set(3+n,13+n,z,'polished_deepslate');b.set(23-n,13+n,z,'polished_deepslate');}
  }
  for(const x of [24,29])for(const z of [5,10,15,20])b.box(x,6,z,x,9,Math.min(z+2,23),'light_gray_stained_glass');
  lineZ(b,24,11,4,24,'cyan_terracotta');lineZ(b,29,11,4,24,'cyan_terracotta');
  note(b,'主跨采用重复横向桁架与通高前门，六格节奏支点延续到屋脊；东侧低玻璃跨独立容纳温室骨架空位，人员门与大型入口分开。');
  b.plan.levels='主甲板 Y=4；主跨桁架最高 Y=18；东侧玻璃跨屋面 Y=11';b.floorDescription=b.plan.levels;
  b=buildings[2];
  // A slender supported canopy and blue pylons reinforce the open exhibition terrace.
  rect(b,[5,7,16,9],10,'polished_andesite');for(const x of [5,9,13,16])post(b,x,8,6,9);lineX(b,5,16,11,7,'cyan_terracotta');
  for(const [x,z] of [[3,4],[19,4],[3,15],[19,15]]){post(b,x,z,5,13);b.box(x,11,z,x,13,z,'cyan_terracotta');}
  // Side stepped approach, intentionally shallow and separate from the broad front stair.
  for(let n=0;n<=1;n++)rect(b,[17+n,3+n,19,5+n],4+n,stair('stone_brick','south'));
  note(b,'抬高 L 形展墙围合露天参观台，长墙与短墙尺度明确；细柱遮棚仅覆盖中段路线，前侧宽台阶和东侧短阶分别接入，蓝色标柱收束四角。');
  b.plan.levels='主甲板 Y=4；展台 Y=5；遮棚顶 Y=10…11；展墙与标柱最高 Y=13';b.floorDescription=b.plan.levels;
  b=buildings[3];
  // Taller corner lobby volume and deeper arcade turn the flat pavilion into an L-shaped core.
  b.box(4,11,6,10,15,12,'white_terracotta');for(const r of [[4,7,4,11],[10,7,10,11],[6,6,8,6]])b.box(r[0],12,r[1],r[2],14,r[3],'light_gray_stained_glass');
  rect(b,[3,5,11,13],16,'polished_andesite');ring(b,[3,5,11,13],17,slab('polished_andesite'));
  rect(b,[15,3,22,17],10,'polished_andesite');for(const z of [3,8,13,17])post(b,22,z,5,9);lineZ(b,22,9,3,17,'cyan_terracotta');
  note(b,'L 形营业核心由抬高角部灯厅、低前厅和东侧开放登记廊组成；五格营业入口与后场通路贯通，员工室保持独立，唯一信息柜位于前厅。');
  b.plan.levels='主甲板 Y=4；前厅与员工翼单层；角部高窗体顶 Y=17；东侧登记廊 Y=10';b.floorDescription=b.plan.levels;
 }
 if(station==='biosystems_station')bio();else if(station==='fuel_depot')fuel();else if(station==='standard_assembly')construction();else throw Error('Unsupported advanced trio station: '+station);
 for(const b of buildings)connectBars(b);return buildings;
};
