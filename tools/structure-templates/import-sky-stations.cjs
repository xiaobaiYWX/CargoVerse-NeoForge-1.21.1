// Refresh existing sky stations from their recorded editor export locations.
// Usage: node tools/structure-templates/import-sky-stations.cjs <structures-root>
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const {decode, audit} = require('./trade-point-nbt.cjs');
const project = path.resolve(__dirname, '../..'), workspace = path.dirname(project);
assert(process.argv[2], 'Provide the exported structures root');
const sourceRoot = path.resolve(process.argv[2]);
const assetRoot = path.join(workspace, 'CargoVerse-Assets/structures/tradepoints');
const manifestFile = path.join(assetRoot, 'manifest.json');
const manifest = JSON.parse(fs.readFileSync(manifestFile, 'utf8'));
const date = new Intl.DateTimeFormat('en-CA', {timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit'}).format(new Date());
const pending = [];
for (const site of manifest.structures.filter(s => s.definition.includes('/sky_station/'))) {
  const source = fs.readFileSync(path.join(sourceRoot, site.source_relative));
  const root = decode(source), result = audit(root, project, date);
  assert(result.equipment_audit.pass, `${site.code}: ${result.equipment_audit.issues.join('; ')}`);
  assert(!result.has_jigsaws, `${site.code}: Unexpected jigsaw connector`);
  for (const type of ['input', 'output']) assert.equal(result.controllers.filter(c =>
    c.block === `cargoverse:warehouse_${type}_information_cabinet`).length, 1, `${site.code}: Missing ${type} cabinet`);
  assert(!root.blocks.some(b => root.palette[b.state].Name === 'cargoverse:warehouse_information_cabinet'), `${site.code}: Retired warehouse block`);
  pending.push({site, source, next: {...site, size: root.size, bytes: source.length, data_version: root.DataVersion,
    sha256: crypto.createHash('sha256').update(source).digest('hex'), ...result,
    export_verified: date, editor_instance_id_present: root.blocks.some(b => b.nbt?.InstanceId),
    runtime_publication: {...site.runtime_publication, ingame_verified: false}}});
}
const names = {trade_point_information_cabinet: '贸易点信息柜', cargo_manufacturing_platform: '货柜制造台',
  container_loader: '装载机', cargo_unloader: '卸载机', warehouse_input_information_cabinet: '收货信息柜',
  warehouse_output_information_cabinet: '发货信息柜', license_registration_terminal_placeholder: '注册终端占位设备',
  item_vending_machine: '物品售卖机'};
const facing = {north: '北', east: '东', south: '南', west: '西'};
const vector = a => '(' + a.join(', ') + ')', q = '`';
for (const {site, source, next} of pending) {
  fs.writeFileSync(path.join(assetRoot, site.file), source);
  manifest.structures[manifest.structures.findIndex(s => s.code === site.code)] = next;
  const file = path.join(workspace, site.design), old = fs.readFileSync(file, 'utf8');
  const marker = '## 既有方案与独立附件参考';
  assert(old.includes(marker), 'Missing historical-reference boundary: ' + file);
  const archiveLink = path.relative(path.dirname(file), path.join(assetRoot, site.file)).replaceAll('\\', '/');
  const deviceRows = Object.entries(names).flatMap(([key, name]) => {
    const devices = next.controllers.filter(c => c.block === 'cargoverse:' + key);
    return devices.length ? [`| ${name} | ${devices.length} | ${devices.map(c => vector(c.position) + ' ' + facing[c.facing]).join('；')} |`] : [];
  }).join('\n');
  const ranges = next.locators.filter(c => !c.block.endsWith('spawn_point')).map(c =>
    `| ${c.block.endsWith('unloading_point') ? '卸载' : '装载'} | ${vector(c.position)} | ${vector(c.offset)} | ${c.width.join(' × ')} | ${vector(c.range.min)} → ${vector(c.range.max)} |`).join('\n');
  const spawn = next.locators.find(c => c.block.endsWith('spawn_point'));
  const origin = spawn.position.map((v, i) => v + spawn.offset[i]);
  const head = `# ${site.name} · 结构总览

## 当前整站模板

${date} 同步玩家重新布置并导出的整站模板。仓库显示已拆为收货信息柜与发货信息柜各一台，原统一仓库信息柜已从当前模板中移除；两种终端共享本站实例，业务由资源表收售目录决定。

| 项目 | 已导出内容 |
| --- | --- |
| 设计编号／贸易点定义 | ${site.code} / ${q}${site.definition}${q} |
| 当前发布模板 ID | ${q}${site.template}${q} |
| 原始导出相对路径 | ${q}generated/cargoverse/structures/${site.source_relative}${q} |
| 项目资产归档 | [${site.file}](<${archiveLink}>) |
| 实际尺寸 X × Y × Z | **${next.size.join(' × ')}** |
| DataVersion／文件大小 | ${next.data_version} / ${next.bytes} 字节 |
| 交付方式 | 整站单文件，业务设备与作业平台已包含 |
| 当前状态 | 自然生成、指令结构及经济绑定已接入；新模板实机待验收 |

世界结构与悬空高度见[生成规则](<../生成规则/00_生成规则.md>)，其他站点从[贸易点目录](<../../../README.md>)进入对应结构总览。

### 整站设备实录

坐标为未旋转模板局部坐标；只按控制器计台数。本站 ${next.controllers.length} 台多方块设备的部件、朝向和控制器 NBT 已通过静态核对。

| 设备 | 台数 | 控制器坐标与朝向 |
| --- | ---: | --- |
${deviceRows}

收货信息柜对应 acquisitions，发货信息柜对应 sales。预留设备不自动增加出售、收购、注册或商店业务。

### 货柜生成原点

生成点方块位于 ${vector(spawn.position)}，偏移 ${vector(spawn.offset)}，有效生成原点为 **${vector(origin)}**。生成点只提供原点，不把其历史宽度字段当作制造容量；放置占用由所选货柜 NBT 的实际尺寸决定。

### 装卸定位点与检测范围

最小角包含、最大角不包含。范围记录不代替实际净空和完整货柜识别测试。

| 定位点 | 方块坐标 | 偏移 X/Y/Z | 宽度 X × Y × Z | 检测范围最小角 → 最大角 |
| --- | --- | --- | --- | --- |
${ranges}

### 发布与验收

资产归档逐字节保留新导出。发布副本清除编辑时实例与定位点绑定字段；自然生成及 ${q}/place structure cargoverse:trade_point/${site.definition.substring(11)}${q} 通过结构生成桥重新绑定信息柜、收发终端和定位点。尺寸与生成高度沿用本站规则；两种信息柜显示、装卸与制造需在新生成实例中验收。

`;
  fs.writeFileSync(file, head + old.substring(old.indexOf(marker)));
  const summaryFile = path.join(path.dirname(path.dirname(file)), '00_总体说明.md');
  let summary = fs.readFileSync(summaryFile, 'utf8');
  const notice = `> **当前发布模板（${date}）：** 已同步收货、发货信息柜拆分后的整站导出，尺寸 ${next.size.join('×')}。设备坐标、生成原点及装卸范围见[结构实录](<结构设计/00_结构总览.md>)；下方早期设计图保留为历史参考。`;
  if (/^> \*\*当前发布模板（.*$/m.test(summary)) summary = summary.replace(/^> \*\*当前发布模板（.*$/m, notice);
  else summary = summary.replace(/^(# .*)\r?\n/, '$1\n\n' + notice + '\n');
  fs.writeFileSync(summaryFile, summary);
}
manifest.last_recheck = date;
manifest.equipment_audit = {date, sites: manifest.structures.length, passed_sites: manifest.structures.length,
  remaining_sites: [], controllers_checked: manifest.structures.reduce((n, s) => n + s.controllers.length, 0), incomplete_multiblock_devices: 0};
manifest.latest_export_review = {date, updated_templates: pending.map(p => p.site.code), rejected_templates: []};
fs.writeFileSync(manifestFile, JSON.stringify(manifest, null, 2) + '\n');
console.log(JSON.stringify({skyStations: pending.length, changed: pending.filter(p => p.site.sha256 !== p.next.sha256).length,
  resized: pending.filter(p => JSON.stringify(p.site.size) !== JSON.stringify(p.next.size)).map(p => p.site.code),
  controllers: manifest.equipment_audit.controllers_checked}));
