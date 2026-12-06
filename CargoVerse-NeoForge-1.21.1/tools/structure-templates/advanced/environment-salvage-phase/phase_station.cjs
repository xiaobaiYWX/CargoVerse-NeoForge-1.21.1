const {oct,edge,line,deck,octFloor,octShell,octRoof,closedTank,rail}=require('./helpers.cjs');
const style={base:'deepslate_bricks',frame:'polished_deepslate',wall:'white_terracotta',color:'cyan_terracotta',roof:'calcite',glass:'light_blue_stained_glass'};
function windows(t,cx,cz,r,top){for(let x=-r;x<=r;x++)for(let z=-r;z<=r;z++)if(edge((a,c)=>oct(a,c,r),x,z)&&t.b.get(cx+x,8,cz+z)===t.M.wall){t.b.box(cx+x,7,cz+z,cx+x,top-3,cz+z,t.M.glass);t.b.set(cx+x,top-2,cz+z,t.M.color);}}
module.exports=create=>{
 const out=[];
 {
  const t=create('observation_record_pod','环廊相位观测中心',47,47,'八角环厅围合真实露天空井；八组径向柱梁支承倾斜环盖，后部高窗冠仅作屋面采光体。',style),{b,M}=t;
  deck(t,(x,z)=>oct(x-23,z-24,22)||(x>=20&&x<=26&&z>=1&&z<=3));
  octShell(t,23,24,20,16);windows(t,23,24,20,16);
  for(let x=-10;x<=10;x++)for(let z=-10;z<=10;z++){
   if(oct(x,z,9)){b.clear(x+23,2,z+24,x+23,4,z+24);b.set(x+23,1,z+24,M.base);}
   if(edge((a,c)=>oct(a,c,10),x,z)){b.box(x+23,5,z+24,x+23,17,z+24,M.glass);b.set(x+23,5,z+24,M.base);b.set(x+23,18,z+24,M.color);}
  }
  const metric=(x,z)=>Math.max(Math.abs(x),Math.abs(z),(Math.abs(x)+Math.abs(z))/1.45);
  for(let x=-20;x<=20;x++)for(let z=-20;z<=20;z++)if(oct(x,z,20)&&!oct(x,z,10)){
   const y=16+Math.floor((20-metric(x,z))*.3);b.set(23+x,y,24+z,M.roof);b.set(23+x,y-1,24+z,M.roof);
  }
  for(const [ox,oz,ix,iz] of [[20,9,10,4],[20,-9,10,-4],[-20,9,-10,4],[-20,-9,-10,-4],[9,20,4,10],[-9,20,-4,10],[9,-20,4,-10],[-9,-20,-4,-10]]){
   t.column(23+ix,24+iz,18);line(b,[23+ox,16,24+oz],[23+ix,19,24+iz],M.frame);
  }
  octFloor(t,23,39,4,17,M.roof);octShell(t,23,39,4,24,{base:18});
  for(let x=-4;x<=4;x++)for(let z=-4;z<=4;z++)if(edge((a,c)=>oct(a,c,4),x,z)&&b.get(23+x,20,39+z)===M.wall)b.box(23+x,19,39+z,23+x,22,39+z,M.glass);
  octRoof(t,23,39,5,24,2);
  for(const x of [17,29])t.column(x,2,10);t.flat([16,1,30,7],11);t.door([20,4,26,4],5,5);t.entrance(20,26);
  t.path([20,0,26,11]);t.path([10,10,36,12]);
  t.path([10,10,12,38]);t.path([34,10,36,38]);t.path([12,37,34,39]);
  t.path([7,18,12,20]);t.path([7,18,9,30]);t.path([7,28,12,30]);
  t.path([34,18,39,20]);t.path([37,18,39,30]);t.path([34,28,39,30]);
  t.reserve('唯一主信息柜',[15,7,18,9],3);t.reserve('仓库查询终端',[28,7,31,9],3);
  t.zone('环形营业与观测廊',[3,4,43,44]);t.zone('露天空井',[13,14,33,34]);
  // The plan's ground mask represents the ring and the lower well separately.
  t.p.floor=t.p.floor.flatMap(([x1,z,x2])=>{if(z<15||z>33)return [[x1,z,x2,z]];const rows=[];let start=null;for(let x=x1;x<=x2+1;x++){const ok=x<=x2&&!oct(x-23,z-24,9);if(ok&&start===null)start=x;if(!ok&&start!==null){rows.push([start,z,x-1,z]);start=null;}}return rows;});
  t.levels('环廊主地面 Y=4；中央空井底面 Y=1、顶部露天；后部冠体为不可进入的高窗构件。');out.push(t.finish());
 }
 {
  const t=create('phase_supply_vault','相位储罐与稳相环组',47,35,'高位封闭八角罐与双墩支承的竖向稳相环并列；前侧楼梯连接连续检修廊，罐与环内不写入介质。',style),{b,M}=t;
  closedTank(t,12,23,7,27,11);
  for(const x of [7,17])for(const z of [18,28]){t.box([x-1,z-1,x+1,z+1],4,5,M.base);t.column(x,z,11);}
  for(const z of [18,28]){line(b,[7,5,z],[17,10,z],M.frame);line(b,[17,5,z],[7,10,z],M.frame);}
  for(let x=5;x<=19;x++)for(let z=16;z<=30;z++)if(b.get(x,24,z)!=='air')b.set(x,24,z,M.color);
  for(let x=-10;x<=10;x++)for(let y=-10;y<=10;y++)if(oct(x,y,10)&&!oct(x,y,7))for(let z=23;z<=25;z++)b.set(35+x,23+y,z,z===24?M.color:(edge((a,c)=>oct(a,c,10),x,y)?M.frame:M.roof));
  for(const x of [29,41]){t.box([x-1,22,x+1,26],4,6,M.base);t.box([x,23,x,25],7,16,M.frame);t.p.columns.push([x,24]);}
  line(b,[29,6,24],[41,15,24],M.frame);line(b,[41,6,24],[29,15,24],M.frame);
  t.floor([7,11,41,16],10);rail(t,[7,11,41,16],11,(x,z)=>z===11&&x>=21&&x<=23);
  for(const x of [8,17,29,40])t.column(x,14,9);
  t.stairs([21,4,23,10],4,10);t.upper(10,[[7,11,41,16]]);t.path([21,11,23,14],10);t.path([8,12,40,14],10);
  line(b,[19,22,24],[25,22,24],M.color);t.column(22,24,21);
  t.entrance(21,23);t.path([21,0,23,3]);t.path([3,1,43,3]);
  t.reserve('样本与桶装交接空位',[27,5,34,9],3);t.zone('封闭高位储罐',[5,16,19,30]);t.zone('竖向稳相环',[25,22,45,26]);t.zone('楼梯与检修廊',[7,4,41,16]);
  t.levels('主甲板 Y=4；前侧楼梯接 Y=10 检修廊；储罐与稳相环为静态空壳。');out.push(t.finish());
 }
 {
  const t=create('anomaly_acceptance_lab','三叶式异常隔离实验室',47,47,'三个分离八角舱以窄玻璃廊连接中央分流厅；左右舱与后舱采用不同冠高，舱间保留室外间隙。',style),{b,M}=t;
  deck(t,(x,z)=>oct(x-10,z-17,9)||oct(x-36,z-17,9)||oct(x-23,z-36,10)||(x>=17&&x<=29&&z>=1&&z<=29)||(x>=15&&x<=31&&z>=13&&z<=21));
  for(const [cx,cz,r,top,rise] of [[10,17,7,17,3],[36,17,7,19,3],[23,36,8,22,4]]){
   octShell(t,cx,cz,r,top);windows(t,cx,cz,r,top);octRoof(t,cx,cz,r+1,top,rise);
   t.zone('独立隔离舱',[cx-r,cz-r,cx+r,cz+r]);t.reserve('隔离设备预留',[cx-3,cz-2,cx+3,cz+2],4);
  }
  t.room([19,6,27,21],13,5);t.flat([18,5,28,22],13);octShell(t,23,13,3,17,{base:14});octRoof(t,23,13,4,17,2);
  t.win([19,8,19,11],7,3);t.win([27,8,27,11],7,3);
  for(const [a,c] of [[17,19],[27,29]]){
   for(const z of [15,19])t.box([a,z,c,z],5,10,M.glass);t.rect([a,15,c,19],11,M.roof);
   t.door([a,16,c,18]);
  }
  for(const x of [21,25])t.box([x,21,x,28],5,11,M.glass);t.rect([21,21,25,28],12,M.roof);
  t.door([22,21,24,21]);t.door([22,28,24,28]);t.door([21,6,25,6],5,4);
  t.entrance(21,25);t.path([21,0,25,14]);t.path([21,15,25,19]);t.path([22,19,24,31]);
  t.path([14,16,21,18]);t.path([25,16,32,18]);
  t.reserve('分流登记空位',[20,8,20,10],3);t.zone('中央分流厅',[19,6,27,21]);t.zone('后部连接廊',[21,21,25,28]);
  t.levels('全部通行地面 Y=4；三个舱室单层通高，屋顶冠不另作楼层。');out.push(t.finish());
 }
 {
  const t=create('research_support_store','弧形保障设备与散热阵列',45,43,'双翼倾斜散热壳片与后弧三组空柱架组成露天马蹄院；三角支架落地，中央通路与设备位留空。',style),{b,M}=t;
  deck(t,(x,z)=>x>=1&&x<=43&&z>=1&&z<=41&&x+z>=7&&(44-x)+z>=7&&x+(42-z)>=7&&(44-x)+(42-z)>=7);
  for(const [cx,cz,h] of [[12,33,20],[22,36,24],[32,33,20]]){
   for(const [dx,dz] of [[-3,-3],[3,-3],[-3,3],[3,3],[-4,0],[4,0]])t.column(cx+dx,cz+dz,h);
   for(const y of [5,12,h])for(let x=-4;x<=4;x++)for(let z=-4;z<=4;z++)if(edge((a,c)=>oct(a,c,4),x,z))b.set(cx+x,y,cz+z,y===h?M.roof:M.frame);
   for(const dx of [-3,3])b.box(cx+dx,6,cz-2,cx+dx,h-1,cz+2,M.glass);
   t.zone('空培养柱架',[cx-4,cz-4,cx+4,cz+4]);
  }
  line(b,[16,14,33],[18,14,36],M.frame);line(b,[26,14,36],[28,14,33],M.frame);
  for(const mirror of [false,true]){
   const X=x=>mirror?44-x:x;
   for(let x=4;x<=12;x++)for(let z=7;z<=24;z++){
    const y=9+Math.floor((12-x)*1.4);b.set(X(x),y,z,z===7||z===24||z%5===2?M.frame:'gray_terracotta');b.set(X(x),y-1,z,M.color);
   }
   for(const z of [7,12,17,24]){
    t.column(X(4),z,19);t.column(X(12),z,8);line(b,[X(4),19,z],[X(12),5,z],M.frame);t.rect([Math.min(X(4),X(12)),z,Math.max(X(4),X(12)),z],5,M.frame);
   }
   for(const z of [7,15,24])t.column(X(14),z,7);
   t.rect([Math.min(X(12),X(14)),7,Math.max(X(12),X(14)),24],8,M.roof);
  }
  t.entrance(20,24);t.path([20,0,24,29]);t.path([15,25,29,27]);
  t.reserve('保障设备空位',[15,11,18,16],3);t.reserve('样本交接空位',[26,11,29,16],3);
  t.zone('左倾斜散热架',[4,7,14,24]);t.zone('右倾斜散热架',[30,7,40,24]);t.zone('开放保障庭院',[15,4,29,28]);
  t.levels('主甲板 Y=4；无可进入上层，后部空柱架与两翼散热片仅为静态构筑物。');out.push(t.finish());
 }
 return out;
};
