// V02: self-contained water, separated breeding exhibits, open aerial logistics.
module.exports=({Building,M,foundation,shell,doubleDoor,gable,hanger,planter,pallet,barrel,leafBadge,fenceLine,lampOnPost,tank})=>{
  const white='smooth_quartz',blue='cyan_terracotta',green='dark_prismarine';
  function stripe(b,x1,z1,x2,z2,y=0){b.box(x1,y,z1,x2,y,z2,'cyan_concrete');}
  function pool(b,x1,z1,x2,z2,bottom,top,kind='fish'){
    b.box(x1,bottom,z1,x2,bottom,z2,'prismarine_bricks');
    b.box(x1,bottom+1,z1,x2,top,z2,'light_blue_stained_glass');
    b.box(x1+1,bottom+1,z1+1,x2-1,top-1,z2-1,'water[level=0]');
    b.box(x1,top,z1,x2,top,z1,white).box(x1,top,z2,x2,top,z2,white);
    b.box(x1,top,z1,x1,top,z2,white).box(x2,top,z1,x2,top,z2,white);
    b.clear(x1+1,top,z1+1,x2-1,top,z2-1);
    for(let x=x1+2;x<x2;x+=4)for(let z=z1+2;z<z2;z+=4){
      b.set(x,bottom,z,'sea_lantern');
      if(kind==='kelp'){b.set(x,bottom+1,z,'kelp_plant');b.set(x,bottom+2,z,'kelp');}
      if(kind==='shell'){b.set(x,bottom,z,'calcite');b.set(x,bottom+1,z,'sea_pickle');}
    }
  }
  function handrail(b,x1,z1,x2,z2,y){fenceLine(b,x1,z1,x2,z2,y);}
  function vent(b,x,z,y){b.box(x,y,z,x+2,y,z+2,'polished_andesite');b.box(x,y+1,z,x+2,y+1,z+2,'iron_bars');}
  function signWave(b,c,y,z){
    b.box(c-3,y,z,c+3,y+2,z,blue);
    for(const [dx,dy] of [[-2,0],[-1,1],[0,1],[1,0],[2,1]])b.set(c+dx,y+dy,z,'white_concrete');
  }
  function office(){
    const b=new Building('aquaculture_office','水产营业与调度屋',25,25,'干燥营业核心、蓝绿白墙、接待柜台、值班办公室；信息柜与仓库终端仅预留。');
    foundation(b);shell(b,3,5,21,22,6);gable(b,2,22,4,23,7,'dark_prismarine',(x,z)=>x>=10&&x<=14&&z>=11&&z<=15);
    doubleDoor(b,11,5);signWave(b,12,7,5);
    b.box(4,4,2,20,4,4,'smooth_quartz_slab[type=bottom,waterlogged=false]');
    for(const x of [4,20])b.post(x,2,3,white);hanger(b,8,3,4,3);hanger(b,16,3,4,3);
    for(const x of [6,15]){b.box(x,1,13,x+3,1,13,'birch_planks');b.box(x,2,13,x+3,2,13,'smooth_quartz_slab[type=bottom,waterlogged=false]');b.box(x,1,19,x+3,1,20,'birch_planks');b.set(x+1,2,20,'potted_fern');}
    for(const x of [5,19])b.box(x,1,8,x,1,10,'birch_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');
    b.box(4,1,17,4,3,21,'bookshelf');b.box(20,1,17,20,2,21,'bookshelf');
    for(const x of [8,16])for(const z of [9,17])hanger(b,x,z,10,5);
    planter(b,1,1,3,3);planter(b,21,1,23,3);stripe(b,11,6,13,21);
    b.reserve('主信息柜',6,10,8,11);b.reserve('仓库信息柜',16,10,18,11);return b;
  }
  function ponds(){
    const b=new Building('aquaculture_pools','深浅养殖池与海带贝类槽',29,31,'四个自带水体的封闭池，深鱼池、浅育苗池、海带槽和贝类槽；中央抬高观测步道。');
    foundation(b);
    // Three-block-high deck with pools contained above the existing world surface.
    b.box(1,1,4,27,2,29,'stone_bricks').box(1,3,4,27,3,29,'birch_planks');
    b.clear(2,1,5,11,3,14);b.clear(17,1,5,26,3,14);b.clear(2,1,18,11,3,27);b.clear(17,1,18,26,3,27);
    pool(b,2,5,11,14,0,4);pool(b,17,5,26,14,2,4);
    pool(b,2,18,11,27,0,4,'kelp');pool(b,17,18,26,27,2,4,'shell');
    for(let n=0;n<3;n++){b.box(12,n+1,1+n,16,n+1,1+n,'stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');if(n)b.box(12,1,1+n,16,n,1+n,'stone_bricks');}
    stripe(b,13,4,15,29,3);
    for(const x of [0,28])handrail(b,x,4,x,30,4);handrail(b,1,30,27,30,4);
    for(const x of [1,27])for(const z of [5,16,28]){b.post(x,z,5,'stripped_birch_log[axis=y]',4);b.set(x,6,z,'lantern[hanging=false,waterlogged=false]');}
    b.box(11,7,15,17,7,17,'smooth_quartz_slab[type=bottom,waterlogged=false]');for(const x of [11,17])b.post(x,16,6,white,4);
    b.set(14,6,16,'lantern[hanging=true,waterlogged=false]');return b;
  }
  function sorting(){
    const b=new Building('fresh_goods_shed','鲜货整理与冷藏棚',25,27,'单侧封闭冷藏间、沥水整理台和鱼箱货架；面向场外的地面转运区无遮顶，航空停靠使用独立平台。');
    foundation(b);shell(b,2,14,22,24,5);
    b.box(1,6,13,23,6,25,'smooth_quartz_slab[type=bottom,waterlogged=false]');
    b.box(1,6,13,23,6,13,'dark_prismarine_slab[type=bottom,waterlogged=false]');
    b.clear(10,1,14,14,4,14);signWave(b,12,4,14);b.clear(10,1,14,14,3,14);
    b.box(2,5,8,22,5,12,'birch_slab[type=bottom,waterlogged=false]');for(const x of [2,22])for(const z of [8,12])b.post(x,z,4,white);
    for(const x of [4,17]){b.box(x,1,9,x+3,1,11,'polished_andesite');b.box(x,2,9,x+3,2,11,'iron_trapdoor');b.set(x,2,10,'cauldron');}
    for(const x of [4,18])for(const z of [17,21]){b.box(x,1,z,x+2,2,z+1,'packed_ice');barrel(b,x+1,3,z);}
    b.box(11,0,1,13,0,23,'cyan_concrete');b.reserve('干燥转运与鱼箱交接',7,2,17,6,4);
    for(const x of [6,18])hanger(b,x,12,5,3);vent(b,4,19,7);vent(b,18,19,7);
    return b;
  }
  function pen(b,x1,z1,x2,z2,material){
    b.box(x1,0,z1,x2,0,z2,material);
    handrail(b,x1,z1,x2,z1,1);handrail(b,x1,z2,x2,z2,1);handrail(b,x1,z1,x1,z2,1);handrail(b,x2,z1,x2,z2,1);
    b.set(x1+2,1,z1,'oak_fence_gate');
    b.box(x1+1,1,z2-2,x1+2,1,z2-1,'hay_block[axis=y]');b.set(x2-1,1,z2-1,'cauldron');
  }
  function breeding(){
    const b=new Building('breeding_conservatory','禽羊蜂群与鱼苗育种温室',29,29,'四区分别为禽类、绵羊、蜂群花圃和封闭鱼苗池，十字通道；不附带动物实体。');
    foundation(b);
    for(const x of [2,26])b.box(x,1,3,x,5,26,'glass').box(x,1,3,x,1,26,'birch_planks');
    for(const z of [3,26])b.box(2,1,z,26,5,z,'glass').box(2,1,z,26,1,z,'birch_planks');
    for(let x=2;x<=26;x++){const h=6+Math.floor(Math.min(x-2,26-x)/3);for(let z=3;z<=26;z++){b.set(x,h,z,[3,10,18,26].includes(z)?white:'glass');if(z===3||z===26)b.box(x,6,z,x,h-1,z,'glass');}}
    for(const x of [2,26])for(const z of [3,10,18,26])b.post(x,z,5,'quartz_pillar[axis=y]');
    doubleDoor(b,13,3);signWave(b,14,5,3);
    pen(b,4,6,11,12,'moss_block');pen(b,17,6,24,12,'grass_block');
    b.box(5,3,10,10,3,12,'birch_slab[type=bottom,waterlogged=false]');for(const x of [5,10])b.post(x,11,2);
    pen(b,4,17,11,24,'grass_block');
    for(const x of [5,8]){b.set(x,1,22,'oak_planks');b.set(x,2,22,'beehive');}
    for(const x of [5,7,9])for(const z of [18,20])b.set(x,1,z,(x+z)%3?'dandelion':'poppy');
    pool(b,17,17,24,24,0,3);b.box(17,0,15,24,0,16,'smooth_stone');
    for(const x of [7,21])for(const z of [10,18])hanger(b,x,z,7,4);
    stripe(b,13,4,15,25);stripe(b,3,14,25,15);planter(b,1,1,4,2);planter(b,24,1,27,2);return b;
  }
  function apronBase(id,title,w,d,notes){
    const b=new Building(id,title,w,d,notes);foundation(b);
    b.box(2,0,2,30,0,30,'smooth_stone');
    const c=16;
    for(let x=5;x<=27;x++)for(let z=5;z<=27;z++){
      const r=Math.max(Math.abs(x-c),Math.abs(z-c));
      if(r===11)b.set(x,0,z,'yellow_concrete');
      if(r===10)b.set(x,0,z,'cyan_concrete');
    }
    b.box(12,0,11,13,0,21,'white_concrete').box(19,0,11,20,0,21,'white_concrete').box(14,0,15,18,0,17,'white_concrete');
    for(const x of [4,28])for(const z of [4,28])b.set(x,0,z,'sea_lantern');
    for(let z=1;z<=4;z++)b.set(16,0,z,'yellow_concrete');
    b.reserve('露天停机与起降区',5,5,27,27,12);
    return b;
  }
  function shipping(){
    const b=apronBase('aquatic_shipping_apron','水产出货露天停机坪',33,37,'23×23 露天停机区、地面 H 标识、后侧鲜货交接位；中央及上方无遮顶、无横梁。');
    b.box(1,0,31,31,0,35,'birch_planks');
    for(const x of [3,27]){b.box(x,1,32,x+2,2,34,'packed_ice');barrel(b,x+1,3,33);}
    for(const x of [1,31]){b.post(x,35,3,white);b.set(x,4,35,'sea_lantern');}
    b.box(12,0,31,20,0,35,'cyan_concrete');b.reserve('货物出售终端与鲜货交接',12,32,20,35,5);
    for(const x of [1,31])handrail(b,x,31,x,34,1);return b;
  }
  function receiving(){
    const b=apronBase('ecology_receiving_apron','生态设备接收与净水平台',39,37,'独立露天卸货坪，侧置净水设备陈列、种粮货位与操作位；设备及灯具避开停机区。');
    b.box(32,0,2,37,0,35,'birch_planks');
    tank(b,33,21);tank(b,33,28);
    pallet(b,34,5,3,3,'hay_block[axis=y]',2);pallet(b,34,11,3,3,'white_wool',1);
    b.box(33,3,17,37,3,18,'smooth_quartz_slab[type=bottom,waterlogged=false]');
    b.post(33,18,2,white);b.post(37,18,2,white);barrel(b,35,1,18);
    stripe(b,12,31,27,35);b.reserve('货物收购终端与净水设备交接',13,32,26,35,5);
    for(const x of [1,31]){b.post(x,35,3,white);b.set(x,4,35,'sea_lantern');}
    return b;
  }
  return [office(),ponds(),sorting(),breeding(),shipping(),receiving()];
};
