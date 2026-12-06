// Batch delivery and documentation sync. Save directories receive NBT files only.
const fs=require('node:fs');
const path=require('node:path');
const {spawnSync}=require('node:child_process');
const root=path.resolve(__dirname,'../../..');
const args=process.argv.slice(2);
const option=name=>args[args.indexOf(name)+1];
if(!args.includes('--save')||!args.includes('--client-jar'))throw Error('Required: --save <存档目录> --client-jar <1.21.1 client.jar>');
const save=path.resolve(option('--save'));
const redesign=args.includes('--redesign');
const date=args.includes('--date')?option('--date'):'2026-09-12';
const designs={
 field_station:'野外模块化科研驻站：U形分体营业舱、十字采样舱、筒拱机库与大型抛物面天线。航空设施采用样本整备坪和狭长野外跑道，保持轻型白蓝器材风格。',
 phase_station:'围绕同心、八角与三叶几何展开的相位设施：环廊观测中心、独立储罐与稳相环、三叶隔离实验室、开放保障设备阵列。储罐与散热装置作为独立构筑物，不附加通用仓库房壳。',
 remnant_exchange:'围绕旧构件再利用展开：石门楼加建市棚、旧礼堂遗物库、独立桁架拆解吊机、破拱与机械残骸。航空场以木栈台、旧石码头和拼补钢板表达回收材料施工。',
 far_reach_exchange:'围绕悬挑、偏心和错层展开：双楔交易舱、错层保管舱、开放双叉接收架、断裂菱形异常环。箭首与单侧悬臂航空甲板保留水平作业面，框架和碎片只放在其外侧。'
};
const docs=path.join(root,'CargoVerse-Docs/docs');
const docBase=path.join(docs,'10数据包定义与模板/07_贸易点');
const stations=[
 ['research','field_station','地平线野外科考站'],
 ['anomaly','phase_station','虚空相位研究站'],
 ['salvage','remnant_exchange','遗民打捞交换所'],
 ['anomaly','far_reach_exchange','远界异常交换站'],
 ['general','default','默认资源贸易点1']
];
function run(executable,argv){
 const result=spawnSync(executable,argv,{encoding:'utf8',maxBuffer:10*1024*1024,windowsHide:true});
 if(result.error)throw result.error;
 if(result.status!==0)throw Error(result.stderr||result.stdout||`Failed: ${executable}`);
 return result.stdout;
}
let count=0;
for(const [category,id,title] of stations.filter(s=>!redesign||s[1]!=='default')){
 const suffix=`resource/${category}/${id}`;
 const output=path.join(save,'generated/cargoverse/structures/trade_points',suffix);
 const preview=path.join(root,'CargoVerse-Assets/structure-previews',suffix);
 const imageDir=path.join(docs,'assets/images/trade_points',suffix);
 const doc=path.join(docBase,'resource',category,title+'.md');
 let content=fs.readFileSync(doc,'utf8');
 const report=JSON.parse(run(process.execPath,[path.join(__dirname,'terrace-farm.cjs'),'--station',id,'--output',output,'--client-jar',option('--client-jar'),'--preview',preview,...(args.includes('--overwrite')?['--overwrite']:[])]));
 console.log(`${title}: ${report.templates.length} NBT written`);
 console.log(run('powershell.exe',['-NoProfile','-ExecutionPolicy','Bypass','-File',path.join(__dirname,'render-previews.ps1'),'-InputJson',path.join(preview,'voxels.json'),'-OutputDirectory',imageDir]).trim());
 const prefix=`../../../../assets/images/trade_points/${suffix}`;
 const rows=report.templates.map(t=>`| \`${t.file}\` | ${t.name} | ${t.size.join(' × ')} | ${t.floorDescription||'作业地面 Y='+t.floorY} | ${t.notes} | [概念图](${prefix}/${t.file.slice(0,-4)}_exterior.png) |`);
 const reservations=report.templates.filter(t=>t.reserved.length).map(t=>`- **${t.name}**：${t.reserved.map(r=>`${r.label}（${r.min.join(', ')} → ${r.max.join(', ')}）`).join('；')}。`);
 const section=[
 '<!-- generated-resource-templates:start -->',
 `## 独立建筑模板`,'',
 `包含 **${report.templates.length} 个独立 NBT**，使用 Minecraft Java 1.21.1 原版方块。业务设备预留安装空间，模板不附带实例绑定或自然生成配置。`,
 ...(id==='default'?['','以下为默认测试点的可选附属模板，原有云天农庄结构与功能定义独立保留。']:[]),
 ...(designs[id]?['','### 造型与构筑物分工','',designs[id],'',...(redesign?['文件名中的 `room`、`store`、`cabin` 用作加载标识，实际建筑形态以模板清单为准。']:[])]:[]),
 '',`存放路径：\`<存档目录>/generated/cargoverse/structures/trade_points/${suffix}/\`。该目录仅存放 \`.nbt\` 文件。`,
 '',`![${title}建筑概念总览](${prefix}/overview.png)`,'',
 '概念图根据模板的实际方块布局离线绘制，材质和楼梯形状做了简化，并非游戏截图。','',
 '| 文件 | 建筑／构筑物 | 尺寸 X × Y × Z（格） | 高度基准 | 内容 | 图片 |',
 '| --- | --- | --- | --- | --- | --- |',...rows,'',
 `结构名称前缀：\`cargoverse:trade_points/${suffix}/\`，后接表中的文件名（去掉 \`.nbt\`）。`,'',
 '### 设备与航空作业预留','',
 '下列坐标相对各自模板原点，以 X, Y, Z 表示，边界均包含。常规入口／设备接近方向为北（-Z）；远界箭首出货甲板从南（+Z）后部操作带接近。各模板的作业面高度见表，抛物面天线观测台位于 Y=8；雷达、吊机、储罐和异常壳体属于设备或景观构筑物。露天平台上空保持开放，高于模板高度的净空范围不会自动清除模板之外的方块。','',
 ...reservations,'',
 '正式节点的出货、接收平台分为两个独立模板；侧边暂存棚和后部设备操作区避开停机区。观测杆、遗迹、错位环等外围构筑物应布置在飞行通道之外。',
 '<!-- generated-resource-templates:end -->',''
 ].join('\n');
 const generated=/<!-- generated-resource-templates:start -->[\s\S]*?<!-- generated-resource-templates:end -->\s*/;
 if(generated.test(content)){
  content=content.replace(generated,section+'\n');
 }else if(id==='default'){
  // The default demonstration point uses a different document outline.
  content=content.trimEnd()+'\n\n'+section;
 }else{
  if(!content.includes('## 经济字段'))throw Error('Missing documentation insertion point: '+doc);
  content=content.replace('## 经济字段',section+'\n## 经济字段');
 }
 if(id!=='default')content=content.replace(/^> 已同步内置(?:经济)?数据包；.*$/m,`> 已同步内置经济数据包；独立建筑模板与概念图见下文，模板尚未接入自然生成。`);
 fs.writeFileSync(doc,content,'utf8');
 count+=report.templates.length;
 console.log(`${title}: concept images and document synced`);
}
const index=path.join(docBase,'README.md');
let content=fs.readFileSync(index,'utf8');
let indexSection='## resource 建筑模板\n\n';
indexSection+='resource 目录中的 7 个正式贸易点与 1 个默认演示点均已有独立建筑模板。下表列出单体模板数量；模板之间的组合、场地衔接与自然生成配置分别处理。\n\n';
indexSection+='| 贸易点 | 模板数量 |\n| --- | ---: |\n';
for(const [category,id,title,n] of [
 ['agriculture','terrace_farm','梯田农林站',6],['ecology','aquaculture_station','云泽水产与育种站',6],['mining','deepcore_mine','深岩露天矿站',6],
 ...stations.map(s=>[...s,s[1]==='default'?3:6])
])indexSection+=`| [${title}](resource/${category}/${title}.md) | ${n} |\n`;
const indexPattern=/^## resource 建筑模板[^\n]*\n[\s\S]*?(?=^## |$(?![\s\S]))/m;
content=indexPattern.test(content)?content.replace(indexPattern,()=>indexSection+'\n'):content.trimEnd()+'\n\n'+indexSection;
fs.writeFileSync(index,content,'utf8');
console.log(`Completed: ${count} new NBT, five station documents and resource index.`);
