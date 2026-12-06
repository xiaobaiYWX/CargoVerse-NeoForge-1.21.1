const {pitched,hip,lean,rail}=require('./helpers.cjs');
module.exports=create=>{
 const S={frame:'stripped_spruce_log[axis=y]',roof:'terracotta',wall:'white_terracotta',color:'brown_terracotta',floor:'stone_bricks'},out=[];
 {
 const t=create('building_01','公共收货广场',43,35,'中央广场承担市场步行集散，两侧分别设置主信息柜亭与小型告示亭；中央保持开放，不设置卸货机器，航空收发统一使用本站共用 H 平台。',S);
 for(const x of [5,17])for(const z of [6,14,22])t.column(x,z,12);
 t.ring([5,6,17,22],12,t.M.frame);pitched(t,[4,5,18,23],13,4,{closed:false,step:8});
 t.box([5,6,5,22],5,8,t.M.wall);for(const z of [6,22])t.box([5,z,17,z],5,8,t.M.wall);
 for(const x of [31,38])for(const z of [12,23])t.column(x,z,10);
 const old=t.M.roof;t.M.roof='green_terracotta';hip(t,[30,11,39,24],11,2);t.M.roof=old;t.ring([31,12,38,23],10,t.M.frame);t.box([38,12,38,23],5,8,t.M.wall);
 rail(t,[2,2,40,32],5,(x,z)=>z===2&&x>=20&&x<=26);
 t.entrance(21,25);t.path([21,0,25,30]);t.path([10,16,35,18]);t.reserve('主信息柜亭',[7,9,10,13]);t.reserve('小型告示亭',[34,20,36,22]);t.zone('主信息柜亭',[6,7,16,21]);t.zone('步行集散广场',[19,4,29,30]);t.zone('告示小亭',[32,13,37,22]);out.push(t.finish());
 }
 {
 const t=create('building_02','生鲜街',37,43,'两列各四个空摊位围合七格宽街巷，背后分别保留服务通道；陶瓦雨篷交错一格高度，以灰绿、土红和暖黄色区分摊位，不放置摊桌和商品。',S);
 for(const [a,b] of [[6,14],[22,30]]){
 const back=a===6?a:b; t.wall([back,5,back,37],12);t.rect([back,5,back,37],12,t.M.frame);
 for(let i=0;i<4;i++){
 const z=5+i*8,face=a===6?b:a,h=10+i%2,col=['red_terracotta','green_terracotta','yellow_terracotta','white_terracotta'][i];
 for(const x of [a,b])for(const zz of [z,z+8])t.column(x,zz,h-1);
 t.ring([a,z,b,z+8],h-1,t.M.frame);lean(t,[a-1,z,b+1,z+8],h,h+1,a===6,col);
 t.wall([a,z,b,z],8);t.wall([a,z+8,b,z+8],8);
 t.door([back,z+3,back,z+5],5,3);t.path([a-2,z+3,b+2,z+5]);t.reserve('摊位留空',[a+1,z+1,b-1,z+2],2);
 }
 }
 t.zone('西排四个空摊位',[6,5,14,37]);t.zone('东排四个空摊位',[22,5,30,37]);t.entrance(16,20);t.path([16,0,20,40]);t.path([3,3,4,39]);t.path([32,3,33,39]);t.path([3,39,33,40]);t.zone('中央步行街',[15,4,21,38]);out.push(t.finish());
 }
 {
 const t=create('building_03','生活与珍品街',47,43,'一条折角步行街由三种门面构成：高山墙酒馆壳、单坡精品铺与低四坡珍品间。三者均为单层通高空间，避免以不可达假楼层增加外观；拐角保持开敞视线。',S);
 t.room([4,5,18,22],14,7);pitched(t,[3,4,19,23],14,5);t.win([8,5,14,5],9,4);t.door([9,22,13,22],5,4);for(const x of [4,18])t.win([x,10,x,16],8,4);
 t.room([23,5,39,16],11,8);const old=t.M.roof;t.M.roof='green_terracotta';t.shed([22,4,40,17],11,14);t.M.roof=old;t.win([25,16,37,16],6,4);t.door([29,16,33,16],5,4);
 t.room([31,25,42,37],12,11);hip(t,[30,24,43,38],12,3);t.win([34,25,39,25],7,3);t.door([31,29,31,33],5,4);t.win([42,28,42,34],7,3);
 t.entrance(20,22);t.path([20,0,22,39]);t.path([10,24,27,27]);t.path([10,18,12,26]);t.path([25,18,31,20]);t.path([30,14,32,19]);t.path([20,30,38,32]);
 t.reserve('酒馆内部留空',[7,8,15,17],4);t.reserve('精品铺内部留空',[26,7,36,10],3);t.reserve('珍品间内部留空',[34,27,39,28],3);t.zone('通高酒馆壳',[5,6,17,21]);t.zone('精品铺壳',[24,6,38,15]);t.zone('珍品间壳',[32,26,41,36]);t.zone('折角步行街',[20,18,29,38]);out.push(t.finish());
 }
 {
 const t=create('building_04','居民附楼',45,37,'三户连排双层住宅以统一檐口、不同陶瓦墙色区分门面。右侧三格宽楼梯通向后部共用连廊，二层三户均独立开门；后院和楼下储物位置留空。',S);
 for(let i=0;i<3;i++){
 const a=3+i*11,b=a+11;t.M.wall=['red_terracotta','white_terracotta','green_terracotta'][i];t.room([a,5,b,23],17,11);t.wall([a,5,a,23],17);t.wall([b,5,b,23],17);t.floor([a,5,b,23],10);t.rect([a,5,b,5],10,t.M.frame);
 t.shed([a,4,b,24],17,18);t.box([a,4,a,24],17,18,t.M.base);t.box([b,4,b,24],17,18,t.M.base);
 for(const z of [5,23]){t.door([a+4,z,a+6,z],5,3);t.win([a+8,z,a+9,z],6,3);t.win([a+3,z,a+7,z],12,3);}
 t.door([a+4,23,a+6,23],11,3);
 t.path([a+4,2,a+6,33]);t.reserve('住宅一层留空',[a+1,9,a+3,20],3);t.reserve('住宅二层留空',[a+1,9,a+3,20],3,10);t.zone('住宅 '+(i+1),[a+1,6,b-1,22]);
 }
 t.M.wall='white_terracotta';t.floor([3,24,41,29],10);for(const x of [3,14,25,36,41])t.column(x,29,9);
 rail(t,[3,24,41,29],11,(x,z)=>z===24);t.stairs([38,18,40,24],4,10);
 t.upper(10,[[3,5,36,23],[3,24,41,29]]);t.p.upper.levels='住宅二层与共用连廊 Y=10';
 for(let i=0;i<3;i++){const a=3+i*11;t.path([a+4,7,a+6,27],10);t.p.upper.zones.push(['住宅二层 '+(i+1),[a+1,6,a+10,22]]);}
 t.path([5,25,40,27],10);t.path([38,25,40,27],10);t.path([38,3,40,17]);t.entrance(18,20);t.path([7,2,40,3]);
 t.reserve('后院储物留空',[4,31,6,34]);t.levels('一层与后院 Y=4；二层与后廊 Y=10；外侧直跑楼梯');out.push(t.finish());
 }
 return out;
};
