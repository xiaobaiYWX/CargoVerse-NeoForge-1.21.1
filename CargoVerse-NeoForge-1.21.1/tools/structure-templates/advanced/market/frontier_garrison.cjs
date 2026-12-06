const {pitched,canopy,highWindow,dogleg,rail,line}=require('./helpers.cjs');
module.exports=create=>{
 const S={frame:'deepslate_bricks',roof:'stone_bricks',wall:'brown_terracotta',color:'green_terracotta'},out=[];
 {
 const t=create('building_01','驻防补给管理楼',37,35,'低矮厚墙管理楼，前部值班查询厅和后部记录间各自留空；周边扶壁承托低屋面，抬高中央采光带，前门廊面向共用收发平台。',S);
 t.room([5,7,31,29],13,7);t.wall([5,21,31,21],13);t.flat([4,6,32,30],13);
 t.box([11,10,25,20],13,13,'air');highWindow(t,[11,10,25,20],13,17);
 for(const x of [4,32])for(const z of [7,14,21,29])t.column(x,z,13);
 for(const z of [7,29])for(const x of [5,12,24,31])t.column(x,z,13);
 canopy(t,[12,2,24,7],11);for(const z of [7,21,29])t.door([16,z,20,z],5,3);
 for(const x of [5,31])for(const z of [10,17,25])t.win([x,z,x,z+2],8,2);t.win([8,7,12,7],8,2);t.win([24,7,28,7],8,2);
 t.entrance(17,19);t.path([17,0,19,32]);t.reserve('主信息柜／值班查询',[8,10,13,16]);t.reserve('后部记录留空',[22,23,28,27]);t.zone('值班查询厅',[6,8,30,20]);t.zone('后部记录间',[6,22,30,28]);out.push(t.finish());
 }
 {
 const t=create('building_02','防务储备库',45,33,'厚墙三格储备库沿连续前廊分别开门，实体隔墙直达屋面；外侧扶壁与分段石砖顶表达加固仓体。三仓均为空壳，不布置武器或高价值材料。',S);
 for(let i=0;i<3;i++){
 const a=4+i*12,b=a+12;t.M.wall=['brown_terracotta','green_terracotta','brown_terracotta'][i];t.room([a,9,b,27],13,12);t.wall([a,9,a,27],14);t.wall([b,9,b,27],14);t.flat([a,8,b,28],14);t.box([a,8,a,28],14,15,t.M.base);t.box([b,8,b,28],14,15,t.M.base);
 for(const x of [a,b]){t.column(x,8,15);t.column(x,28,15);}t.door([a+4,9,a+8,9],5,4);t.win([a+4,27,a+8,27],10,2);t.win([a+4,9,a+8,9],10,2);
 t.path([a+5,3,a+7,24]);t.reserve('储备仓 '+(i+1),[a+1,13,a+4,24],4);t.reserve('储备仓 '+(i+1),[a+8,13,b-1,24],4);t.zone('独立储备仓 '+(i+1),[a+1,10,b-1,26]);
 }
 canopy(t,[3,3,41,9],11);for(const x of [16,28])t.column(x,4,10);t.entrance(21,23);t.path([21,0,23,7]);t.path([6,5,38,7]);out.push(t.finish());
 }
 {
 const t=create('building_03','医疗与口粮站',45,33,'左右两座单层小楼分别作为医疗与口粮空间，白绿医疗外墙和木色口粮外墙可直接区分；中部开敞休息廊连接两门，并保留面向前场的连续步行通道。',S);
 t.M.wall='white_terracotta';t.room([4,7,16,27],13,6);pitched(t,[3,6,17,28],13,4);
 t.M.wall='stripped_spruce_wood[axis=y]';t.room([28,7,40,27],13,6);t.M.roof='spruce_planks';pitched(t,[27,6,41,28],13,4);t.M.roof='stone_bricks';
 for(const a of [4,28]){t.door([a+4,7,a+8,7],5,4);for(const x of [a,a+12])t.win([x,11,x,23],8,3);t.win([a+3,27,a+9,27],8,3);t.reserve('内部设备留空',[a+2,17,a+9,24],3);t.zone(a===4?'医疗站空壳':'口粮站空壳',[a+1,8,a+11,26]);}
 t.M.frame='stripped_spruce_log[axis=y]';canopy(t,[16,10,28,23],11);t.door([16,14,16,17],5,3);t.door([28,14,28,17],5,3);
 t.entrance(20,24);t.path([20,0,24,29]);t.path([10,14,34,16]);t.path([9,3,11,16]);t.path([33,3,35,16]);t.path([9,3,35,5]);t.zone('开放休息廊',[17,11,27,22]);out.push(t.finish());
 }
 {
 const t=create('building_04','巡逻与警戒区',45,45,'左侧架高哨塔由双跑折返楼梯连接地面，顶部为有屋顶的开放观察台；地面另设低值班棚及空置巡逻检修门架。塔下、门架和巡逻场不含武器与载具。',S);
 const tower=[7,6,20,23];for(const x of [7,20])for(const z of [6,23])t.column(x,z,23);t.floor(tower,16);t.ring(tower,15,t.M.frame);
 for(const z of [6,23]){line(t.b,[7,8,z],[11,15,z],t.M.frame);line(t.b,[16,15,z],[20,8,z],t.M.frame);}
 rail(t,tower,17,(x,z)=>x===20&&z>=9&&z<=11);t.M.roof='spruce_planks';pitched(t,[6,5,21,24],24,2,{closed:false});t.ring(tower,23,t.M.frame);t.M.roof='stone_bricks';
 const st=dogleg(t,23,13,4,10,16,20);t.upper(16,[tower,st.upper]);t.p.upper.levels='有顶观察台与到达平台 Y=16';t.p.upper.zones.push(['开放观察台',[8,7,19,22]]);t.path(st.topPath,16);t.path([10,9,24,11],16);t.path([10,10,12,20],16);t.reserve('观察台空位',[14,15,18,20],3,16);
 t.room([5,30,18,40],11,13);pitched(t,[4,29,19,41],11,2);t.door([9,30,13,30],5,3);t.win([5,33,5,37],7,2);t.win([18,33,18,37],7,2);t.reserve('地面值班留空',[7,35,15,38]);
 for(const x of [28,39])for(const z of [31,39])t.column(x,z,18);
 for(const z of [31,39]){t.box([28,z,39,z],17,18,t.M.frame);t.rect([29,z,38,z],18,'green_terracotta');line(t.b,[28,14,z],[31,17,z],t.M.frame);line(t.b,[36,17,z],[39,14,z],t.M.frame);}for(const x of [28,39])t.box([x,31,x,39],17,18,t.M.frame);
 t.entrance(23,25);t.path([23,0,25,12]);t.path([35,3,37,42]);t.path([24,3,37,4]);t.path([10,26,37,28]);t.path([10,27,12,34]);t.reserve('检修场留空',[30,33,34,37],4);t.zone('地面值班棚',[6,31,17,39]);t.zone('空置巡逻检修框架',[28,31,39,39]);t.levels('地面值班与检修区 Y=4；观察台 Y=16；折返楼梯');out.push(t.finish());
 }
 return out;
};
