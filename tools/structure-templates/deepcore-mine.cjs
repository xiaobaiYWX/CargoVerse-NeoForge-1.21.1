// D01: gray quarry architecture, exposed aircraft aprons, physical scenery only.
module.exports=({Building,doubleDoor,hanger,barrel,pallet})=>{
  const wall='polished_andesite', frame='polished_deepslate', roof='deepslate_tiles';
  function base(b){
    b.box(0,0,1,b.w-1,0,b.d-1,'deepslate_bricks').box(1,0,2,b.w-2,0,b.d-2,'smooth_stone');
    const c=Math.floor(b.w/2);b.box(c-2,0,0,c+2,0,0,'stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');
  }
  function hazard(b,x1,z1,x2,z2,y=0){for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)b.set(x,y,z,(x+z)%4<2?'yellow_concrete':'black_concrete');}
  function shell(b,x1,z1,x2,z2,h){
    for(const x of [x1,x2])b.box(x,1,z1,x,h,z2,wall);
    for(const z of [z1,z2])b.box(x1,1,z,x2,h,z,wall);
    for(const x of [x1,x2])for(let z=z1;z<=z2;z+=5)b.box(x,1,z,x+1,h,z,frame);
    for(const x of [x1,x2])for(let z=z1+2;z<z2-1;z+=5)b.box(x,2,z,x,4,z+1,'gray_stained_glass');
    for(const z of [z1,z2])b.box(x1,h,z,x2,h,z,frame);
  }
  function roofFlat(b,x1,z1,x2,z2,y){
    b.box(x1,y,z1,x2,y,z2,'deepslate_tile_slab[type=bottom,waterlogged=false]');
    b.box(x1,y,z1,x2,y,z1,'polished_deepslate_slab[type=bottom,waterlogged=false]');
    b.box(x1,y,z2,x2,y,z2,'polished_deepslate_slab[type=bottom,waterlogged=false]');
  }
  function emblem(b,c,y,z){
    b.box(c-3,y,z,c+3,y+3,z,'black_concrete');
    for(const [dx,dy] of [[-2,2],[-1,3],[0,2],[1,1],[2,0],[-1,1],[-2,0]])b.set(c+dx,y+dy,z,'yellow_concrete');
  }
  function pole(b,x,z,y=0){b.box(x,y+1,z,x,y+3,z,frame);b.set(x,y+4,z,'sea_lantern');}
  function railing(b,x1,z1,x2,z2,y){b.box(x1,y,z1,x2,y,z2,'polished_deepslate_wall');}
  function office(){
    const b=new Building('mine_office','矿务登记与营业楼',27,25,'厚重灰墙、黄黑矿业标识、干燥接待大厅、调度办公与工装柜；三类终端留空位。');
    base(b);shell(b,3,5,23,22,6);roofFlat(b,2,4,24,23,7);doubleDoor(b,12,5,'spruce');emblem(b,13,5,5);
    b.clear(12,1,5,13,2,5);doubleDoor(b,12,5,'spruce');
    b.box(3,4,2,23,4,4,'smooth_stone_slab[type=bottom,waterlogged=false]');for(const x of [3,23])b.post(x,2,3,frame);
    hazard(b,4,3,10,3);hazard(b,16,3,22,3);
    b.box(6,1,13,10,1,13,'polished_andesite').box(16,1,13,20,1,13,'polished_andesite');
    for(const x of [6,18]){b.box(x,1,18,x+2,1,20,'spruce_planks');b.set(x,2,20,'potted_dead_bush');}
    b.box(4,1,17,4,3,21,'bookshelf');for(let z=16;z<=21;z+=2)barrel(b,22,1,z);
    for(const x of [8,18])for(const z of [9,17])hanger(b,x,z,7,5);
    b.box(10,7,11,16,7,16,'gray_stained_glass');
    b.box(4,8,18,7,8,21,'smooth_stone').box(4,9,18,7,9,21,'iron_bars');
    b.reserve('主信息柜',6,9,8,10);b.reserve('许可证注册终端',18,9,20,10);b.reserve('仓库信息柜',11,18,12,20);
    return b;
  }
  function quarry(){
    const b=new Building('terraced_quarry','阶梯露天矿口',35,35,'自带抬高岩层与浅矿坑、北侧进出阶梯、露出铁铜矿和石英砂岩层；纯景观矿口。');
    b.box(0,0,0,34,0,34,'deepslate_bricks');b.box(1,1,2,33,6,33,'stone');
    b.box(2,2,3,32,2,32,'andesite').box(2,4,3,32,4,32,'tuff');
    b.clear(6,5,7,28,7,28).clear(9,3,10,25,6,25).clear(12,1,13,22,5,22);
    for(let x=3;x<=31;x++)for(let z=3;z<=31;z++)if(b.get(x,6,z)==='stone'&&(x+2*z)%7===0)b.set(x,6,z,'gravel');
    for(const [x,z,block] of [[7,13,'iron_ore'],[8,14,'iron_ore'],[10,22,'copper_ore'],[11,22,'copper_ore'],[24,17,'copper_ore'],[25,18,'copper_ore'],[19,12,'iron_ore'],[20,12,'iron_ore']]){
      for(let y=1;y<=4;y++)if(b.get(x,y,z)!=='air')b.set(x,y,z,block);
    }
    b.box(13,0,15,16,0,19,'iron_ore');b.box(19,0,17,21,0,20,'copper_ore');b.box(23,3,12,24,3,16,'sandstone');b.box(23,4,12,24,4,16,'sand');
    // North approach rises from ground to rim, then a separate interior stair descends.
    for(let z=0;z<=6;z++){b.clear(16,z+1,z,18,10,z);if(z)b.box(16,0,z,18,z-1,z,'stone_bricks');b.box(16,z,z,18,z,z,'stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');}
    for(let z=7;z<=12;z++){const y=12-z;b.clear(16,y+1,z,18,10,z);if(y)b.box(16,0,z,18,y-1,z,'stone_bricks');b.box(16,y,z,18,y,z,'stone_brick_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]');}
    for(const x of [2,32])railing(b,x,4,x,32,7);railing(b,3,32,31,32,7);
    for(const x of [4,30])for(const z of [5,30])pole(b,x,z,6);
    hazard(b,3,3,14,3,6);hazard(b,20,3,31,3,6);return b;
  }
  function apron(b){
    base(b);b.box(2,0,2,30,0,30,'smooth_stone');
    for(let x=5;x<=27;x++)for(let z=5;z<=27;z++)if(Math.max(Math.abs(x-16),Math.abs(z-16))===11)b.set(x,0,z,'yellow_concrete');
    b.box(12,0,11,13,0,21,'white_concrete').box(19,0,11,20,0,21,'white_concrete').box(14,0,15,18,0,17,'white_concrete');
    for(const x of [4,28])for(const z of [4,28])b.set(x,0,z,'sea_lantern');
    for(let z=1;z<=4;z++)b.set(16,0,z,'yellow_concrete');
    b.reserve('露天停机区',5,5,27,27,12);
  }
  function pile(b,x,z,material){
    b.box(x,1,z,x+7,1,z+6,'stone_bricks');b.box(x+1,2,z+1,x+6,3,z+5,material);b.box(x+2,4,z+2,x+5,4,z+4,material);b.box(x+3,5,z+2,x+4,5,z+3,material);
    b.box(x,1,z,x,3,z+6,frame).box(x+7,1,z,x+7,3,z+6,frame).box(x,1,z+6,x+7,3,z+6,frame);hazard(b,x,z,x+7,z,1);
  }
  function oreApron(){
    const b=new Building('ore_shipping_apron','原矿分料堆场与出货坪',43,37,'23×23露天航空出货区，右侧分隔铁矿、铜矿、石英原砂静态堆料，后侧散料装柜预留。');
    apron(b);pile(b,33,4,'iron_ore');pile(b,33,14,'copper_ore');pile(b,33,24,'sand');
    b.box(12,0,31,27,0,35,'polished_andesite');hazard(b,12,31,27,31);b.reserve('散料装柜与装载机',13,32,26,35,5);
    for(const x of [1,31])pole(b,x,35);return b;
  }
  function samples(){
    const b=new Building('core_sampling_shed','采样与岩芯工作棚',25,27,'前部开放采样台、后部岩芯分类架、石层陈列和档案柜；灰色棚顶、黄黑分区标识。');
    base(b);shell(b,2,13,22,24,5);roofFlat(b,1,12,23,25,6);
    b.clear(10,1,13,14,4,13);b.box(2,5,5,22,5,11,'deepslate_tile_slab[type=bottom,waterlogged=false]');
    for(const x of [2,22])for(const z of [5,11])b.post(x,z,4,frame);
    for(const x of [4,16]){
      b.box(x,1,7,x+4,1,9,'smooth_stone');b.box(x,2,8,x+4,2,8,'calcite');
      for(let n=0;n<4;n++){const z=16+n*2;barrel(b,x,1,z);barrel(b,x+1,1,z);b.set(x+3,1,z,['stone','tuff','granite','deepslate'][n]);}
      b.box(x,3,16,x+4,3,23,'spruce_slab[type=bottom,waterlogged=false]');
    }
    b.box(11,1,22,13,1,23,'crafting_table');b.set(12,2,23,'potted_dead_bush');
    for(const x of [7,17])hanger(b,x,10,5,3);hazard(b,9,3,15,3);emblem(b,12,4,13);b.clear(10,1,13,14,3,13);return b;
  }
  function hangar(){
    const b=new Building('mining_equipment_hangar','矿务器材与维修机库',35,37,'正面25格宽、10格高开放机库门；大空间少柱，器材、工具和矿机静态轮廓沿两侧，前方开放场坪。');
    base(b);shell(b,2,10,32,34,11);
    b.clear(5,1,10,29,10,10);
    for(let x=1;x<=33;x++){const y=12+Math.floor(Math.min(x-1,33-x)/4);for(let z=9;z<=35;z++)b.set(x,y,z,(x>=14&&x<=20&&z>=16&&z<=29)?'glass':roof);for(const z of [10,34])b.box(x,12,z,x,y-1,z,wall);}
    for(const x of [3,30])for(const z of [11,22,33])b.box(x,1,z,x+1,11,z,frame);
    hazard(b,5,9,29,9);b.box(8,0,1,26,0,8,'smooth_stone');
    b.box(6,1,16,8,1,21,'crafting_table');for(const z of [16,18,20])barrel(b,6,2,z);
    b.box(27,1,17,29,1,24,'polished_andesite');b.box(28,2,18,29,3,23,'gray_concrete');
    for(const z of [18,23]){b.set(27,1,z,'black_concrete');b.set(30,1,z,'black_concrete');}
    b.box(28,4,18,29,4,20,'yellow_concrete');b.set(28,3,18,'gray_stained_glass');
    for(const x of [6,26])pallet(b,x,29,3,3,'yellow_terracotta',1);
    for(const x of [10,24])for(const z of [14,23,31])hanger(b,x,z,14,10);
    b.reserve('中央载具通行与维修位',10,11,24,31,9);return b;
  }
  function receiving(){
    const b=new Building('equipment_receiving_apron','矿务设备接收停机坪',39,39,'独立23×23露天航空卸货区、后侧设备交接位和侧边工装工具小棚；停机区上方完全开放。');
    apron(b);b.box(32,0,3,37,0,35,'polished_andesite');
    b.box(33,5,4,37,5,16,'deepslate_tile_slab[type=bottom,waterlogged=false]');for(const x of [33,37])for(const z of [4,16])b.post(x,z,4,frame);
    for(const z of [6,9,12]){barrel(b,34,1,z);b.set(36,1,z,'crafting_table');}
    pallet(b,34,21,3,3,'yellow_wool',2);pallet(b,34,28,3,3,'gray_concrete',1);
    hazard(b,12,31,27,31);b.reserve('卸载机及矿机到货操作位',12,32,27,36,6);
    for(const x of [1,31])pole(b,x,37);return b;
  }
  return [office(),quarry(),oreApron(),samples(),hangar(),receiving()];
};
