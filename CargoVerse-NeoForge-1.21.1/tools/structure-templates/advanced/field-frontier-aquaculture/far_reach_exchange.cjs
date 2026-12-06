const {pitched,lean,line,rail,deck}=require('./helpers.cjs');
const style={wall:'end_stone_bricks',frame:'stripped_spruce_wood[axis=y]',color:'gray_terracotta',roof:'deepslate_tiles',glass:'light_gray_stained_glass'};
module.exports=create=>{
 const out=[];
 {
  const t=create('stable_trade_cabin','折翼营业与值守屋',43,35,'高脊营业厅与低值守翼形成折角；外露木构门架和连续前廊建立入口层次，室内单层留空。',style),{M}=t;
  deck(t,(x,z)=>x>=1&&x<=41&&z>=1&&z<=33&&(x<=25||z>=12));
  t.room([4,7,24,29],15,7);pitched(t,[3,6,25,30],15,7,{step:7});
  t.room([24,17,39,29],12,6);pitched(t,[23,16,40,30],12,4);
  for(const z of [7,14,21,29])t.rect([4,z,24,z],14,M.frame);
  t.door([13,7,17,7],5,5);t.door([13,29,17,29],5,4);t.door([24,20,24,22]);t.door([31,17,35,17]);
  t.win([6,7,9,7],8,3);t.win([20,7,22,7],8,3);t.win([4,16,4,19],8,3);t.win([39,20,39,24],7,3);
  for(const x of [4,11,18,24])t.column(x,2,9);t.shed([3,2,25,6],10,12,false);
  for(const x of [26,39])t.column(x,13,9);t.shed([25,12,40,16],10,12,false);
  t.entrance(13,17);t.path([13,0,17,32]);t.path([16,20,35,22]);t.path([31,13,35,22]);
  t.reserve('唯一主信息柜',[6,10,10,14],3);t.reserve('仓库查询终端',[20,10,22,14],3);t.reserve('值守设备',[29,25,36,27],3);
  t.zone('通高营业厅',[4,7,24,29]);t.zone('低值守翼',[24,17,39,29]);t.zone('折角门廊',[3,2,25,6]);
  t.levels('主甲板 Y=4；主厅通高、值守翼单层；不设参考图中的角塔或不可达夹层。');out.push(t.finish());
 }
 {
  const t=create('finite_anomaly_vaults','高窗中廊双库保管所',43,39,'七格净宽中廊贯通前后，两座独立库间分列两侧；高窗脊与双低坡顶强调三跨关系，库内留空。',style),{M}=t;
  t.room([4,8,17,35],12,9);t.room([25,8,38,35],12,9);
  pitched(t,[3,7,18,36],12,4);pitched(t,[24,7,39,36],12,4);
  t.room([17,4,25,35],19,9);pitched(t,[16,3,26,36],19,3);
  for(const x of [17,25])for(const z of [10,19,28])t.win([x,z,x,z+5],14,4);
  for(const z of [8,17,26,35]){
   t.rect([17,z,25,z],18,M.frame);
   for(const r of [[2,z,4,z+1],[38,z,40,z+1]]){t.box(r,5,9,M.base);t.rect(r,10,'stone_brick_slab[type=bottom,waterlogged=false]');}
  }
  for(const z of [11,20,29]){t.win([4,z,4,z+2],7,3);t.win([38,z,38,z+2],7,3);}
  t.door([19,4,23,4],5,5);t.door([19,35,23,35],5,4);
  for(const x of [17,25])for(const z of [14,29])t.door([x,z,x,z+2]);
  t.entrance(19,23);t.path([19,0,23,37]);t.path([10,14,32,16]);t.path([10,29,32,31]);
  t.reserve('左库设备预留',[6,19,13,25],4);t.reserve('右库设备预留',[29,19,36,25],4);
  t.zone('独立左库',[4,8,17,35]);t.zone('高窗中廊',[17,4,25,35]);t.zone('独立右库',[25,8,38,35]);
  t.levels('主甲板 Y=4；中廊净宽 7 格，库间单层，高窗屋脊不作使用楼层。');out.push(t.finish());
 }
 {
  const t=create('phase_receiving_cabin','双侧货位开放接收棚',43,39,'双列外倾低坡顶围绕露天主路，后部横棚连接两翼；木柱、底座与膝撑外露，两侧设备与货位保持空置。',style),{b,M}=t;
  for(const z of [6,12,18,24,30,34]){
   for(const x of [3,39])t.column(x,z,9);for(const x of [15,27])t.column(x,z,13);
   for(const [x,dx,y] of [[3,3,9],[15,-3,13],[27,3,13],[39,-3,9]])line(b,[x,y-2,z],[x+dx,y,z],M.frame);
  }
  for(const [x,y] of [[3,9],[15,13],[27,13],[39,9]])t.rect([x,6,x,34],y,M.frame);
  lean(t,[2,5,16,35],10,14,true);lean(t,[26,5,40,35],10,14,false);
  t.flat([15,28,27,35],12);for(const z of [28,34]){t.rect([15,z,27,z],11,M.frame);for(const x of [15,27])t.column(x,z,11);}
  t.entrance(18,24);t.path([18,0,24,33]);t.path([7,20,35,22]);
  t.reserve('左侧空货位',[5,8,12,11],3);t.reserve('左侧设备位',[5,26,12,29],3);
  t.reserve('右侧空货位',[29,8,37,11],3);t.reserve('右侧设备位',[29,26,37,29],3);
  t.zone('开放左棚',[3,6,15,34]);t.zone('露天主路',[16,1,26,27]);t.zone('开放右棚',[27,6,39,34]);t.zone('后部横棚',[15,28,27,35]);
  t.levels('主甲板 Y=4；双棚无围护，中央露天带净宽 9 格以上；实际航空收发在共用平台。');out.push(t.finish());
 }
 {
  const t=create('anomaly_outer_shell','高位观测平台与外部楼梯',33,35,'交叉支撑托起高位观测甲板；宽外梯接前部露天区，后半部以不对称单坡棚遮护，下方保留通路。',style),{b,M}=t;
  for(const x of [4,28])for(const z of [15,31]){t.column(x,z,12);t.box([x-1,z-1,x+1,z+1],4,6,M.base);}
  for(const x of [4,28]){line(b,[x,6,15],[x,12,31],M.frame);line(b,[x,6,31],[x,12,15],M.frame);}
  line(b,[4,6,31],[28,12,31],M.frame);line(b,[28,6,31],[4,12,31],M.frame);
  t.floor([4,15,28,31],13);for(const z of [15,23,31])t.rect([4,z,28,z],12,M.frame);
  rail(t,[4,15,28,31],14,(x,z)=>z===15&&x>=14&&x<=18);
  t.stairs([14,5,18,14],4,13);t.upper(13,[[4,15,28,31]]);t.path([14,15,18,29],13);t.path([6,18,26,20],13);
  for(const x of [5,27])for(const [z,h] of [[23,18],[30,22]]){b.box(x,14,z,x,h,z,M.frame);t.p.upper.columns.push([x,z]);}
  t.rect([5,23,27,23],18,M.frame);t.rect([5,30,27,30],22,M.frame);t.shed([4,22,28,32],19,24,false);
  t.entrance(14,18);t.path([14,0,18,4]);t.path([8,1,24,3]);t.path([8,3,10,29]);t.path([22,3,24,29]);
  t.reserve('观测设备空位',[7,21,11,25],3,13);t.reserve('观测设备空位',[22,21,25,25],3,13);
  t.zone('外部楼梯',[14,5,18,14]);t.zone('架空观测甲板',[4,15,28,31]);t.zone('后部遮护棚',[4,22,28,32]);
  t.levels('主甲板 Y=4；五格净宽外梯到 Y=13；平台前半露天，后半有棚。');out.push(t.finish());
 }
 return out;
};
