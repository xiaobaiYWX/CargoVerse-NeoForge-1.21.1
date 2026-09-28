const {pitched,closedLean,highWindow,canopy}=require('./helpers.cjs');
module.exports=create=>{
 const S={roof:'cyan_terracotta',color:'cyan_terracotta',frame:'polished_deepslate'},out=[];
 {
 const t=create('building_01','民生分拣厅',43,39,'中央通长分拣厅，两侧留整条设备带；高侧窗与双坡屋面共同形成上高下低的物流棚轮廓。前后门贯通，入口侧留主信息柜位。',S);
 t.room([5,7,37,34],13,8);
 closedLean(t,[4,6,16,35],13,17,true);closedLean(t,[26,6,38,35],13,17,false);
 for(const x of [16,26])for(const z of [7,16,25,34])t.column(x,z,16);
 highWindow(t,[16,7,26,34],17,21);
 for(const x of [5,37])for(const z of [10,18,26])t.win([x,z,x,z+4],8,3);
 for(const z of [7,34]){t.box([16,z,26,z],12,16,t.M.wall);t.win([18,z,24,z],12,3);t.door([18,z,24,z],5,6);}
 canopy(t,[15,2,27,7],11);t.entrance(19,23);
 t.path([19,0,23,37]);t.path([8,11,34,13]);
 t.reserve('主信息柜／入口值班',[8,8,12,10]);t.reserve('左侧分拣设备带',[8,16,13,30],4);t.reserve('右侧分拣设备带',[29,16,34,30],4);
 t.zone('通高中央作业厅',[16,8,26,33]);t.zone('分拣设备带',[7,14,14,32]);t.zone('分拣设备带',[28,14,35,32]);out.push(t.finish());
 }
 {
 const t=create('building_02','成品补给仓',43,31,'三个完整分隔的成品仓室，统一面向前廊开门。独立低坡屋顶、同高窄窗和连续雨棚区分仓格，内部留空。',S);
 for(let i=0;i<3;i++){
 const x=4+i*11,r=[x,8,x+11,26];t.room(r,12,11);
 t.wall([x,8,x,26],14);t.wall([x+11,8,x+11,26],14);closedLean(t,[x,7,x+11,27],13,14,i%2===0);
 t.door([x+4,8,x+7,8],5,4);t.win([x+3,26,x+8,26],9,2);
 t.path([x+4,3,x+6,23]);t.reserve(['口粮仓','工装仓','灯具仓'][i],[x+1,13,x+3,23],4);t.reserve('整仓留空',[x+8,12,x+10,24],4);t.zone(['口粮仓','工装仓','灯具仓'][i],[x+1,9,x+10,25]);
 }
 canopy(t,[3,3,38,8],11);for(const x of [15,26])t.column(x,4,10);t.path([6,5,35,7]);t.entrance(19,23);t.path([19,0,23,4]);out.push(t.finish());
 }
 {
 const t=create('building_03','到货验收台',39,25,'左侧开放验收廊，右侧封闭检验室；沿廊保留连续通行面，检验室面向长廊开门。该台仅供人工验收，货物收发使用共用平台。',S);
 t.room([25,5,34,20],12,7);t.flat([24,4,35,21],12);
 for(const x of [5,15,25])for(const z of [5,20])t.column(x,z,10);
 t.ring([5,5,25,20],10,t.M.frame);pitched(t,[4,4,25,21],11,2,{closed:false,step:10});
 t.door([25,10,25,14],5,4);t.win([28,5,32,5],7,3);t.win([34,9,34,16],7,3);
 t.entrance(8,12);t.path([8,0,12,12]);t.path([8,10,31,12]);t.reserve('长廊检验工作带',[7,15,22,18]);t.reserve('室内检验设备',[28,15,32,18]);t.zone('开放验收廊',[6,6,24,19]);t.zone('检验室',[26,6,33,19]);out.push(t.finish());
 }
 {
 const t=create('building_04','小型运营柜面',29,31,'玻璃候办前厅与后部办公间前后衔接；三格以上队列通道直达后间。只留辅助登记服务空间，主信息柜设于民生分拣厅。',S);
 t.room([5,5,23,25],12,9);t.wall([5,15,23,15],12);
 for(const x of [5,23])t.win([x,6,x,13],6,5);t.win([6,5,22,5],6,5);
 t.flat([4,4,24,15],12);t.flat([4,15,24,26],14);t.box([5,15,23,15],12,13,t.M.wall);t.box([5,25,23,25],12,13,t.M.wall);for(const x of [5,23])t.box([x,15,x,25],12,13,t.M.wall);
 for(const z of [5,15,25])t.door([12,z,16,z],5,3);
 for(const x of [5,23])t.win([x,18,x,22],8,3);
 t.entrance(13,15);t.path([13,0,15,28]);t.reserve('候办登记柜面',[7,8,10,12]);t.reserve('后间办公留空',[18,18,21,23]);t.zone('候办前厅',[6,6,22,14]);t.zone('运营办公',[6,16,22,24]);out.push(t.finish());
 }
 return out;
};
