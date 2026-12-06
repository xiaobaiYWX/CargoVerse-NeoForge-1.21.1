const {line,rail,closedTank}=require('./helpers.cjs');
module.exports=create=>{
 const result=[];
 {
  const t=create('building_01','净水供应区',45,39,'两座宽体封闭水箱、中央可达检修桥、前部双过滤空架与独立泵间；水体与设备留空。');
  const {b,M}=t;
  for(const cx of [11,33]){
   closedTank(t,cx,28,8,17);
  }
  t.room([28,4,42,14],11,7);t.flat([27,3,43,15],11);t.door([34,4,36,4]);
  t.win([29,4,32,4]);t.win([38,4,41,4]);t.win([42,7,42,11]);
  for(const a of [4,13]){
   for(const x of [a,a+6])for(const z of [5,13])t.column(x,z,10);
   t.ring([a,5,a+6,13],10,M.frame);t.ring([a,6,a+6,13],5,M.color,(x,z)=>z===6);
   t.reserve('过滤设备空位',[a+1,8,a+5,11],3);
  }
  t.floor([9,17,35,19],9);for(const x of [9,18,26,35])t.column(x,18,8);
  rail(t,[8,16,36,20],9,(x,z)=>z===16&&x>=21&&x<=23);
  t.stairs([21,11,23,16],4,9);t.upper(9,[[9,17,35,19]]);t.path([10,17,34,19],9);
  t.entrance(21,23);t.path([21,0,23,10]);t.path([21,1,36,2]);t.path([34,2,36,8]);
  t.path([7,1,23,3]);t.path([6,3,8,7]);t.path([15,3,17,7]);
  t.reserve('泵间设备',[30,9,39,12],3);t.zone('低水箱组',[3,20,41,36]);t.zone('过滤空架',[4,5,19,13]);t.zone('封闭泵间',[28,4,42,14]);
  t.levels('主甲板 Y=4；中央楼梯通至 Y=9 检修桥；封闭水箱无水体。');result.push(t.finish());
 }
 {
  const t=create('building_02','危废接收区',45,31,'三间独立接收格室共用前廊；三联锯齿高窗屋面，隔墙与柱位对应，不分设收发平台。',{wall:'gray_terracotta',color:'yellow_terracotta',roof:'deepslate_bricks'});
  const {b,M}=t;
  for(const x of [3,16,29,42]){t.wall([x,9,x,28],14);for(const z of [9,16,22,28])t.column(x,z,x===3?14:18);}
  t.wall([3,9,42,9],14);t.wall([3,28,42,28],14);
  for(const a of [3,16,29]){
   for(let x=a;x<=a+13;x++){
    const y=14+Math.floor(4*(x-a)/13);
    for(let z=8;z<=29;z++){b.set(x,y,z,z===8||z===29?M.frame:M.roof);b.set(x,y+1,z,'deepslate_brick_slab[type=bottom,waterlogged=false]');}
    for(const z of [9,28]){b.box(x,14,z,x,y-1,z,M.wall);if(y>16)b.set(x,15,z,M.glass);}
   }
   b.box(a+13,14,9,a+13,17,28,M.glass);for(const z of [9,16,22,28])b.box(a+13,14,z,a+13,18,z,M.frame);
   t.door([a+4,9,a+8,9],5,5);t.zone('独立接收格室',[a+1,10,a+12,27]);
   t.reserve('格室设备与围堰预留',[a+3,18,a+10,25],4);t.path([a+5,6,a+7,16]);
  }
  for(const x of [3,16,29,42])t.column(x,3,10);
  t.rect([3,3,42,3],10,M.frame);t.flat([2,2,43,8],11);
  for(const z of [3,9,16,22,28])for(const x of [3,16,29,42])b.set(x,5,z,M.color);
  t.entrance(20,24);t.path([20,0,24,7]);t.path([6,5,38,7]);t.zone('共用有顶前廊',[3,3,42,8]);
  result.push(t.finish());
 }
 {
  const t=create('building_03','同位素隔离间',31,29,'厚壁无窗后室与前侧折转前室；低阶梯屋面和封闭通风帽，实际隔离设备留空。',{wall:'light_gray_terracotta',color:'gray_terracotta',roof:'deepslate_bricks'});
  const {b,M}=t;
  t.room([8,9,27,25],13,6);t.box([9,10,26,10],5,12,M.wall);t.box([9,24,26,24],5,12,M.wall);
  t.box([9,10,9,24],5,12,M.wall);t.box([26,10,26,24],5,12,M.wall);
  for(let n=0;n<5;n++)t.rect([7+n*2,8+n*2,28-n*2,26-n*2],13+n,M.roof);
  t.box([16,15,19,18],18,19,M.frame);t.rect([15,14,20,19],20,'deepslate_brick_slab[type=bottom,waterlogged=false]');
  t.room([3,3,13,15],9,5);t.flat([2,2,14,16],9);t.box([8,7,11,9],5,8,M.wall);
  t.door([5,3,7,3]);t.door([8,11,13,13]);t.entrance(5,7);
  t.path([5,0,7,13]);t.path([5,11,16,13]);t.path([14,11,16,23]);
  t.reserve('隔离设备空位',[18,16,24,22],4);t.zone('折转前室',[3,3,13,15]);t.zone('厚壁隔离后室',[8,9,27,25]);
  result.push(t.finish());
 }
 {
  const t=create('building_04','设备与营业核心',45,35,'蝶形高顶营业厅连接两座错位低翼；左侧清洁设备区、右侧危废检测区，各有后部维护出口。');
  const {b,M}=t;
  t.room([3,10,15,27],12,6);t.flat([2,9,15,28],12);
  t.room([29,13,41,30],12,6);t.flat([29,12,42,31],12);
  for(let x=15;x<=29;x++){
   const roofY=15+Math.floor(Math.abs(x-22)*5/7);
   for(let z=5;z<=31;z++){b.set(x,roofY-1,z,M.roof);b.set(x,roofY,z,t.slab);}
   for(const z of [6,30]){b.box(x,5,z,x,roofY-2,z,M.glass);b.set(x,5,z,M.base);}
  }
  for(const x of [15,29]){
   t.wall([x,6,x,30],19);for(const z of [6,14,22,30])t.column(x,z,19);
   for(const z of [8,17,25])t.win([x,z,x,z+2],8,7);
  }
  for(const z of [6,14,22,30]){
   t.rect([15,z,29,z],14,M.frame);line(b,[15,19,z],[22,14,z],M.frame);line(b,[22,14,z],[29,19,z],M.frame);
  }
  t.door([20,6,24,6],5,5);t.door([15,16,15,18]);t.door([29,19,29,21]);
  t.door([7,27,9,27]);t.door([35,30,37,30]);
  for(const z of [13,20])t.win([3,z,3,z+3],7,3);
  for(const z of [16,23])t.win([41,z,41,z+3],7,3);
  t.win([5,10,11,10],7,3);t.win([32,13,39,13],7,3);
  t.rect([30,13,40,13],6,'yellow_terracotta');t.rect([41,14,41,29],6,'yellow_terracotta');
  for(const x of [17,27])t.column(x,2,10);t.rect([17,2,27,2],10,M.frame);t.flat([16,1,28,5],11);
  t.entrance(20,24);t.path([20,0,24,28]);t.path([10,16,24,18]);t.path([22,19,37,21]);
  t.path([7,17,9,32]);t.path([35,20,37,32]);
  t.reserve('唯一主信息柜',[17,8,19,10],3);t.reserve('仓库查询终端',[25,8,27,10],3);
  t.reserve('清洁设备',[5,12,9,15],3);t.reserve('检测设备',[33,24,38,27],3);
  t.zone('通高营业厅',[15,6,29,30]);t.zone('清洁设备翼',[3,10,15,27]);t.zone('检测维护翼',[29,13,41,30]);
  t.levels('主甲板 Y=4；营业厅通高，侧翼单层；高窗与蝶形屋面不设夹层。');result.push(t.finish());
 }
 return result;
};
