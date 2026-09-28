const {line,rail,arch,oct}=require('./helpers.cjs');
const style={floor:'stone_bricks',frame:'stone_bricks',wall:'stone_bricks',color:'brown_terracotta',roof:'brown_terracotta',glass:'gray_stained_glass'};
function weather(t){for(const [k,v] of t.b.blocks)if(v==='stone_bricks'){const [x,y,z]=k.split(',').map(Number),n=(x*31+y*17+z*13)%23;if(n===0||n===3)t.b.blocks.set(k,'cracked_stone_bricks');else if(n===7&&y<10)t.b.blocks.set(k,'mossy_stone_bricks');}}
function roof(t,r,eave,rise){
 t.gable(r,eave,rise);for(const [key,v] of t.b.blocks){const [x,y,z]=key.split(',').map(Number);
  if(y>=eave-1&&x>=r[0]&&x<=r[2]&&z>=r[1]&&z<=r[3]&&(v===t.M.roof||v===t.slab))t.b.blocks.set(key,(z>=r[1]+5&&z<=r[1]+12)?'orange_terracotta':'brown_terracotta');
 }
}
module.exports=create=>{
 const out=[];
 {
  const t=create('salvage_registration_shelter','旧门楼与加建登记市棚',47,37,'残缺厚石门楼与后加木构市棚围合营业庭院；高低坡顶与轻薄条纹雨棚形成明确的新旧边界。',style),{b}=t;
  t.box([4,5,7,12],5,22,'stone_bricks');t.box([14,5,18,12],5,27,'stone_bricks');
  arch(t,7,14,5,11,16,'stone_bricks',8);
  for(const [x,z,h] of [[4,5,24],[7,10,23],[14,6,30],[18,11,29]])t.box([x,z,x,z+1],23,h,'stone_bricks');
  for(const x of [4,7,14,18]){t.column(x,4,x<10?21:27);t.column(x,13,x<10?21:27);}
  for(const x of [4,16]){t.box([x,6,x+1,10],20,22,'brown_terracotta');}
  t.box([3,17,4,31],5,11,'stone_bricks');t.box([4,30,19,31],5,13,'stone_bricks');
  b.clear(9,5,30,14,10,31);arch(t,8,15,30,8,12,'stone_bricks',2);
  for(let z=17;z<=31;z+=3)t.box([3,z,4,z],12,14+(z%3),'stone_bricks');
  const wood='stripped_spruce_log[axis=y]';
  for(const x of [24,43])for(const z of [13,19,25,32]){t.column(x,z,17);b.box(x,6,z,x,17,z,wood);}
  for(const z of [13,19,25,32])t.rect([24,z,43,z],17,'spruce_planks');
  t.rect([24,13,24,32],17,'spruce_planks');t.rect([43,13,43,32],17,'spruce_planks');
  roof(t,[23,12,44,33],18,6);
  for(const r of [[25,27,30,31],[38,27,42,31]]){t.wall([r[0],r[3],r[2],r[3]],10,5,'spruce_planks');t.reserve('营业设备与登记空位',[r[0],r[1],r[2],r[3]-1],3);}
  for(const x of [16,26])for(const z of [15,23]){t.column(x,z,10);b.box(x,6,z,x,10,z,wood);}
  for(let x=15;x<=27;x++)t.rect([x,14,x,24],11,Math.floor(x/2)%2?'white_terracotta':'yellow_terracotta');
  t.entrance(20,22);t.path([20,0,22,28]);t.path([9,1,11,21]);t.path([9,18,22,20]);t.path([20,20,35,22]);t.path([32,14,35,31]);
  t.zone('旧石门楼',[4,5,18,13]);t.zone('营业庭院',[5,16,23,29]);t.zone('登记市棚',[24,13,43,32]);
  t.reserve('唯一主信息柜',[27,16,30,19],3);t.reserve('仓库查询终端',[38,16,41,19],3);
  t.levels('主甲板 Y=4；门楼高处为不可进入的残存墙体，营业空间均在首层。');weather(t);out.push(t.finish());
 }
 {
  const t=create('relic_custody_room','旧礼堂改造遗物库',39,45,'通高主厅、低侧廊与三间独立保管龛；外扶壁对应柱跨，修补坡屋面保留旧礼堂的高低层次。',style),{b,M}=t;
  t.room([12,5,26,39],22,8);t.room([4,10,12,39],14,8);t.room([26,10,34,39],14,8);
  // Restore the high nave walls after the lower aisle frames are added.
  for(const x of [12,26]){
   t.wall([x,5,x,39],22);for(const z of [5,13,21,29,39])t.column(x,z,21);
   for(const z of [7,15,23,31])t.win([x,z,x,z+4],16,4);
  }
  roof(t,[11,4,27,40],22,7);
  for(let x=3;x<=35;x++)if(x<=11||x>=27){
   const y=14+Math.floor((x<19?x-3:35-x)*5/8);
   for(let z=9;z<=40;z++)b.set(x,y,z,(z>=20&&z<=27)?'orange_terracotta':'brown_terracotta');
   for(const z of [10,39])b.box(x,14,z,x,y-1,z,M.wall);
  }
  for(const z of [11,19,27,37]){
   t.box([2,z,4,z+1],5,10,M.base);t.box([3,z,4,z+1],11,14,M.base);
   t.box([34,z,36,z+1],5,10,M.base);t.box([34,z,35,z+1],11,14,M.base);
   t.rect([2,z,4,z+1],11,'stone_brick_slab[type=bottom,waterlogged=false]');t.rect([34,z,36,z+1],11,'stone_brick_slab[type=bottom,waterlogged=false]');
  }
  for(const z of [14,22,30]){t.win([4,z,4,z+2],7,5);t.win([34,z,34,z+2],7,5);}
  for(const z of [19,29])t.wall([27,z,33,z],14);
  for(const z of [15,23,33]){t.door([26,z,26,z+2],5,4);t.path([23,z,30,z+2]);}
  for(const z of [14,32]){t.door([12,z,12,z+2],5,4);t.path([8,z,18,z+2]);}
  t.door([17,5,21,5],5,7);arch(t,16,22,5,10,13);t.win([18,5,20,5],16,4);
  t.door([17,39,21,39],5,4);t.entrance(17,21);t.path([17,0,21,42]);t.path([22,11,24,37]);t.path([7,12,9,37]);
  for(const [a,c,s] of [[11,18,11],[20,28,26],[30,38,36]]){t.zone('独立保管龛',[27,a,33,c]);t.reserve('遗物保管设备',[30,s,32,s+2],3);}
  t.zone('通高主厅',[13,6,25,38]);t.zone('低侧检修廊',[5,11,11,38]);t.levels('主甲板 Y=4；中厅通高、侧廊低顶；无夹层。');weather(t);out.push(t.finish());
 }
 {
  const t=create('appraisal_workshop','桁架拆解吊机与鉴定台',47,37,'四腿收分塔架托起双面三角桁架吊臂；侧梯接低检修台，拆解庭院与鉴定棚分开留空。',{...style,frame:'polished_deepslate'}),{b,M}=t;
  for(const [x,z,tx,tz] of [[8,18,12,22],[22,18,18,22],[8,32,12,28],[22,32,18,28]]){
   t.box([x-1,z-1,x+1,z+1],4,6,M.base);line(b,[x,5,z],[tx,24,tz],M.frame);line(b,[x+1,5,z],[tx+1,24,tz],M.frame);
   t.p.columns.push([x,z]);
  }
  for(const z of [20,30]){line(b,[9,7,z],[20,20,z===20?22:28],M.frame);line(b,[21,7,z],[10,20,z===20?22:28],M.frame);}
  t.box([14,23,16,27],15,31,M.frame);t.floor([6,16,24,34],14);
  rail(t,[6,16,24,34],15,(x,z)=>z===16&&x>=7&&x<=9);
  t.stairs([7,5,9,15],4,14);t.upper(14,[[6,16,24,34]]);t.path([7,16,9,19],14);t.path([9,17,21,19],14);
  for(const y of [25,30])for(const z of [23,27])t.rect([2,z,44,z],y,M.frame);
  for(let x=2;x<44;x+=6){
   const end=Math.min(44,x+6);for(const z of [23,27]){line(b,[x,25,z],[end,30,z],'brown_terracotta');line(b,[x,30,z],[end,25,z],'brown_terracotta');}
   t.rect([x,23,x,27],25,M.frame);t.rect([x,23,x,27],30,M.frame);
  }
  t.box([2,21,6,29],23,29,'stone_bricks');b.box(41,16,25,41,24,25,'iron_bars');
  line(b,[41,16,25],[43,14,25],M.frame);line(b,[43,14,25],[40,13,25],M.frame);b.set(40,14,25,M.frame);
  for(const x of [28,42]){t.column(x,4,9);t.column(x,13,12);}
  t.shed([27,3,43,14],10,13,false);t.rect([28,4,42,4],9,M.frame);t.rect([28,13,42,13],12,M.frame);
  t.entrance(25,27);t.path([25,0,27,34]);t.path([7,2,39,3]);t.path([7,3,9,4]);t.path([33,3,35,12]);
  t.zone('四腿塔架',[7,17,23,33]);t.zone('露天拆解庭院',[28,17,44,33]);t.zone('鉴定雨棚',[28,4,42,13]);
  t.reserve('鉴定设备',[37,7,40,11],3);t.reserve('地面拆解空位',[30,20,38,29],5);
  t.levels('主甲板 Y=4；外梯到 Y=14 检修台；上部吊臂和挂钩为静态结构。');weather(t);out.push(t.finish());
 }
 {
  const t=create('salvage_ruin','破损拱廊与坠落机械残骸',45,41,'半环形破损石拱廊围绕倾斜八角残骸环；残骸由落地托座承接，前场和两翼保留通行。',style),{b,M}=t;
  const pts=[[4,18],[8,29],[17,36],[28,36],[37,29],[41,18]];
  pts.forEach(([x,z],i)=>{t.box([x-1,z-1,x+1,z+1],5,18+(i%3),M.base);t.p.columns.push([x,z]);t.box([x,z,x,z],19+(i%3),21+(i%2),M.base);});
  for(let s=0;s<pts.length-1;s++){
   const [a,c]=[pts[s],pts[s+1]],n=Math.max(Math.abs(a[0]-c[0]),Math.abs(a[1]-c[1]));
   for(let k=0;k<=n;k++){
    const x=Math.round(a[0]+(c[0]-a[0])*k/n),z=Math.round(a[1]+(c[1]-a[1])*k/n),low=11+Math.min(5,k,n-k),top=18+((k+s)%4===0?1:0);
    t.box([x,z,x+1,z+1],low,top,M.base);
   }
  }
  for(let dx=-10;dx<=10;dx++)for(let dy=-10;dy<=10;dy++)if(oct(dx,dy,10)&&!oct(dx,dy,7)&&!(dx>7&&dy>4)){
   const z=22+Math.round(dy*.5),y=16+dy;
   for(let dz=-1;dz<=1;dz++)b.set(22+dx,y,z+dz,Math.abs(dx)>8?'polished_deepslate':(dx+dy)%5===0?'cyan_terracotta':dy>0?'orange_terracotta':'brown_terracotta');
  }
  for(const x of [13,31])t.box([x-1,18,x+1,22],5,10,'polished_deepslate');
  for(const [x,z,h] of [[4,6,9],[11,5,7],[35,7,10],[40,11,8]])t.box([x,z,x+1,z+2],5,h,M.base);
  t.entrance(21,23);t.path([21,0,23,12]);t.path([6,10,38,12]);t.path([6,11,8,24]);t.path([36,11,38,24]);
  t.zone('破损半环拱廊',[3,18,42,38]);t.zone('倾斜残骸环',[11,15,33,29]);t.zone('前部开放通路',[6,3,38,13]);
  t.reserve('后续调查布置空位',[17,6,20,9],3);t.levels('主甲板 Y=4；高处拱墙与残骸为不可进入的静态构筑物。');weather(t);out.push(t.finish());
 }
 return out;
};
