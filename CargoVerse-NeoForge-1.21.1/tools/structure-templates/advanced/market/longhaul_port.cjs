const {pitched,hip,canopy,highWindow,dogleg,line,rail}=require('./helpers.cjs');
module.exports=create=>{
 const S={roof:'stone_bricks',frame:'polished_deepslate',color:'cyan_terracotta'},out=[];
 {
 const t=create('building_01','干线接货管理亭',35,29,'港务接货亭采用大面朝向平台的观察窗、侧边雨廊与低四坡屋顶；进深内分出值班和记录带，主体不包含额外停机坪。',S);
 t.room([12,6,30,24],12,9);hip(t,[11,5,31,25],12,3);
 canopy(t,[3,5,12,25],11);t.win([15,6,27,6],7,4);t.win([30,10,30,20],7,3);
 t.door([12,12,12,15],5,3);t.door([19,24,23,24],5,3);
 t.entrance(6,8);t.path([6,0,8,20]);t.path([6,12,24,14]);t.path([20,12,22,27]);t.reserve('接货值班台',[15,8,26,10]);t.reserve('记录设备带',[25,17,28,21]);t.zone('接货值班厅',[13,7,29,23]);t.zone('侧向雨廊',[4,6,11,24]);out.push(t.finish());
 }
 {
 const t=create('building_02','港务调度楼',47,35,'低层调度大厅连接偏置玻璃塔台；外侧双跑折返楼梯带中间平台，可从地面连续到达塔台。调度楼为主交易锚点，塔台避开共用平台进近方向。',S);
 t.room([4,5,32,29],12,7);t.floor([4,5,32,29],12);t.ring([4,5,32,29],12,t.M.roof);
 for(const x of [4,11,18]){t.column(x,5,11);t.column(x,29,11);}
 for(const x of [7,15,23]){t.door([x,5,x+4,5],5,4);t.win([x,29,x+4,29],8,3);}
 for(const z of [9,17])t.win([4,z,4,z+5],8,3);
 for(const x of [5,12,19])t.rect([x,6,x,28],13,t.M.frame);
 const tower=[22,8,32,25];
 t.box([22,8,22,25],13,20,t.M.wall);t.box([32,8,32,25],13,20,t.M.wall);t.box([22,8,32,8],13,20,t.M.wall);t.box([22,25,32,25],13,20,t.M.wall);
 for(const x of [22,32])for(const z of [8,25]){t.column(x,z,11);t.box([x,z,x,z],13,20,t.M.frame);}
 t.ring(tower,14,t.M.color);for(const x of [22,32])t.win([x,9,x,24],15,4);for(const z of [8,25])t.win([23,z,31,z],15,4);t.ring(tower,20,t.M.frame);hip(t,[21,7,33,26],21,2);
 const st=dogleg(t,35,13,4,8,12,32);t.door([32,9,32,11],13,3);t.upper(12,[tower,st.upper]);t.p.upper.levels='塔台与到达平台 Y=12';t.p.upper.zones.push(['玻璃调度塔台',[23,9,31,24]]);
 t.path(st.topPath,12);t.path([24,9,34,11],12);t.path([24,10,26,23],12);t.reserve('塔台控制席留空',[28,16,30,23],3,12);
 t.entrance(15,17);t.path([15,0,17,26]);t.path([7,17,29,19]);t.path([35,2,37,12]);t.path([15,2,37,3]);t.reserve('主信息柜',[6,8,10,12]);t.reserve('调度席留空',[24,20,29,26],4);t.zone('调度大厅',[5,6,31,28]);t.levels('调度大厅 Y=4；塔台 Y=12；室外折返楼梯');out.push(t.finish());
 }
 {
 const t=create('building_03','建设物资场',45,39,'开放建设物资样场采用一侧连续低棚和对侧三组静态样构门架，中部保持大块空场及环形步行空间；不放置实际建材堆或货运机器。',S);
 for(const x of [4,14])for(const z of [5,14,23,32])t.column(x,z,11);
 t.ring([4,5,14,32],11,t.M.frame);pitched(t,[3,4,15,33],12,2,{closed:false,step:9});
 for(const z of [8,20,32]){for(const x of [30,40])t.column(x,z,16);t.box([30,z,40,z],15,16,t.M.frame);t.rect([31,z,39,z],16,'yellow_terracotta');line(t.b,[30,12,z],[33,15,z],t.M.frame);line(t.b,[37,15,z],[40,12,z],t.M.frame);}
 rail(t,[2,2,42,36],5,(x,z)=>z===2&&x>=18&&x<=26);
 t.entrance(20,24);t.path([20,0,24,34]);t.path([17,4,28,6]);t.path([17,33,28,35]);t.path([17,4,19,35]);t.path([26,4,28,35]);t.reserve('物资样场留空',[21,10,25,29],4);t.reserve('棚下设备留空',[6,8,11,29],3);t.zone('低棚材料展示带',[5,6,13,31]);t.zone('中央开放物资场',[16,7,28,32]);t.zone('静态样构门架',[30,7,40,33]);out.push(t.finish());
 }
 {
 const t=create('building_04','航修与地勤库',47,43,'两座低库房夹持开敞地勤院，后端布置固定门式检修吊架；大开口朝向院内，前方保持开放。吊架无吊钩和机械功能，仓内及院中全部留空。',S);
 for(const [a,b] of [[4,14],[32,42]]){t.room([a,6,b,36],13,10);pitched(t,[a-1,5,b+1,37],13,2);t.win([a+3,6,b-3,6],8,3);const face=a===4?b:a;for(const z of [10,24]){t.door([face,z,face,z+6],5,5);t.path([a+2,z+2,b-2,z+4]);}t.reserve('地勤库留空',[a+2,18,b-2,21],4);t.zone('地勤库',[a+1,7,b-1,35]);}
 for(const x of [15,31])for(const z of [34,38])t.column(x,z,23);
 for(const z of [34,38]){t.box([15,z,31,z],17,18,t.M.frame);t.box([15,z,31,z],22,23,t.M.frame);line(t.b,[15,18,z],[23,22,z],t.M.frame);line(t.b,[23,22,z],[31,18,z],t.M.frame);t.rect([16,z,30,z],18,'yellow_terracotta');}
 t.box([15,34,15,38],22,23,t.M.frame);t.box([31,34,31,38],22,23,t.M.frame);
 t.entrance(21,25);t.path([21,0,25,40]);for(const z of [12,26])t.path([7,z,39,z+2]);t.reserve('开放航修院留空',[18,17,28,24],5);t.zone('开放地勤院',[16,7,30,33]);t.zone('静态检修门架',[15,34,31,38]);out.push(t.finish());
 }
 return out;
};
