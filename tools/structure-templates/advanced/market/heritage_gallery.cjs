const {pitched,hip,canopy,closedLean,rail,line}=require('./helpers.cjs');
module.exports=create=>{
 const S={frame:'stripped_dark_oak_log[axis=y]',roof:'deepslate_tiles',wall:'white_terracotta',color:'terracotta',floor:'polished_andesite'},out=[];
 {
 const t=create('building_01','珍品展厅',39,45,'中央高厅与两侧低廊构成木石商馆，轴线由入口门廊贯穿展览区抵达后部洽谈室。壁龛嵌入两侧厚墙，中央净宽保持通行；不摆放展品和家具。',S);
 t.room([5,7,33,32],13,7);
 closedLean(t,[4,6,12,33],13,16,true);closedLean(t,[26,6,34,33],13,16,false);
 for(const x of [12,26]){for(const z of [7,15,23,32])t.column(x,z,18);t.box([x,7,x,32],16,19,t.M.wall);for(const z of [10,18,26])t.win([x,z,x,z+4],17,2);}
 for(const z of [7,32])t.box([12,z,26,z],12,19,t.M.wall);
 pitched(t,[11,6,27,33],20,5,{step:8});for(const z of [7,32])t.win([16,z,22,z],14,4);
 canopy(t,[13,2,25,7],12);
 t.room([12,32,26,40],12,7);hip(t,[11,31,27,41],12,3);
 for(const z of [7,32])t.door([17,z,21,z],5,5);t.door([18,40,20,40],5,3);
 for(const x of [5,33])for(const z of [11,19,27]){t.win([x,z,x,z+2],9,3);const face=x===5?6:32;t.box([face,z-1,face,z+3],5,9,t.M.base);t.door([face,z,face,z+2],6,2);}
 for(const x of [12,26])t.win([x,35,x,38],7,3);
 t.entrance(18,20);t.path([18,0,20,43]);t.path([9,11,29,13]);t.path([9,19,29,21]);t.reserve('主信息柜／入口接待',[14,9,16,12]);t.reserve('左侧展览带',[8,24,10,29]);t.reserve('右侧展览带',[28,24,30,29]);t.reserve('洽谈区留空',[14,35,16,38]);t.zone('中央高展厅',[13,8,25,31]);t.zone('后部洽谈室',[13,33,25,39]);out.push(t.finish());
 }
 {
 const t=create('building_02','酒藏与成品间',43,37,'酒藏层下沉三格，前方采光井由三格宽阶梯通入；另一组室内短梯连通右侧地面封装间。上部石肋拱形屋盖、右侧木色四坡屋顶形成两个可辨认体量。',S);
 const cellar=[4,12,22,31],well=[6,5,14,12];
 t.box(cellar,2,4,'air');t.floor(cellar,1);t.box(well,2,4,'air');t.floor(well,1);
 for(const r of [[4,12,22,12],[4,31,22,31],[4,12,4,31],[22,12,22,31]])t.box(r,2,9,t.M.base);
 for(const z of [12,18,24,31])for(const x of [4,22])t.column(x,z,10,2);
 for(let x=3;x<=23;x++){
 const h=10+Math.round(6*Math.sqrt(Math.max(0,1-((x-13)/10)**2)));
 for(let z=11;z<=32;z++){const rib=[11,17,23,32].includes(z);t.b.set(x,h-1,z,rib?'stone_bricks':t.M.roof);t.b.set(x,h,z,rib?'stone_bricks':t.M.roof);}
 if(x>=4&&x<=22)for(const z of [12,31])t.box([x,z,x,z],9,h-2,t.M.base);
 }
 for(const x of [4,22])t.box([x,12,x,31],10,11,t.M.base);
 t.win([8,12,18,12],9,3);t.win([8,31,18,31],9,3);
 for(const x of [6,14])t.box([x,5,x,12],2,4,t.M.base);t.box([6,5,14,5],2,4,t.M.base);
 rail(t,[6,5,14,12],5,(x,z)=>(z===5&&x>=9&&x<=11)||z===12);
 t.box([9,5,11,10],2,4,'air');t.floor([9,5,11,10],1);t.stairs([9,5,11,8],1,4,'north');
 t.door([9,12,11,12],2,4);
 t.room([24,14,38,31],12,7);const old=t.M.roof;t.M.roof='dark_oak_planks';hip(t,[23,13,39,32],12,3);t.M.roof=old;
 t.win([28,14,34,14],8,3);t.win([38,18,38,27],8,3);t.door([29,31,33,31],5,3);
 t.door([22,20,24,22],2,6);t.floor([24,20,26,22],4);t.stairs([20,20,23,22],1,4,'east');
 t.upper(1,[cellar,well]);t.p.upper.levels='下沉酒藏层 Y=1';t.p.upper.zones.push(['下沉酒藏',[5,13,21,30]]);
 t.path([9,9,11,27],1);t.path([9,20,19,22],1);t.reserve('酒藏留空',[14,25,20,29],4,1);t.reserve('酒藏留空',[14,14,19,18],4,1);
 t.entrance(9,11);t.path([9,0,11,4]);t.path([24,20,33,22]);t.path([30,20,32,34]);t.reserve('封装间留空',[26,25,28,29]);t.zone('地面封装间',[25,15,37,30]);t.zone('下沉酒藏投影',[4,12,22,31]);t.levels('地面封装间 Y=4；下沉酒藏 Y=1；两组短梯连通');out.push(t.finish());
 }
 {
 const t=create('building_03','宝石验收台',31,31,'方形木石验收间，正面门廊和两侧高窗共同限定安静的鉴定空间；后角设独立储存小间，其余保持开敞。无宝石、秤台和贵重装饰。',S);
 t.room([5,7,25,25],13,10);const old=t.M.roof;t.M.roof='dark_oak_planks';hip(t,[4,6,26,26],13,4);t.M.roof=old;
 canopy(t,[10,2,20,7],11);t.wall([18,18,25,18],13);t.wall([18,18,18,25],13);t.door([18,20,18,22],5,3);
 t.door([13,7,17,7],5,4);for(const x of [5,25])t.win([x,10,x,15],7,4);t.win([8,25,15,25],7,4);
 t.entrance(14,16);t.path([14,0,16,22]);t.path([14,20,22,22]);t.reserve('鉴定工作留空',[8,12,11,20]);t.reserve('内角储藏',[20,23,23,24]);t.zone('开敞鉴定厅',[6,8,24,17]);t.zone('角部储藏',[19,19,24,24]);out.push(t.finish());
 }
 {
 const t=create('building_04','修复封装室',35,39,'长条修复工作室采用三段重复木梁和单向高侧窗屋面，前后各设人员门。中央工作面和侧边通道留空，不内置加工设备。',S);
 t.room([5,6,29,33],13,8);
 for(const [a,b] of [[4,14],[14,24],[24,30]]){
 closedLean(t,[a,5,b,34],13,17,true);t.box([b,6,b,33],13,17,t.M.frame);t.win([b,8,b,31],14,3);
 for(const z of [6,15,24,33])t.column(b,z,17);
 }
 t.box([29,6,29,33],12,15,t.M.wall);
 for(const x of [5,29])for(const z of [9,18,27])t.win([x,z,x,z+3],7,4);
 for(const z of [6,33]){t.door([16,z,20,z],5,4);t.win([8,z,12,z],8,3);t.win([23,z,27,z],8,3);}
 t.entrance(17,19);t.path([17,0,19,36]);t.path([7,11,27,13]);t.reserve('修复工作区',[7,17,12,29]);t.reserve('封装工作区',[21,17,23,29]);t.zone('修复工作间',[6,7,28,32]);out.push(t.finish());
 }
 return out;
};
