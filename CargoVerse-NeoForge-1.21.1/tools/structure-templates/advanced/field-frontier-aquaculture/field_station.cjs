const {cabin,corridor,line,rail}=require('./helpers.cjs');
const style={wall:'white_terracotta',frame:'polished_andesite',color:'cyan_terracotta',roof:'calcite',glass:'light_gray_stained_glass'};
module.exports=create=>{
 const out=[];
 {
  const t=create('field_service_pod','双舱科考登记院',45,39,'长短两翼轻型科考舱围合开放院落，后部玻璃廊连通；登记与值守分区，侧置通讯桅杆落地。',style),{b,M}=t;
  cabin(t,[3,7,15,34]);cabin(t,[29,15,41,34]);corridor(t,[15,28,29,34]);
  t.wall([4,21,14,21],11);t.door([8,21,10,21]);t.door([7,7,11,7],5,4);
  t.door([33,15,37,15],5,4);t.door([15,29,15,31]);t.door([29,29,29,31]);t.door([20,28,24,28]);
  t.entrance(20,24);t.path([20,0,24,31]);t.path([8,1,24,3]);t.path([8,3,10,32]);t.path([10,29,36,31]);t.path([34,17,36,31]);
  t.reserve('唯一主信息柜',[5,11,6,15],3);t.reserve('仓库查询终端',[12,11,13,15],3);t.reserve('值守设备',[32,20,35,24],3);
  t.box([39,6,41,8],4,6,M.base);t.column(40,7,25);
  for(const x of [38,42]){line(b,[x,5,5],[40,16,7],M.frame);line(b,[x,5,9],[40,16,7],M.frame);}
  t.rect([37,7,43,7],21,M.frame);b.box(38,22,7,38,25,7,'iron_bars');b.box(42,22,7,42,26,7,'iron_bars');
  t.zone('营业长舱',[3,7,15,34]);t.zone('值守短舱',[29,15,41,34]);t.zone('后部玻璃廊',[15,28,29,34]);t.zone('开放登记院',[16,4,28,27]);
  t.levels('主甲板 Y=4；两舱与后廊均为单层，通讯桅杆为静态框架。');out.push(t.finish());
 }
 {
  const t=create('sample_sorting_lab','十字连廊四舱样本实验室',47,45,'四座切角样本舱分列十字玻璃廊四角；每舱独立开门，屋面蓝色窄带与轻型分段肋骨明确科考设施形象。',style);
  for(const [a,c] of [[3,4],[29,4],[3,26],[29,26]]){
   cabin(t,[a,c,a+14,c+14]);t.zone('独立样本舱',[a,c,a+14,c+14]);
   t.reserve('样本设备空位',[a+3,c+4,a+10,c+8],3);
  }
  corridor(t,[3,20,43,24],11);corridor(t,[20,2,26,42],12);
  for(const z of [20,24])t.door([21,z,25,z],5,5);
  for(const x of [20,26])t.door([x,21,x,23],5,4);
  for(const x of [9,35]){
   for(const [a,c] of [[18,20],[24,26]]){
    t.box([x-1,a,x-1,c],5,9,t.M.glass);t.box([x+3,a,x+3,c],5,9,t.M.glass);t.rect([x-1,a,x+3,c],10,t.M.roof);
    t.door([x,a,x+2,c]);
   }
   t.path([x,14,x+2,29]);
  }
  t.door([21,2,25,2],5,4);t.door([21,42,25,42],5,4);t.entrance(21,25);
  t.path([21,0,25,43]);t.path([5,21,41,23]);t.zone('十字分流廊',[20,2,26,42]);
  t.levels('全部室内地面 Y=4；四舱独立围护，玻璃连廊相交处贯通。');out.push(t.finish());
 }
 {
  const t=create('instrument_hangar','弧顶野外无人机机库',45,45,'六组横向弧肋支承长轴筒拱，顶部窄带采光；前部宽门和整备面连接通高空厅，两侧留维修设备带。',style),{b,M}=t;
  for(const x of [4,40]){t.wall([x,11,x,41],12);for(const z of [11,17,23,29,35,41])t.column(x,z,11);}
  const arc=x=>11+Math.round(11*Math.sqrt(Math.max(0,1-((x-22)/18)**2)));
  for(let x=4;x<=40;x++){
   const y=arc(x),bottom=Math.min(y,arc(Math.max(4,x-1)),arc(Math.min(40,x+1)))-1;
   for(let z=10;z<=42;z++){
    const rib=[10,11,17,23,29,35,41,42].includes(z),m=rib?M.frame:Math.abs(x-22)<=1?M.glass:M.roof;
    b.box(x,bottom,z,x,y,z,m);
   }
   b.box(x,5,41,x,y-2,41,M.wall);
  }
  for(const x of [4,40])for(const z of [13,19,25,31,37])t.win([x,z,x,z+2],7,3);
  for(const x of [9,35])t.column(x,11,17);t.rect([9,11,35,11],17,M.frame);
  t.door([20,41,24,41],5,4);t.entrance(20,24);t.path([20,0,24,43]);t.path([10,13,34,16]);
  t.reserve('左侧检修设备',[6,19,11,36],4);t.reserve('右侧检修设备',[33,19,38,36],4);
  t.zone('露天整备面',[4,1,40,9]);t.zone('通高机库',[5,12,39,40]);
  t.levels('主甲板 Y=4；宽门中部净宽 25 格、横梁下净高 12 格；屋面为筒拱，无夹层。');out.push(t.finish());
 }
 {
  const t=create('observation_platform','抛物面天线与阶梯观测台',41,41,'低气象舱、架空观测甲板与大型凹面天线组成高低层次；直跑外梯连通上层，天线托架与支腿落地。',style),{b,M}=t;
  t.room([3,4,17,14],11,7);t.flat([2,3,18,15],11);t.door([8,4,10,4]);t.win([4,4,6,4]);t.win([12,4,15,4]);t.win([3,7,3,11]);
  for(const x of [8,22,36])for(const z of [18,36])t.column(x,z,9);
  for(const x of [8,36]){line(b,[x,5,18],[x,9,36],M.frame);line(b,[x,5,36],[x,9,18],M.frame);}
  t.floor([8,18,36,36],10);rail(t,[8,18,36,36],11,(x,z)=>z===18&&x>=20&&x<=24);
  t.stairs([20,11,24,17],4,10);t.upper(10,[[8,18,36,36]]);t.path([20,18,24,22],10);t.path([10,20,34,22],10);
  for(const x of [21,29]){t.box([x,27,x,29],11,19,M.frame);line(b,[x,19,28],[25,20,28],M.frame);}
  const dish=(x,z)=>21+Math.floor((x*x+z*z)/18)+Math.round(z*.7);
  for(let dx=-9;dx<=9;dx++)for(let dz=-9;dz<=9;dz++)if(dx*dx+dz*dz<=81){
   const y=dish(dx,dz),rim=dx*dx+dz*dz>62;
   const adjacent=[[dx-1,dz],[dx+1,dz],[dx,dz-1],[dx,dz+1]].filter(([x,z])=>x*x+z*z<=81).map(([x,z])=>dish(x,z));
   b.box(25+dx,Math.min(y,...adjacent)-1,28+dz,25+dx,y-1,28+dz,rim?M.color:M.roof);b.set(25+dx,y,28+dz,rim?M.frame:M.roof);
  }
  line(b,[25,21,28],[25,33,23],M.frame);t.box([24,22,26,24],33,34,M.color);
  t.entrance(20,24);t.path([20,0,24,10]);t.path([8,1,24,2]);t.path([8,2,10,10]);
  t.reserve('气象舱设备',[12,8,15,12],3);t.reserve('观测设备',[11,25,16,30],3,10);
  t.zone('低气象舱',[3,4,17,14]);t.zone('观测甲板与天线',[8,18,36,37]);t.zone('上行外梯',[20,11,24,17]);
  t.levels('主甲板 Y=4；外梯接 Y=10 观测甲板，凹面天线与馈源架为静态结构。');out.push(t.finish());
 }
 return out;
};
