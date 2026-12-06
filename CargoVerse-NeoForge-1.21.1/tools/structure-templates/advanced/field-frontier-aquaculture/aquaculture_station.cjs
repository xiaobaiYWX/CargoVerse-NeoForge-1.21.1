const {pitched,lean,line}=require('./helpers.cjs');
const style={wall:'white_terracotta',frame:'stripped_spruce_wood[axis=y]',color:'cyan_terracotta',roof:'cyan_terracotta',glass:'light_gray_stained_glass'};
function crest(t,r,bottom,top){
 for(const x of [r[0],r[2]])t.box([x,r[1],x,r[3]],bottom,top-1,t.M.glass);
 for(const z of [r[1],r[3]])t.box([r[0],z,r[2],z],bottom,top-1,t.M.frame);
 t.ring(r,top-1,t.M.frame);pitched(t,[r[0]-1,r[1]-1,r[2]+1,r[3]+1],top,1);
}
module.exports=create=>{
 const out=[];
 {
  const t=create('aquaculture_office','水产营业与调度屋',43,35,'高脊营业厅、偏置低办公室与有顶前廊形成干燥调度核心；窄高窗采光，营业设备仅留空位。',style),{M}=t;
  t.room([4,8,24,30],14,7);pitched(t,[3,7,25,31],14,7,{step:7});
  t.room([24,17,39,30],12,7);pitched(t,[23,16,40,31],12,4);
  for(const z of [8,15,22,30])t.rect([4,z,24,z],13,M.frame);
  crest(t,[12,11,16,27],20,23);
  for(const x of [4,11,18,24])t.column(x,2,9);t.shed([3,1,25,7],10,13,false);
  t.door([13,8,17,8],5,5);t.door([24,21,24,23]);t.door([30,30,32,30]);t.door([39,25,39,27]);
  t.win([6,8,9,8],7,4);t.win([20,8,22,8],7,4);t.win([4,17,4,20],7,4);t.win([27,17,35,17],7,3);t.win([39,19,39,22],7,3);
  for(const z of [18,24,30])t.column(42,z,8);t.rect([40,16,42,31],9,M.roof);
  t.entrance(13,17);t.path([13,0,17,28]);t.path([16,21,34,23]);t.path([30,22,32,32]);t.path([33,25,41,27]);
  t.reserve('唯一主信息柜',[6,11,10,15],3);t.reserve('仓库查询终端',[20,11,22,15],3);t.reserve('办公室设备',[27,26,28,28],3);
  t.zone('营业主厅',[4,8,24,30]);t.zone('偏置办公室',[24,17,39,30]);t.zone('前部干燥门廊',[3,1,25,7]);
  t.levels('主甲板 Y=4；营业厅通高，办公室单层；屋脊高窗没有使用楼层。');out.push(t.finish());
 }
 {
  const t=create('aquaculture_pools','深浅养殖池与海带贝类槽',43,43,'两座深养殖池与两座浅槽分列抬高十字步道两侧；池壁、池底和水体完整围合，浅槽配置局部透光棚。',style),{b,M}=t;
  for(const [a,c,d,f,base,label] of [[3,8,17,20,4,'深养殖池'],[3,27,17,39,4,'深养殖池'],[25,8,39,20,7,'浅育苗槽'],[25,27,39,39,7,'浅贝类槽']]){
   t.box([a,c,d,f],4,base,M.base);t.box([a,c,d,c],base+1,8,M.glass);t.box([a,f,d,f],base+1,8,M.glass);
   t.box([a,c,a,f],base+1,8,M.glass);t.box([d,c,d,f],base+1,8,M.glass);
   t.box([a+1,c+1,d-1,f-1],base+1,8,'water[level=0]');t.ring([a,c,d,f],9,'calcite');t.ring([a,c,d,f],10,'iron_bars');
   for(const x of [a,d])for(const z of [c,f]){t.column(x,z,9);b.set(x,9,z,M.color);}
   t.zone(label,[a,c,d,f]);
  }
  for(const r of [[18,8,24,40],[2,21,40,25]]){t.floor(r,9);t.rect(r,8,M.base);}
  for(const x of [18,24])for(const z of [8,20,26,40])t.column(x,z,8);
  // Guards follow the elevated dry walk; the basin edge itself is also guarded.
  t.ring([18,8,24,40],10,'iron_bars',(x,z)=>(z>=21&&z<=25)||(z===8&&x>=19&&x<=23));
  for(const z of [21,25])t.rect([2,z,17,z],10,'iron_bars');
  for(const z of [21,25])t.rect([25,z,40,z],10,'iron_bars');
  t.stairs([19,2,23,7],4,9);t.upper(9,[[18,8,24,40],[2,21,40,25]]);
  t.path([19,8,23,39],9);t.path([3,22,39,24],9);
  for(const [front,back] of [[14,20],[33,39]]){
   for(const x of [25,39])for(const z of [front,back])t.column(x,z,14);
   for(const x of [25,39])t.rect([x,front,x,back],14,M.frame);
   for(let z=front;z<=back;z+=2)t.rect([25,z,39,z],14,M.frame);
  }
  t.entrance(19,23);t.path([19,0,23,1]);t.reserve('外置循环设备预留',[4,2,10,5],3);
  t.levels('主甲板 Y=4；外梯到 Y=9 十字步道；深池水深 4 格、浅槽水深 1 格，水面方块 Y=8。');out.push(t.finish());
 }
 {
  const t=create('fresh_goods_shed','鲜货整理与冷藏棚',39,41,'前部开放木构整理棚、后部厚壁冷藏空室与侧边干燥通路组成纵向转运空间，坡屋脊带高窗通风体。',style),{b,M}=t;
  t.room([4,19,28,36],14,8);t.box([5,35,27,35],5,12,M.wall);t.box([5,20,5,35],5,12,M.wall);t.box([27,20,27,35],5,12,M.wall);
  for(const x of [4,28])for(const z of [4,12,20,28,36])t.column(x,z,13);
  for(const z of [4,12,20,28,36]){
   t.rect([4,z,28,z],13,M.frame);line(b,[4,9,z],[8,13,z],M.frame);line(b,[28,9,z],[24,13,z],M.frame);
  }
  pitched(t,[3,3,29,37],14,6,{closed:false,step:8});
  // Close the cold-room rear gable and its front partition up to the roof.
  for(let x=4;x<=28;x++){
   const top=14+Math.round(6*(1-Math.abs(x-16)/13));
   for(const z of [19,36])b.box(x,14,z,x,top-2,z,M.wall);
  }
  crest(t,[14,21,18,33],19,23);
  for(const z of [4,12,20,28,36])t.column(36,z,8);lean(t,[29,3,37,38],9,12,false);
  t.door([14,19,18,19],5,5);t.door([27,26,28,28],5,4);
  for(const x of [4,28])for(const z of [22,30])t.win([x,z,x,z+3],10,2);
  t.entrance(14,18);t.path([14,0,18,34]);t.path([8,15,34,17]);t.path([31,4,34,38]);t.path([23,26,34,28]);
  t.reserve('整理设备空位',[7,6,11,12],3);t.reserve('沥水设备空位',[21,6,25,12],3);t.reserve('冷藏设备空位',[7,23,12,32],3);
  t.zone('开放整理棚',[4,4,28,18]);t.zone('封闭冷藏间',[4,19,28,36]);t.zone('干燥侧通路',[30,4,35,38]);
  t.levels('主甲板 Y=4；主体单层，前棚与后室共用长轴坡屋盖；不放置冷藏设备或货物。');out.push(t.finish());
 }
 {
  const t=create('breeding_conservatory','禽羊蜂群与鱼苗育种温室',45,43,'高玻璃主脊与双低玻璃翼覆盖四个独立育种空区；十字干燥通路和入口前室贯通，不放置动物、蜂箱或种植陈列。',style),{b,M}=t;
  t.room([16,7,28,38],20,7);t.room([3,10,16,38],13,7);t.room([28,10,41,38],13,7);
  for(const x of [16,28]){
   t.box([x,7,x,38],6,18,M.glass);for(const z of [7,14,21,28,38])t.column(x,z,19);
  }
  for(const z of [7,38]){
   t.box([17,z,27,z],6,18,M.glass);t.rect([16,z,28,z],12,M.frame);t.rect([16,z,28,z],19,M.frame);
  }
  for(const x of [3,41]){t.box([x,11,x,37],6,11,M.glass);for(const z of [10,17,24,31,38])t.column(x,z,12);}
  for(const z of [10,38]){t.box([4,z,15,z],6,11,M.glass);t.box([29,z,40,z],6,11,M.glass);}
  pitched(t,[15,6,29,39],20,5,{glass:true,step:7});lean(t,[2,9,16,39],12,16,true,M.glass);lean(t,[28,9,42,39],12,16,false,M.glass);
  for(let x=3;x<=41;x++)if(x<16||x>28){
   const y=12+Math.round(4*(x<16?x-2:42-x)/14);for(const z of [10,38])b.box(x,12,z,x,y-2,z,M.glass);
  }
  for(const z of [23,28])for(const [a,c,door] of [[4,15,8],[29,40,34]]){
   t.box([a,z,c,z],5,11,M.glass);t.rect([a,z,c,z],11,M.frame);t.door([door,z,door+2,z]);
  }
  for(const x of [16,28])t.door([x,25,x,27],5,4);
  t.room([17,2,27,7],11,5);pitched(t,[16,1,28,8],11,3);t.door([20,2,24,2],5,4);t.door([20,7,24,7],5,5);t.door([20,38,24,38],5,4);
  t.entrance(20,24);t.path([20,0,24,40]);t.path([5,25,39,27]);t.path([8,19,10,32]);t.path([34,19,36,32]);
  for(const [label,r] of [['禽类育种',[5,12,12,17]],['授粉蜂群',[31,12,39,17]],['绵羊育种',[5,33,12,36]],['鱼苗设备',[31,33,39,36]]]){t.zone(label,r);t.reserve(label+'空位',r,3);}
  t.zone('十字公共通路',[17,8,27,37]);t.levels('所有室内地面 Y=4；中厅通高、双翼低顶，四个育种区由玻璃隔墙与门洞分开。');out.push(t.finish());
 }
 return out;
};
