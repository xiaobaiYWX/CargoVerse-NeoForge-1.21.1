// Resource station family: reusable construction primitives, distinct architectural programs.
module.exports=(helpers,station)=>{
 const {Building,doubleDoor,hanger,barrel,gable}=helpers;
 const palettes={
 field_station:{base:'stone_bricks',floor:'smooth_stone',wall:'white_concrete',frame:'light_gray_concrete',accent:'blue_concrete',glass:'light_blue_stained_glass',roof:'smooth_quartz'},
 phase_station:{base:'polished_blackstone',floor:'smooth_stone',wall:'smooth_quartz',frame:'polished_deepslate',accent:'cyan_terracotta',glass:'cyan_stained_glass',roof:'smooth_quartz'},
 remnant_exchange:{base:'mossy_stone_bricks',floor:'stone_bricks',wall:'stone_bricks',frame:'stripped_spruce_log[axis=y]',accent:'waxed_exposed_cut_copper',glass:'glass',roof:'spruce_planks'},
 far_reach_exchange:{base:'polished_blackstone_bricks',floor:'polished_deepslate',wall:'gray_concrete',frame:'polished_blackstone',accent:'purple_terracotta',glass:'purple_stained_glass',roof:'deepslate_tiles'},
 default:{base:'stone_bricks',floor:'oak_planks',wall:'oak_planks',frame:'stripped_oak_log[axis=y]',accent:'green_terracotta',glass:'glass',roof:'spruce_planks'}
 };
 const p=palettes[station];if(!p)throw Error('Unknown resource family');
 function init(id,title,w,d,notes){const b=new Building(id,title,w,d,notes);b.box(0,0,1,w-1,0,d-1,p.base).box(1,0,2,w-2,0,d-2,p.floor);const c=Math.floor(w/2);b.box(c-2,0,0,c+2,0,0,'stone_brick_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]');return b;}
 function room(b,x1,z1,x2,z2,h=6){
  for(const x of [x1,x2])b.box(x,1,z1,x,h,z2,p.wall);
  for(const z of [z1,z2])b.box(x1,1,z,x2,h,z,p.wall);
  for(const x of [x1,x2])for(const z of [z1,z2])b.post(x,z,h,p.frame);
  for(const x of [x1,x2])for(let z=z1+2;z<z2-2;z+=5)b.box(x,2,z,x,4,z+2,p.glass);
  for(const z of [z1,z2])b.box(x1,h,z,x2,h,z,p.accent);
 }
 function flat(b,x1,z1,x2,z2,y){b.box(x1,y,z1,x2,y,z2,p.roof);for(const z of [z1,z2])b.box(x1,y,z,x2,y,z,p.accent);}
 function entrance(b,c,z){doubleDoor(b,c-1,z,'spruce');b.box(c-2,3,z,c+1,3,z,p.accent);}
 function mark(b,c,y,z){b.box(c-2,y,z,c+2,y+2,z,p.accent);b.set(c,y+1,z,'sea_lantern');}
 function rail(b,x1,z1,x2,z2){b.box(x1,1,z1,x2,1,z2,'polished_blackstone_wall');}
 function antenna(b,x,z,start=0,h=12){b.box(x,start+1,z,x,start+h,z,'iron_bars');b.box(x-2,start+h-2,z,x+2,start+h-2,z,'iron_bars');b.set(x,start+h+1,z,'sea_lantern');}
 function glassCase(b,x,z,item){b.box(x,1,z,x+3,1,z+3,p.frame).box(x,2,z,x+3,4,z+3,p.glass);b.box(x+1,2,z+1,x+2,3,z+2,item);b.box(x,5,z,x+3,5,z+3,p.roof);}
 function racks(b,x,z,material){for(let y=1;y<=5;y+=2){b.box(x,y,z,x+4,y,z+3,p.frame);if(y<5)b.box(x+1,y+1,z+1,x+3,y+1,z+2,material);}for(const dx of [0,4])b.post(x+dx,z,5,p.frame);}
 function counter(b,x,z,w=4){b.box(x,1,z,x+w-1,1,z,p.frame).box(x,2,z,x+w-1,2,z,'smooth_stone_slab[type=bottom,waterlogged=false]');}
 function office(id,title,notes,kind='normal'){
  const b=init(id,title,27,27,notes);room(b,3,6,23,24);flat(b,2,5,24,25,7);entrance(b,13,6);mark(b,13,5,6);
  b.box(10,7,13,16,7,18,p.glass);flat(b,4,2,22,4,4);for(const x of [4,22])b.post(x,2,3,p.frame);
  counter(b,6,14);counter(b,17,14);for(const x of [6,18]){b.box(x,1,20,x+2,1,22,'spruce_planks');b.set(x+1,2,22,'potted_fern');}
  b.box(4,1,18,4,3,23,'bookshelf');for(const z of [17,20,23])barrel(b,22,1,z);
  for(const x of [8,18])for(const z of [10,20])hanger(b,x,z,7,5);
  b.reserve('主信息柜',6,10,8,12);b.reserve('仓库信息柜',18,10,20,12);b.reserve('登记或业务扩展',11,20,12,22);
  if(kind==='field'){antenna(b,6,22,7,5);b.box(20,8,19,22,8,22,'blue_concrete');}
  if(kind==='salvage'){for(let x=4;x<23;x+=4)b.box(x,3,24,x+1,5,24,'cracked_stone_bricks');b.box(3,2,9,3,4,12,'waxed_exposed_cut_copper');}
  if(kind==='far'){for(const x of [1,25]){b.box(x,1,4,x,9,20,p.frame);b.set(x,10,17,'crying_obsidian');}rail(b,0,5,0,26);rail(b,26,5,26,26);}
  return b;
 }
 function storage(id,title,items,notes){
  const b=init(id,title,29,29,notes);room(b,2,5,26,26,7);flat(b,1,4,27,27,8);entrance(b,14,5);mark(b,14,6,5);
  for(let i=0;i<items.length;i++){const x=i%2?20:4,z=i<2?9:19;racks(b,x,z,items[i]);}
  b.box(13,0,6,15,0,26,p.accent);for(const z of [9,18,25])hanger(b,14,z,8,5);
  b.box(12,1,24,16,1,25,'crafting_table');return b;
 }
 function acceptance(id,title,items,notes){
  const b=init(id,title,29,27,notes);room(b,2,5,26,24,7);flat(b,1,4,27,25,8);entrance(b,14,5);
  for(let i=0;i<items.length;i++){const x=4+i*7;glassCase(b,x,14,items[i]);b.box(x,1,9,x+3,1,10,'smooth_stone');}
  b.box(4,8,13,24,8,18,p.glass);counter(b,5,21,5);counter(b,20,21,4);
  for(const x of [7,21])hanger(b,x,11,8,5);b.reserve('样本验收台',12,8,16,11);mark(b,14,6,5);return b;
 }
 function apron(id,title,notes,receive=false){
  const b=init(id,title,37,37,notes);b.box(2,0,2,30,0,30,p.floor);
  for(let x=5;x<=27;x++)for(let z=5;z<=27;z++)if(Math.max(Math.abs(x-16),Math.abs(z-16))===11)b.set(x,0,z,receive?'yellow_concrete':'white_concrete');
  b.box(12,0,11,13,0,21,p.accent).box(19,0,11,20,0,21,p.accent).box(14,0,15,18,0,17,p.accent);
  for(const x of [4,28])for(const z of [4,28])b.set(x,0,z,'sea_lantern');
  for(const z of [6,12,18,24]){barrel(b,34,1,z);b.set(35,1,z,p.accent);}
  b.box(32,4,4,35,4,26,p.roof);for(const z of [4,26])b.post(35,z,3,p.frame);
  for(const x of [1,31]){b.post(x,35,3,p.frame);b.set(x,4,35,'sea_lantern');}
  b.reserve('航空停机区',5,5,27,27,12);b.reserve(receive?'卸载机与接收操作':'装载机与出货操作',12,32,27,35,5);
  return b;
 }
 function observation(){
  const b=init('observation_platform','野外观测与气象平台',25,25,'独立安全观测台、气象杆、望远镜外观和采样支架，远离航空平台布置。');
  room(b,3,14,13,22,4);flat(b,2,13,14,23,5);entrance(b,8,14);b.box(4,1,20,11,1,21,'crafting_table');
  for(const x of [5,16]){b.post(x,7,3,p.frame);b.box(x-1,4,6,x+1,4,10,'blue_concrete');b.box(x-1,4,5,x+1,4,5,'glass');}
  antenna(b,20,20,0,12);rail(b,0,3,0,24);rail(b,24,3,24,24);rail(b,1,24,23,24);return b;
 }
 function droneHangar(){
  const b=init('instrument_hangar','仪器与无人机检修棚',31,33,'轻型高净空机库，21格宽、8格高入口，仪器台和无人机轮廓沿侧边，中央保持可通行。');
  room(b,2,8,28,30,9);flat(b,1,7,29,31,10);b.clear(5,1,8,25,8,8);b.box(12,10,12,18,10,27,'glass');
  for(const x of [4,24]){counter(b,x,17,3);for(const z of [12,23]){b.box(x,2,z,x+2,2,z+2,'blue_concrete');b.box(x-1,3,z+1,x+3,3,z+1,'iron_bars');b.box(x+1,3,z-1,x+1,3,z+3,'iron_bars');}}
  for(const x of [10,21])for(const z of [13,24])hanger(b,x,z,10,8);b.reserve('中央检修空间',9,10,22,28,7);return b;
 }
 function phaseRecord(){
  const b=office('observation_record_pod','观测记录与营业舱','冷白记录舱、独立营业柜面、深色基座、样本窗口及仪表外观。');
  b.box(5,2,23,10,3,23,'black_concrete');for(const x of [5,7,9])b.set(x,3,23,'sea_lantern');antenna(b,23,23,7,4);return b;
 }
 function salvageAppraisal(){
  const b=init('appraisal_workshop','材料鉴定与回收工作棚',25,27,'新加木雨棚与旧石墙分界明显，材料切片台、工具箱和侧置小吊架组成鉴定作业区。');
  room(b,2,14,22,24,5);flat(b,1,13,23,25,6);b.clear(10,1,14,14,4,14);
  flat(b,3,4,21,12,5);for(const x of [3,21])for(const z of [4,12])b.post(x,z,4,p.frame);
  for(const x of [5,16]){counter(b,x,9);b.set(x+1,3,9,'chiseled_stone_bricks');barrel(b,x,1,18);}
  b.post(23,22,10,'waxed_exposed_cut_copper');b.box(18,10,22,23,10,22,'waxed_exposed_cut_copper');b.box(18,7,22,18,9,22,'chain[axis=y]');
  return b;
 }
 function ruin(){
  const b=init('salvage_ruin','自带遗迹残构与封闭旧入口',29,29,'不依赖自然遗迹的断墙、锈色加固片、旧设备底座和封闭入口；外围景观不产生遗物。');
  for(let x=3;x<=25;x++)for(let z=5;z<=25;z++)if((x+3*z)%9===0)b.set(x,0,z,'mossy_cobblestone');
  for(const x of [4,24])for(let z=6;z<=25;z++){const h=2+(x+z*7)%7;b.box(x,1,z,x,h,z,(z%3)?'mossy_stone_bricks':'cracked_stone_bricks');}
  b.box(4,1,25,24,6,25,'cracked_stone_bricks').box(11,1,24,17,5,25,'polished_blackstone');
  b.box(10,1,23,10,7,24,'stone_bricks').box(18,1,23,18,7,24,'stone_bricks').box(10,7,23,18,7,24,'stone_bricks');
  for(const [x,z] of [[7,10],[19,11],[8,19]]){b.box(x,1,z,x+3,2,z+3,'stone_bricks');b.box(x+1,3,z+1,x+2,4,z+2,'waxed_weathered_cut_copper');}
  b.box(4,2,9,4,5,11,'waxed_exposed_cut_copper');return b;
 }
 function farVault(){
  const b=init('finite_anomaly_vaults','有限异常物资双保管舱',31,29,'非欧构件与时滞晶簇各设独立保管舱；中间水平通道，两个货物类别互不混放。');
  for(const [x1,x2] of [[2,12],[18,28]]){room(b,x1,5,x2,25,7);flat(b,x1-1,4,x2+1,26,8);entrance(b,Math.floor((x1+x2)/2),5);glassCase(b,x1+3,13,x1===2?'chiseled_quartz_block':'amethyst_block');}
  for(const x of [14,16])b.box(x,0,2,x,0,27,'sea_lantern');return b;
 }
 function anomalyShell(){
  const b=init('anomaly_outer_shell','错位环与悬空碎片壳体',31,31,'独立不可通行景观：错位环、悬空碎片与断桥外观；放置在营业和飞行通道之外。');
  for(let x=0;x<31;x++)for(let z=0;z<31;z++)if(x<5||x>25||z<5||z>25)b.set(x,0,z,'air');
  for(const [x,y,z,w,h] of [[4,3,8,17,12],[9,6,17,15,10],[13,2,24,13,12]]){
   b.box(x,y,z,x,y+h,z,p.frame).box(x+w,y,z,x+w,y+h,z,p.frame).box(x,y+h,z,x+w,y+h,z,p.frame).box(x,y,z,x+w,y,z,p.accent);
  }
  for(const [x,y,z] of [[3,10,21],[25,15,5],[7,18,15],[22,6,12]])b.box(x,y,z,x+2,y+1,z+2,'crying_obsidian');
  b.box(11,1,1,19,1,11,p.floor);return b;
 }
 function demo(){
  const a=init('demo_service_pavilion','演示营业与功能亭',21,19,'功能演示附属模块；木石农舍风格，主信息、仓库、注册、商店及制造台分别预留，保留宽调试通道。');
  room(a,2,4,18,16,4);gable(a,1,19,3,17,5,'spruce');entrance(a,10,4);
  a.reserve('主信息柜',4,6,5,7);a.reserve('仓库信息柜',15,6,16,7);a.reserve('注册终端',4,11,5,12);a.reserve('物品商店',14,11,16,12);a.reserve('制造台',8,12,11,14);
  const b=init('demo_goods_shed','默认商品陈列棚',19,19,'少量原矿、原木与鲜果代用陈列；用于默认测试点，不扩展为正式生产节点。');
  flat(b,1,2,17,17,5);for(const x of [2,16])for(const z of [3,16])b.post(x,z,4,p.frame);
  for(const [x,z,item] of [[3,6,'iron_ore'],[12,6,'oak_log[axis=y]'],[3,12,'melon']]){b.box(x,1,z,x+2,2,z+2,item);barrel(b,x+1,1,z+3);}
  const c=init('demo_dual_apron','演示双航空测试平台',43,27,'左右17×17格开放测试泊位，后部装卸接口留空，便于观察货柜和定位，不包含实际功能方块。');
  for(const x1 of [2,24]){for(let x=x1;x<=x1+16;x++)for(let z=3;z<=19;z++)if(x===x1||x===x1+16||z===3||z===19)c.set(x,0,z,'white_concrete');c.box(x1+4,0,7,x1+4,0,15,p.accent).box(x1+12,0,7,x1+12,0,15,p.accent).box(x1+5,0,11,x1+11,0,11,p.accent);c.reserve('装卸接口',x1+3,22,x1+13,25,5);}
  return [a,b,c];
 }
 switch(station){
 case 'field_station':return [office('field_service_pod','科考营业与登记舱','白色轻型舱、深蓝器材箱与外置天线，设注册、主信息和仓库业务预留。','field'),storage('sample_sorting_lab','样本整理与档案室',['tuff','moss_block','chiseled_stone_bricks','end_stone'],'岩芯、微生物、遗迹切片与末地样本按四组货架分柜展示。'),droneHangar(),observation(),apron('sample_shipping_apron','科考样本出货停机坪','23×23露天样本出货坪，侧边样本暂存，后部预留装载机。'),apron('instrument_receiving_apron','仪器与培养物接收平台','23×23露天卸货坪，仪器和培养物交接在侧后方。',true)];
 case 'phase_station':return [phaseRecord(),storage('phase_supply_vault','相位物资双区仓',['black_concrete','amethyst_block','black_concrete','amethyst_block'],'桶装虚空混合物用封闭深色货架表达，晶粒分列另一侧，仓库与露天出货坪配合。'),acceptance('anomaly_acceptance_lab','异常样本验收室',['chiseled_quartz_block','crying_obsidian','amethyst_block'],'记忆介质、非欧构件、时滞晶簇分设三个玻璃隔间，入口与营业动线保持正常几何。'),storage('research_support_store','研究保障与环境样本间',['lime_terracotta','black_concrete','end_stone','calcite'],'培养液、数据阵列和环境样本分区接收，不依赖真实异常机制。'),apron('phase_shipping_apron','相位物资露天出货坪','末地边缘用途的深色开放出货甲板，23×23停机区，灯具和货位避开中央。'),apron('anomaly_receiving_apron','异常样本航空接收坪','23×23开放接收坪，危险感仅体现在材料与侧边陈列。',true)];
 case 'remnant_exchange':return [office('salvage_registration_shelter','打捞营业与协会登记棚','旧石墙、锈色补片与新加营业雨棚，稳定地面上布置登记和信息柜预留。','salvage'),storage('relic_custody_room','遗物分架保管室',['waxed_exposed_cut_copper','chiseled_quartz_block','lodestone'],'合金残片、记忆介质、导航核心分架陈列，强调有限批次，不产生实际交易货物。'),salvageAppraisal(),ruin(),apron('relic_shipping_apron','遗物出货接驳停机坪','23×23露天接驳位，旧石与后补甲板相接，装货操作保留在稳定后侧。'),apron('salvage_receiving_apron','探索物资接收平台','材料切片与采样器的独立开放接收坪，外围可由作者连接遗迹。',true)];
 case 'far_reach_exchange':return [office('stable_trade_cabin','稳定营业与交易舱','深色水平甲板、完整营业舱、外围错位立架；实际设备与路线保持稳定。','far'),farVault(),storage('phase_receiving_cabin','相位物资接收保管舱',['black_concrete','amethyst_block'],'虚空混合物与末影晶粒分区保管，与有限异常物资舱独立。'),anomalyShell(),apron('finite_goods_shipping_apron','有限异常物资出货甲板','23×23露天航空停靠区，有限物资交接位在后方，外围异常壳体应另行放置。'),apron('phase_receiving_apron','远界相位物资接收甲板','23×23独立接收甲板，正常水平作业面，中央与上方不布置异常环架。',true)];
 case 'default':return demo();
 }
};
