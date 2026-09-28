// Four independent architectural programs. Share geometry primitives, not building plans.
module.exports=(H,station)=>{
 const {Building,barrel,hanger,gable}=H;
 const W='white_concrete',B='blue_concrete',Q='smooth_quartz',D='polished_deepslate',K='polished_blackstone',C='cyan_terracotta',P='purple_terracotta',S='stone_bricks',L='spruce_planks',R='waxed_exposed_cut_copper';
 const make=(id,title,w,d,notes,floor=0)=>{const b=new Building(id,title,w,d,notes);b.floorY=floor;return b;};
 const rect=(b,x1,z1,x2,z2,y=0,m='smooth_stone')=>b.box(x1,y,z1,x2,y,z2,m);
 const reserve=(b,label,x1,z1,x2,z2,floor=0,h=3)=>b.reserved.push({label,min:[x1,floor+1,z1],max:[x2,floor+h,z2]});
 function line(b,a,c,m,r=0){const n=Math.max(...a.map((v,i)=>Math.abs(v-c[i])));for(let i=0;i<=n;i++){const v=a.map((x,j)=>Math.round(x+(c[j]-x)*i/Math.max(n,1)));b.box(v[0]-r,v[1],v[2]-r,v[0]+r,v[1],v[2]+r,m);}}
 function shape(b,test,y1,y2,m){for(let x=0;x<b.w;x++)for(let z=0;z<b.d;z++)if(test(x,z))b.box(x,y1,z,x,y2,z,m);}
 const oct=(cx,cz,r)=>(x,z)=>Math.max(Math.abs(x-cx),Math.abs(z-cz))<=r&&Math.abs(x-cx)+Math.abs(z-cz)<=Math.floor(r*1.45);
 const clip=(x1,z1,x2,z2,c)=>(x,z)=>x>=x1&&x<=x2&&z>=z1&&z<=z2&&Math.min(x-x1,x2-x)+Math.min(z-z1,z2-z)>=c;
 function border(b,test,y,m){shape(b,(x,z)=>test(x,z)&&[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!test(x+dx,z+dz)),y,y,m);}
 function wall(b,test,floor,height,m,glass){
  for(let y=floor+1;y<=floor+height;y++)border(b,test,y,glass&&y>=floor+2&&y<=floor+4?glass:m);
 }
 function door(b,x,z,y=0,width=3){b.clear(x-Math.floor(width/2),y+1,z,x+Math.floor(width/2),y+3,z);}
 function table(b,x,z,w=3,y=0,m=D){b.box(x,y+1,z,x+w-1,y+1,z+1,m);for(let i=0;i<w;i++)b.set(x+i,y+2,z+1,i%2?'black_concrete':'sea_lantern');}
 function crate(b,x,z,m,y=0){b.box(x,y+1,z,x+2,y+2,z+2,m);b.box(x,y+3,z,x+2,y+3,z,'spruce_slab[type=bottom,waterlogged=false]');}
 function casework(b,x,z,m,y=0){b.box(x,y+1,z,x+2,y+1,z+2,D).box(x,y+2,z,x+2,y+4,z+2,'glass').set(x+1,y+2,z+1,m).set(x+1,y+3,z+1,m).box(x,y+5,z,x+2,y+5,z+2,Q);}
 function mast(b,x,z,y,h,m='iron_bars'){b.box(x,y+1,z,x,y+h,z,m);b.box(x-2,y+h-2,z,x+2,y+h-2,z,'iron_bars');b.set(x,y+h+1,z,'sea_lantern');}
 function hMark(b,cx,cz,y,m){rect(b,cx-5,cz-5,cx-4,cz+5,y,m);rect(b,cx+4,cz-5,cx+5,cz+5,y,m);rect(b,cx-3,cz-1,cx+3,cz+1,y,m);}
 function landing(b,x1,z1,x2,z2,y,m){border(b,(x,z)=>x>=x1&&x<=x2&&z>=z1&&z<=z2,y,m);for(const x of [x1,x2])for(const z of [z1,z2])b.set(x,y,z,'sea_lantern');reserve(b,'露天航空净空',x1,z1,x2,z2,y,14);}
 function stair(b,x1,x2,z,y,steps,m='polished_deepslate'){for(let i=0;i<steps;i++)b.box(x1,y+i,z+i,x2,y+i,z+i,`${m}_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]`);}
 function capsule(b,x1,z1,x2,z2,h=6){
  const t=clip(x1,z1,x2,z2,2);shape(b,t,0,0,'smooth_stone');wall(b,t,0,h,W,'light_blue_stained_glass');border(b,t,1,B);border(b,t,h,W);
  for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)if(t(x,z))b.set(x,h+1+Math.min(1,Math.floor(Math.min(x-x1,x2-x)/2)),z,W);
  for(const z of [z1+3,z2-3])for(const x of [x1,x2])b.box(x,1,z,x,h,z,'light_gray_concrete');
 }
 function link(b,x1,z1,x2,z2,h=4){rect(b,x1,z1,x2,z2);b.box(x1,1,z1,x1,h,z2,'glass').box(x2,1,z1,x2,h,z2,'glass');rect(b,x1,z1,x2,z2,h+1,W);}
 function octPod(b,cx,cz,r,h,m=Q,glass='cyan_stained_glass',floor=0){const t=oct(cx,cz,r);shape(b,t,floor,floor,D);wall(b,t,floor,h,m,glass);shape(b,t,floor+h+1,floor+h+1,m);border(b,t,floor+1,C);border(b,t,floor+h,C);}
 function awning(b,x1,z1,x2,z2,y){for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)b.set(x,y+Math.floor((x-x1)/5),z,(x+z)%7===0?'brown_wool':(Math.floor(x/3)%2?'orange_wool':'white_wool'));for(const x of [x1,x2])for(const z of [z1,z2])b.post(x,z,y+Math.floor((x-x1)/5)-1,'stripped_spruce_log[axis=y]');}
 function oldRoom(b,x1,z1,x2,z2,h){rect(b,x1,z1,x2,z2,0,S);for(const x of [x1,x2])b.box(x,1,z1,x,h,z2,S);for(const z of [z1,z2])b.box(x1,1,z,x2,h,z,S);for(let x=x1;x<=x2;x+=3)b.box(x,2,z2,x,Math.min(h,5),z2,'cracked_stone_bricks');}
 function shard(b,x1,z1,x2,z2,floor,roof,flip=false){
  const t=clip(x1,z1,x2,z2,2);shape(b,t,floor,floor,D);wall(b,t,floor,4,K,'purple_stained_glass');
  for(let x=x1;x<=x2;x++)for(let z=z1;z<=z2;z++)if(t(x,z)){
   const yy=roof+Math.floor((flip?x2-x:x-x1)/4);b.set(x,yy,z,D);
   if([[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!t(x+dx,z+dz)))b.box(x,floor+5,z,x,yy-1,z,K);
  }
  border(b,t,floor,P);
 }

 function field(){
  const a=make('field_service_pod','双舱科考登记院',31,29,'不对称 U 形白色实验舱围合露天登记院，后部玻璃连廊连接长短两翼；侧置通讯桅杆。');
  rect(a,5,2,25,25);capsule(a,2,7,11,26,6);capsule(a,19,13,28,26,7);link(a,11,21,19,25);a.clear(11,1,22,11,3,24).clear(19,1,22,19,3,24);door(a,6,7);door(a,23,13);
  table(a,4,22,4);table(a,21,22,4);a.box(3,1,16,3,3,21,'bookshelf');rect(a,12,3,18,5,5,B);a.post(12,4,4,'iron_bars');a.post(18,4,4,'iron_bars');mast(a,28,4,0,15);
  for(const [x,z] of [[6,16],[23,19]])hanger(a,x,z,7,5);
  reserve(a,'主信息柜',4,10,6,12);reserve(a,'许可证注册终端',7,17,9,19);reserve(a,'仓库信息柜',21,16,24,18);

  const b=make('sample_sorting_lab','十字连廊四舱样本实验室',33,31,'四个切角采样舱围绕南北玻璃脊廊，岩芯、微生物、遗迹切片、末地样本各占独立舱；屋顶深蓝设备板。');
  link(b,12,2,20,28,5);b.box(12,1,2,20,5,2,'glass');door(b,16,2);
  for(const [x,z,m] of [[2,4,'tuff'],[21,4,'moss_block'],[2,18,'chiseled_stone_bricks'],[21,18,'end_stone']]){
   capsule(b,x,z,x+9,z+10,6);const edge=x===2?11:21;rect(b,11,z+3,21,z+6);b.clear(edge,1,z+3,edge,3,z+6);b.clear(x===2?12:20,1,z+3,x===2?12:20,3,z+6);
   casework(b,x+3,z+6,m);table(b,x+3,z+2,4);rect(b,x+2,z+2,x+7,z+5,9,'blue_concrete');
  }
  reserve(b,'样本交接台',14,24,18,27);

  const c=make('instrument_hangar','弧顶野外无人机机库',35,35,'长向金属肋骨与弧形筒拱屋盖，入口19格宽、9格高；两侧维修架，前端开放整备坪。');
  rect(c,2,1,32,33);for(let x=3;x<=31;x++){
   const top=7+Math.floor(7*Math.sqrt(Math.max(0,1-((x-17)/14)**2)));
   for(let z=8;z<=32;z++)c.set(x,top,z,(z-8)%6===0?'iron_block':'light_gray_concrete');
   c.box(x,1,32,x,top-1,32,(x>11&&x<23)?'blue_concrete':W);c.box(x,1,8,x,top-1,8,W);
  }
  for(const x of [3,31])c.box(x,1,8,x,6,32,W).box(x,2,10,x,4,30,'light_blue_stained_glass');c.clear(8,1,8,26,9,8);
  for(const x of [4,28])for(const z of [14,25]){table(c,x,z,3);c.box(x,3,z+3,x+2,3,z+4,B);c.box(x-1,4,z+3,x+3,4,z+3,'iron_bars');}
  for(const z of [12,22,30])hanger(c,17,z,14,11);reserve(c,'中央检修区',9,10,25,30,0,9);

  const d=make('observation_platform','抛物面天线与阶梯观测台',25,29,'低矮气象舱、可登临的阶梯观测台和大型抛物面天线形成高低对比；属于外围科研设施。');
  capsule(d,1,1,10,8,4);door(d,5,1);rect(d,2,9,8,16);stair(d,3,6,9,0,9,'stone_brick');rect(d,3,18,22,26,8,W);
  for(const x of [7,20])for(const z of [19,25])d.box(x,0,z,x,7,z,'light_gray_concrete');
  d.box(12,9,20,14,11,22,D);for(let dx=-6;dx<=6;dx++)for(let dz=-6;dz<=6;dz++)if(dx*dx+dz*dz<=36)d.set(13+dx,12+Math.floor((dx*dx+dz*dz)/10),20+dz,W);
  d.box(13,13,20,13,19,20,'iron_bars');d.set(13,20,20,'sea_lantern');for(const x of [3,22])d.box(x,9,18,x,9,26,'glass');d.box(4,9,26,21,9,26,'glass');mast(d,22,9,0,13);

  const e=make('sample_shipping_apron','样本快运整备坪',35,39,'切角长甲板与单侧样本交接舱，23×25格开放起降区；深蓝 H 标与后部器材操作带。');
  shape(e,clip(1,1,33,37,4),0,0,'smooth_stone');landing(e,4,4,26,28,0,W);hMark(e,15,16,0,B);capsule(e,27,28,33,37,4);door(e,30,28);crate(e,2,33,B);reserve(e,'装载机与交接',10,32,23,36);

  const f=make('instrument_receiving_apron','野外短跑道接收坪',31,45,'狭长直线跑道与末端仪器棚，21×31格开放进出空间；两侧地灯、轴线和端部条纹标识。');
  rect(f,1,1,29,43);landing(f,5,3,25,33,0,W);for(let z=6;z<=29;z+=6)rect(f,15,z,15,z+2,0,W);for(const z of [4,32])for(const x of [8,11,18,21])rect(f,x,z,x+1,z+1,0,B);
  capsule(f,2,36,11,43,4);door(f,6,36);crate(f,25,38,B);reserve(f,'仪器卸载与验收',14,36,23,42);
  return [a,b,c,d,e,f];
 }

 function phase(){
  const a=make('observation_record_pod','环廊相位观测中心',33,35,'八角环形营业廊包围玻璃相位井，冷白环盖与中央观测冠形成同心轮廓；柜面沿可正常通行的环廊布置。');
  const outer=oct(16,18,14),inner=oct(16,18,8);shape(a,outer,0,0,D);wall(a,outer,0,6,Q,'cyan_stained_glass');wall(a,inner,0,6,Q,'glass');shape(a,(x,z)=>outer(x,z)&&!inner(x,z),7,7,Q);border(a,outer,6,C);border(a,inner,7,C);
  rect(a,13,0,19,5,0,D);door(a,16,4,0,5);octPod(a,16,18,3,10,D,'cyan_stained_glass');a.box(16,1,18,16,9,18,'amethyst_block');border(a,oct(16,18,6),13,Q);mast(a,16,18,11,5);
  for(const [x,z] of [[6,16],[24,16],[14,29]])table(a,x,z,3);reserve(a,'主信息柜',10,7,12,9);reserve(a,'仓库信息柜',20,7,22,9);

  const b=make('phase_supply_vault','相位储罐与稳相环组',33,31,'独立设备构筑物：高位封闭液罐与外露晶粒稳相环并列，管线、阀门外观和前部桶装交接台均开放布置。');
  rect(b,2,2,30,28,0,D);
  shape(b,oct(9,19,6),1,2,K);shape(b,oct(9,19,5),3,13,'black_concrete');shape(b,oct(9,19,4),14,14,Q);for(const y of [4,8,12])border(b,oct(9,19,5),y,C);
  for(const x of [4,14])b.box(x,1,19,x,14,19,Q);b.box(9,15,19,9,17,19,D);b.box(9,3,12,9,3,14,C);b.box(9,1,10,9,3,12,C);
  shape(b,oct(24,20,3),1,2,K);b.box(23,3,19,25,10,21,'amethyst_block');for(const y of [3,7,11])border(b,oct(24,20,6),y,Q);for(const x of [18,30])b.box(x,1,20,x,11,20,C);
  for(const x of [5,9,13])barrel(b,x,1,5);table(b,23,6,4);reserve(b,'桶装与晶粒交接',14,5,20,10);

  const c=make('anomaly_acceptance_lab','三叶式异常隔离实验室',33,33,'三个独立八角隔离舱围绕中心分流厅展开，三类异常样本逐舱接收；中央十字走廊连接各舱，顶冠高度各异。');
  for(const [x,z,r,h,m] of [[6,11,5,7,'chiseled_quartz_block'],[26,11,5,9,'crying_obsidian'],[16,26,5,8,'amethyst_block']]){octPod(c,x,z,r,h);casework(c,x-1,z+1,m);}
  octPod(c,16,16,6,5);rect(c,5,10,27,15,0,D);rect(c,13,1,19,24,0,D);
  c.clear(9,1,12,23,3,14).clear(14,1,20,18,3,22);c.box(13,1,1,13,4,11,Q).box(19,1,1,19,4,11,Q);rect(c,13,1,19,11,5,Q);c.clear(14,1,10,18,3,12);
  reserve(c,'中心验收台',14,14,18,17);

  const d=make('research_support_store','弧形保障设备与散热阵列',31,33,'开放式马蹄设备架，两翼为倾斜散热片与数据列柜，后弧为培养液柱；少量检修遮片替代完整房屋屋盖。');
  const o=oct(15,18,13),i=oct(15,18,7),cut=(x,z)=>!(z<15&&x>8&&x<22),t=(x,z)=>o(x,z)&&!i(x,z)&&cut(x,z);
  shape(d,t,0,0,D);border(d,t,1,C);rect(d,4,3,8,13,0,D);rect(d,22,3,26,13,0,D);
  for(const x of [3,25])for(const z of [12,18,24]){d.post(x,z,7,D);for(let n=0;n<4;n++)d.box(x+n,4+n,z,x+n,5+n,z+1,n%2?'iron_block':C);}
  for(const x of [10,15,20]){shape(d,oct(x,28,2),1,5,'lime_stained_glass');d.box(x,1,28,x,4,28,'lime_terracotta');shape(d,oct(x,28,2),6,6,Q);}
  table(d,5,6,3);table(d,23,6,3);casework(d,12,19,'end_stone');reserve(d,'保障物资接收',5,9,7,11);reserve(d,'环境样本交接',23,9,25,11);

  const e=make('phase_shipping_apron','八角稳相航空甲板',39,39,'八角厚边甲板、同心定位环及四角侧置稳定器；中央25×25格区域完全露天。');
  shape(e,oct(19,19,18),0,0,D);border(e,oct(19,19,17),0,C);border(e,oct(19,19,12),0,Q);landing(e,7,7,31,31,0,Q);rect(e,18,15,20,23,0,C);rect(e,15,18,23,20,0,C);
  for(const x of [3,35])for(const z of [12,26]){e.box(x,1,z,x,4,z,D);e.set(x,5,z,'sea_lantern');}reserve(e,'封存物资装载',13,33,25,36);

  const f=make('anomaly_receiving_apron','双翼隔离接收甲板',43,37,'蝶翼外轮廓包围中央23×25格落地区，左右检疫短舱沿后缘展开，双向导引条对应接收与人员路线。');
  const wing=(x,z)=>clip(9,1,33,34,3)(x,z)||clip(1,18,41,35,4)(x,z);shape(f,wing,0,0,D);border(f,wing,0,C);landing(f,10,3,32,27,0,Q);
  for(const x of [15,27])for(let z=8;z<24;z+=5)rect(f,x,z,x+1,z+2,0,C);octPod(f,5,28,4,4);octPod(f,37,28,4,4);door(f,5,24);door(f,37,24);reserve(f,'隔离样本卸载',14,30,28,34);
  return [a,b,c,d,e,f];
 }

 function remnant(){
  const a=make('salvage_registration_shelter','旧门楼与加建登记市棚',33,31,'残存石门楼、偏置木斜屋顶和条纹篷棚围合营业场；旧构件厚重、加建构件轻薄，形成不规则街角。');
  rect(a,3,3,30,27,0,'mossy_cobblestone');oldRoom(a,3,14,12,27,11);door(a,7,14,0,5);for(const x of [3,6,9,12])a.box(x,12,27,x,13+x%2,27,'cracked_stone_bricks');
  oldRoom(a,13,16,29,27,5);gable(a,12,30,15,28,6,'spruce');door(a,20,16,0,5);awning(a,13,4,29,13,4);
  table(a,15,11,4,0,L);table(a,24,11,4,0,L);a.box(4,1,23,4,3,26,'bookshelf');for(const z of [18,22,26])barrel(a,28,1,z);
  reserve(a,'主信息柜',15,6,17,8);reserve(a,'仓库信息柜',23,6,26,8);reserve(a,'协会注册终端',6,17,9,20);

  const b=make('relic_custody_room','旧礼堂改造遗物库',31,33,'高脊旧礼堂的石扶壁、铜皮修补与三座内嵌保管龛；中部为完整长廊，三种遗物各有独立围护。');
  rect(b,2,2,28,31,0,'mossy_stone_bricks');oldRoom(b,4,6,26,29,6);gable(b,3,27,5,30,7,'spruce');door(b,15,6,0,7);
  for(const x of [3,27])for(const z of [8,15,22,28]){b.box(x,1,z,x,5,z+1,S);b.box(x,6,z,x,7,z,'stone_brick_slab[type=bottom,waterlogged=false]');}
  for(let x=18;x<=25;x++)for(let z=17;z<=25;z++)b.set(x,7+Math.floor(Math.min(x-3,27-x)/2),z,R);
  for(const [x,m] of [[6,R],[13,'chiseled_quartz_block'],[20,'lodestone']]){b.box(x-1,1,22,x-1,5,28,S);b.box(x+4,1,22,x+4,5,28,S);casework(b,x,25,m);}
  for(const z of [12,19,26])hanger(b,15,z,12,6);b.box(7,2,6,10,4,6,'orange_stained_glass');b.box(20,2,6,23,4,6,'orange_stained_glass');

  const c=make('appraisal_workshop','桁架拆解吊机与鉴定台',35,31,'独立大型回收吊机：四腿斜撑塔架、三角桁架悬臂、配重与垂吊钩，下方是露天拆解台；侧边仅设小型鉴定篷。');
  rect(c,1,2,33,29,0,'cobblestone');
  for(const x of [5,11])for(const z of [19,25]){c.box(x,1,z,x+1,2,z+1,S);line(c,[x,3,z],[8,16,22],R);}
  c.box(7,3,21,9,17,23,R);line(c,[3,17,22],[29,17,9],R);line(c,[3,20,22],[29,20,9],R);for(let n=0;n<6;n++){const x=3+n*4,z=22-n*2;line(c,[x,17,z],[x+4,20,z-2],'iron_block');}
  c.box(2,16,21,5,19,24,D);c.box(28,7,9,28,19,9,'chain[axis=y]');c.box(27,6,9,29,6,9,K);c.set(29,7,9,K);
  table(c,22,13,6,0,S);c.set(25,3,13,'anvil');awning(c,2,3,13,12,4);table(c,4,9,6,0,L);casework(c,5,4,'chiseled_stone_bricks');crate(c,23,24,R);
  reserve(c,'材料鉴定交接',15,4,21,12);

  const d=make('salvage_ruin','破损拱廊与坠落机械残骸',35,33,'半圆断墙围住斜插铜质机械残骸，旧门洞封闭、拱廊残缺；石瓦砾与锈铜形成可独立布置的遗迹景观。');
  shape(d,oct(17,18,15),0,0,'mossy_cobblestone');for(let x=2;x<=32;x++)for(let z=8;z<=31;z++)if(oct(17,18,15)(x,z)&&!oct(17,18,13)(x,z)&&z>17)d.box(x,1,z,x,3+(x*3+z)%8,z,(x+z)%3?S:'cracked_stone_bricks');
  for(const z of [10,18,26]){d.box(4,1,z,4,8,z,S);d.box(12,1,z,12,8,z,S);line(d,[4,8,z],[8,12,z],S);line(d,[8,12,z],[12,8,z],S);}
  d.box(5,1,27,11,7,28,K);for(let n=0;n<12;n++){const x=16+Math.floor(n/2),z=10+n,y=2+Math.floor(n*.7);d.box(x,y,z,x+4,y+2,z,R);if(n%3===0)d.box(x-1,y+1,z,x+5,y+1,z,'iron_block');}
  line(d,[24,1,6],[29,3,13],'cracked_stone_bricks',1);crate(d,18,26,'waxed_weathered_cut_copper');

  const e=make('relic_shipping_apron','旧石码头加建航空栈台',39,35,'木梁托起的回收甲板接入单侧旧石码头，25×25格落地区与旁侧石砌交接角形成清晰新旧边界；作业面Y=2。',2);
  rect(e,2,3,29,31,2,L);rect(e,30,9,37,32,2,S);for(const x of [3,9,17,25,29])for(const z of [5,17,29])e.box(x,0,z,x,1,z,'stripped_spruce_log[axis=y]');
  stair(e,13,17,0,0,2,'stone_brick');rect(e,13,2,17,3,2,L);landing(e,4,5,28,29,2,'white_wool');hMark(e,16,17,2,'yellow_concrete');
  for(const z of [12,21,29])crate(e,33,z,R,2);e.box(31,3,32,37,6,32,'cracked_stone_bricks');reserve(e,'遗物装载操作',30,13,32,27,2,4);

  const f=make('salvage_receiving_apron','拼补钢板探索物资接收场',37,41,'不规则边缘的拼补钢木起降场，后部单侧篷布交接棚与散置工具箱；装饰集中在落地区外。');
  const t=clip(1,1,35,39,3);shape(f,t,0,0,L);for(let x=1;x<36;x++)for(let z=1;z<40;z++)if(t(x,z)&&(Math.floor(x/5)+Math.floor(z/7))%3===0)f.set(x,0,z,'light_gray_concrete');
  landing(f,6,4,30,28,0,'yellow_concrete');hMark(f,18,16,0,'white_wool');awning(f,2,32,14,38,4);crate(f,29,34,R);reserve(f,'探索物资卸货',16,32,26,38);
  return [a,b,c,d,e,f];
 }

 function far(){
  const a=make('stable_trade_cabin','悬挑双楔稳定交易舱',35,33,'两块横向错位的楔形舱体搭接于细长悬挑甲板，侧面独立黑石竖片形成剪影；实际营业区同处Y=2的稳定地面。',2);
  rect(a,12,2,18,29,2,D);rect(a,3,13,32,22,2,D);shard(a,5,6,20,23,2,8);shard(a,18,16,32,29,2,9,true);
  a.clear(18,3,18,20,5,21);door(a,14,6,2,5);stair(a,12,17,0,0,2);rect(a,12,2,17,6,2,D);a.box(2,1,18,3,16,25,K).box(4,6,20,4,12,24,P);a.box(7,0,15,8,1,16,K).box(27,0,24,28,1,25,K);
  table(a,8,19,4,2);table(a,25,25,4,2);reserve(a,'主信息柜',8,10,11,13,2);reserve(a,'仓库信息柜',25,19,28,22,2);

  const b=make('finite_anomaly_vaults','错层双楔异常保管舱',35,35,'前低后高两座斜切保管舱由侧向台阶联桥连接，分别收容非欧构件与时滞晶簇；下舱地面Y=2，上舱Y=5。',2);
  shard(b,2,6,14,24,2,8);shard(b,21,15,32,31,5,12,true);rect(b,6,2,10,8,2,D);stair(b,6,10,0,0,2);door(b,8,6,2,3);
  rect(b,12,9,19,13,2,D);b.clear(14,3,10,14,5,12);stair(b,16,19,13,2,3);rect(b,16,16,23,21,5,D);b.clear(21,6,17,21,8,20);
  casework(b,6,19,'chiseled_quartz_block',2);casework(b,26,25,'amethyst_block',5);b.box(22,0,26,23,4,27,K);b.box(6,0,21,7,1,22,K);
  b.floorDescription='下舱与入口甲板 Y=2；上舱及后部联桥 Y=5，台阶连接两层。';

  const c=make('phase_receiving_cabin','开放式双叉悬臂接收架',33,31,'无房屋外壳的接收构筑物：两组错位悬臂框架跨过物资托座，深色容器和晶粒分台保管，人员沿中央折线甲板交接。',2);
  rect(c,2,4,15,18,2,D);rect(c,16,15,30,28,2,D);rect(c,10,12,21,21,2,D);
  for(const [x,z,h,dx] of [[3,15,15,9],[29,24,12,-10]]){c.box(x,0,z,x+1,h,z+1,K);line(c,[x,h,z],[x+dx,h-3,z-8],D);line(c,[x,h-5,z],[x+dx,h-3,z-8],P);c.box(x+dx,h-6,z-8,x+dx,h-3,z-8,'chain[axis=y]');}
  rect(c,5,2,11,5,2,D);stair(c,5,11,0,0,2);crate(c,6,10,'black_concrete',2);casework(c,24,22,'amethyst_block',2);rect(c,17,12,26,14,2,P);reserve(c,'相位物资交接',12,15,20,18,2,4);

  const d=make('anomaly_outer_shell','断裂菱环与斜向悬空碎片',37,37,'高耸的断裂菱形环与侧向倾斜副框交错，碎片离地悬置，下方断桥只作景观；与稳定营业甲板独立摆放。');
  for(const [p1,p2] of [[[4,11,23],[17,27,23]],[[17,27,23],[32,13,23]],[[32,13,23],[21,3,23]],[[17,5,23],[4,11,23]]])line(d,p1,p2,K,1);
  line(d,[7,12,22],[17,24,22],P);line(d,[17,24,22],[28,14,22],Q);
  for(const [p1,p2] of [[[23,3,7],[23,20,17]],[[23,20,17],[23,10,32]],[[23,10,32],[23,3,7]]])line(d,p1,p2,D);
  for(const [x,y,z] of [[5,16,10],[28,19,8],[11,5,30],[31,8,17]]){d.box(x,y,z,x+2,y+2,z+2,'crying_obsidian');d.set(x+1,y+3,z+1,Q);}
  rect(d,13,1,19,12,0,D);rect(d,13,9,21,13,1,D);d.box(17,1,17,20,2,20,K);

  const e=make('finite_goods_shipping_apron','箭首悬挑出货甲板',41,39,'箭首形薄甲板与下悬支脊，落地区偏后布置为23×23格，靠边导向灯与后部出货带保持水平；作业面Y=2。',2);
  const t=(x,z)=>z>=1&&z<=36&&x>=Math.max(2,20-Math.floor(z*1.4))&&x<=Math.min(38,20+Math.floor(z*1.4));shape(e,t,2,2,D);border(e,t,2,P);rect(e,18,2,22,35,0,K);rect(e,10,15,30,20,1,K);
  landing(e,9,12,31,34,2,Q);hMark(e,20,23,2,P);rect(e,15,35,25,38,2,D);reserve(e,'有限物资装载',15,35,25,38,2,5);e.entrance='south (+Z), deck Y=2';

  const f=make('phase_receiving_apron','单侧悬臂相位接收甲板',43,35,'单侧厚支座托出偏心落地翼，另一侧是较窄接收脊；25×25格开放甲板与支座之间以细白线界定路线。',2);
  shape(f,clip(13,1,41,33,4),2,2,D);rect(f,2,8,17,30,2,K);rect(f,3,12,6,27,0,K);rect(f,4,10,12,29,1,K);landing(f,15,5,39,29,2,Q);hMark(f,27,17,2,P);
  shard(f,1,21,11,32,2,7);door(f,6,21,2,3);reserve(f,'相位物资卸载',4,10,11,18,2,5);rect(f,5,2,10,10,2,K);stair(f,5,10,0,0,2);
  return [a,b,c,d,e,f];
 }
 return ({field_station:field,phase_station:phase,remnant_exchange:remnant,far_reach_exchange:far}[station]||(()=>{throw Error('Unknown redesign station '+station);}))();
};
