// Import reviewed exports without changing the editor's save or template geometry.
// Usage: node tools/structure-templates/import-ground-stations.cjs <structures-root> [--skip G05]
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const assert = require('node:assert/strict');
const {decode, audit} = require('./trade-point-nbt.cjs');
const {STATIONS, DOCS, stationDirectory, loadEconomy} = require('./ground-station-design.cjs');
const {SETS, BIOMES, loadDesign} = require('./trade-point-worldgen.cjs');
const project = path.resolve(__dirname, '../..'), workspace = path.dirname(project);
const sourceRoot = path.resolve(process.argv[2] || '');
assert(process.argv[2], 'Provide the exported structures root');
const skipped = new Set(process.argv.includes('--skip') ? process.argv[process.argv.indexOf('--skip') + 1].split(',') : []);
const assetRoot = path.join(workspace, 'CargoVerse-Assets/structures/tradepoints');
const manifestFile = path.join(assetRoot, 'manifest.json');
const manifest = JSON.parse(fs.readFileSync(manifestFile, 'utf8'));
const date = new Intl.DateTimeFormat('en-CA', {timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit'}).format(new Date());
const status = '> **已接入：** 已同步导出 NBT、贸易点定义、资源表、结构绑定及首版自然生成配置。预览来自实际 NBT；地形效果、货柜装卸和到访流程仍待游戏内验收。';
const write = (file, text) => { fs.mkdirSync(path.dirname(file), {recursive: true}); fs.writeFileSync(file, text); };
const pending = [];
for (const site of STATIONS.filter(s => !skipped.has(s.code))) {
  const previousEntry = manifest.structures.find(s => s.code === site.code);
  const relative = previousEntry?.source_relative || `trade_point/${site.category}/ground_station/${site.key}.nbt`;
  const biomes = previousEntry ? loadDesign(workspace, previousEntry).biomes : BIOMES[site.biome];
  assert(biomes?.length, `${site.code}: Missing station biome design`);
  const bytes = fs.readFileSync(path.join(sourceRoot, relative));
  const root = decode(bytes), economy = loadEconomy(workspace, site);
  const result = audit(root, project, date, {manufacturing: false, sales: economy.table.sales.length > 0, acquisitions: true});
  assert(result.equipment_audit.pass, `${site.code}: ${result.equipment_audit.issues.join('; ')}`);
  assert(!result.has_jigsaws, `${site.code}: Unexpected jigsaw connector`);
  const notes = [];
  if (Math.max(root.size[0], root.size[2]) > 48) notes.push(`实际水平尺寸 ${root.size[0]}×${root.size[2]}，超过原定 48×48 边长预算；保留本次实物，未裁切。`);
  if (!economy.table.sales.length) notes.push('实物保留装载机、装载定位点与发货信息柜，但 sales 为空，不提供出售业务。');
  if (result.controllers.some(c => c.block.endsWith('license_registration_terminal_placeholder'))) notes.push('模板中的注册终端未配置注册模块，不提供品牌注册或领柜。');
  notes.push('两处装卸范围均为 15×8×15；高度超过 8 格的货柜不能据此视为已可装卸，S/M 柜须逐型号实测。');
  pending.push({site, bytes, economy, biomes, entry: {
    code: site.code, name: site.name, definition: site.definition,
    template: `cargoverse:trade_points/${site.category}/ground_station/${site.key}`,
    source_relative: relative, file: `${site.category}/ground_station/${site.key}.nbt`,
    design: path.relative(workspace, path.join(stationDirectory(workspace, site), '结构设计/00_结构总览.md')).replaceAll('\\', '/'),
    size: root.size, data_version: root.DataVersion, bytes: bytes.length,
    sha256: crypto.createHash('sha256').update(bytes).digest('hex'), ...result,
    export_verified: date, editor_instance_id_present: root.blocks.some(b => b.nbt?.InstanceId),
    services: {manufacturing: false, sales: economy.table.sales.length > 0, acquisitions: true}, review_notes: notes,
  }});
}

for (const {site, bytes, economy, biomes, entry} of pending) {
  write(path.join(assetRoot, entry.file), bytes);
  const previous = manifest.structures.findIndex(s => s.code === site.code);
  if (previous >= 0) {
    entry.runtime_publication = manifest.structures[previous].runtime_publication;
    manifest.structures[previous] = entry;
  } else manifest.structures.push(entry);
  const dir = stationDirectory(workspace, site);
  const overviewFile = path.join(dir, '结构设计/00_结构总览.md');
  const buildingReference = fs.readFileSync(overviewFile, 'utf8').match(/\n## 建筑制作参考[\s\S]*/)?.[0] || '';
  for (const relative of fs.readdirSync(dir, {recursive: true}).filter(f => f.endsWith('.md'))) {
    const file = path.join(dir, relative);
    let text = fs.readFileSync(file, 'utf8').replace(/^> \*\*待实现内容：\*\*.*$/m, status)
      .replaceAll('经济定义预定 ID', '经济定义 ID').replaceAll('世界结构预定 ID', '世界结构 ID')
      .replaceAll('整站模板预定 ID', '整站模板 ID').replaceAll('，尚无 NBT', '')
      .replaceAll('| 预定值', '| 当前值');
    if (relative === '00_总体说明.md') {
      text = text.replace(/^\| 首版占地目标[^\n]+$/m, `| 当前导出尺寸 | ${entry.size.join('×')}（X×Y×Z）；以实物记录为准 |`);
      if (!text.includes('## 当前结构预览')) text += '\n## 当前结构预览\n\n'
        + `![${site.name}整站 NBT 预览](<结构设计/assets/structure_preview.png>)\n\n`
        + '直接读取项目发布模板及本地原版、Create 和 CargoVerse 模型与纹理绘制；非游戏截图，特殊方块实体外观有简化。'
        + '设备坐标、范围和导出差异见[当前结构实录](<结构设计/00_结构总览.md>)。\n';
    }
    if (relative.endsWith('01_外观与装饰参考.md')) {
      text = text.replace('本站没有现成概念图、NBT 或实际搭建记录；后续成果放在本目录，并保留本页作为功能与风格依据。',
        '当前 NBT 与预览已记录在结构总览。本页保留原设计意图；具体布局、尺寸与设备以最新实物为准。');
    }
    if (relative.endsWith('定义设计\\00_贸易点定义.md')) {
      text = text.replace('不设置装载设备、注册、制造及生成点', '实物装载设备无出售业务，不提供注册、制造及生成点服务')
        .replace('接入时应让结构验收按业务判断必需设备', '结构验收已按业务判断必需设备');
    }
    write(file, text);
  }
  const tableFile = path.join(workspace, DOCS, '06_资源表', site.definition.substring(11) + '.md');
  write(tableFile, fs.readFileSync(tableFile, 'utf8').replace(/^> \*\*待实现内容：\*\*.*$/m, status));
  const q = '`', vector = a => '(' + a.join(', ') + ')';
  const controllers = entry.controllers.map(c => `| ${q}${c.block}${q} | ${vector(c.position)} | ${c.facing} |`).join('\n');
  const locators = entry.locators.map(c => `| ${c.block.endsWith('unloading_point') ? '卸载' : '装载'} | ${vector(c.position)} | ${vector(c.offset)} | ${c.width.join('×')} | ${vector(c.range.min)} → ${vector(c.range.max)} |`).join('\n');
  const overview = `# ${site.name} · 结构总览

${status}

## 当前结构预览

![${site.name}整站预览](<assets/structure_preview.png>)

本图直接读取发布 NBT 与本地原版、Create 及 CargoVerse 模型和纹理绘制。非游戏截图；箱子、告示牌等特殊方块实体外观有简化，实体未绘制。

## 发布模板与尺寸

| 项目 | 当前记录 |
| --- | --- |
| 发布整站模板 ID | ${q}${entry.template}${q} |
| 原始导出相对路径 | ${q}${entry.source_relative}${q} |
| 项目原始归档 | ${q}CargoVerse-Assets/structures/tradepoints/${entry.file}${q} |
| 当前尺寸（X×Y×Z） | ${entry.size.join('×')} |
| 数据版本 | ${entry.data_version} |
| 模板核对日期 | ${date} |
| 服务 | ${economy.table.sales.length ? '出售与收购' : '仅收购'}；无货柜制造、生成点和品牌注册服务 |

导出原件完整归档；运行时副本只清除实例绑定字段，不改方块、朝向、定位点偏移或范围。原设计的 32×32 目标与 48×48 边长预算不代替本次实测尺寸。

## 功能设备实录

坐标为未旋转模板局部坐标，全部设备随世界结构绑定同一个经济实例。

| 控制器 | 局部坐标 | 朝向 |
| --- | --- | --- |
${controllers}

| 定位点 | 方块坐标 | 偏移 | 范围尺寸 | 范围（含最小、不含最大） |
| --- | --- | --- | --- | --- |
${locators}

本次实物为同一整站内的相邻收发作业位，装载与卸载范围各自独立，不能按旧方案假定同一位置自动覆盖两种业务。营业主地坪位于局部 Y=2，人员脚面 Y=3；货柜作业面位于 Y=6，装卸检测从 Y=7 起。

## 实物与原设计差异

${entry.review_notes.map(n => '- ' + n).join('\n')}

设备多方块组成、控制器 NBT、点位范围和唯一信息柜已通过静态核对。自然地形效果、不同旋转、操作净空与实际货柜搬入仍需实机验收；不把范围尺寸当作所有 S/M 货柜均能使用的保证。

[外观与原设计意图](<01_外观与装饰参考.md>) · [站点总览](<../00_总体说明.md>) · [生成规则](<../生成规则/00_生成规则.md>)
`;
  write(overviewFile, overview + buildingReference);
  for (const [type, file, title] of [['loading', '03_装载区域结构.md', '装载'], ['unloading', '04_卸载区域结构.md', '卸载']]) {
    const locator = entry.locators.find(l => l.block === `cargoverse:container_${type}_point`);
    const rules = type === 'loading' ? economy.table.sales : economy.table.acquisitions;
    const oldFile = path.join(dir, '结构设计', file);
    const old = fs.existsSync(oldFile) ? fs.readFileSync(oldFile, 'utf8') : '';
    const intro = old.match(/## (?:业务方向|作用与货物)\s*([\s\S]*?)(?=\n## )/)?.[1]?.trim()
      || '本站没有出售目录。模板保留装载设备，但没有可装载商品，不因此增加供货或库存。';
    write(oldFile, `# ${site.name} · ${title}区域结构\n\n${status}\n\n## 业务方向\n\n${intro}\n\n`
      + `## 当前实物\n\n定位点 ${q}${locator.block}${q} 位于 ${vector(locator.position)}，偏移 ${vector(locator.offset)}，`
      + `检测尺寸 ${locator.width.join('×')}，范围 ${vector(locator.range.min)} 至 ${vector(locator.range.max)}（最大边界不包含）。\n\n`
      + '两处作业位同属一个整站 NBT，分别安装装卸机与仓库信息柜；无需再次叠加平台模板。两类检测区域在实物中不重合，操作时将货柜放入对应方向的完整范围。\n\n'
      + `本方向共有 ${rules.length} 项货物规则，详见[资源表](<../../../../06_资源表/${site.definition.substring(11)}.md>)。`
      + (type === 'loading' ? '出售按各条目的有限库存和日补营业。' : '按资源表逐货物的每日限额收购；额度由本站实例的所有玩家共享，贸易日切换后恢复，不设置收购库存或满仓停收。')
      + '\n\n检测高度为 8 格，货柜须整体进入范围；部分 M 型超高货柜不适用当前点位。以实际柜型测试通行、放入、识别与交易，不能只凭平台外观判定兼容。\n\n'
      + '[结构总览与预览](<00_结构总览.md>) · [站点总览](<../00_总体说明.md>)\n');
  }
  const oldGeneration = fs.readFileSync(path.join(dir, '生成规则/00_生成规则.md'), 'utf8');
  const scene = oldGeneration.match(/## 环境与形态\s*([^\n]+)/)?.[1] || '原版主世界的地面小站。';
  write(path.join(dir, '生成规则/00_生成规则.md'), `# ${site.name} · 生成规则

${status}

## 环境与形态

${scene}

## 当前发布参数

| 项目 | 当前值 |
| --- | --- |
| 目标区域／形态 | 原版主世界／地面小站 |
| structure_set | ${q}cargoverse:trade_points/ground_stations${q} |
| 集内权重／首抽占比 | ${site.weight} / 按当前已发布成员总权重归一化 |
| 群系标签 | ${q}#cargoverse:trade_sites/${site.biome}${q} |
| 候选群系 | ${biomes.join('、')} |
| 起始高度 | constant absolute=1 |
| 地表投影 | WORLD_SURFACE_WG |
| terrain_adaptation | none |
| 模板投影 | rigid |
| size | 1；单文件整站，无子拼图 |
| 最大生成半径 | ${Math.max(32, Math.ceil(Math.max(entry.size[0], entry.size[2]) / 2) + 8)}；无需额外地形适配边界 |
| 世界结构 ID | ${q}cargoverse:trade_point/${site.definition.substring(11)}${q} |
| 起始模板池 | ${q}cargoverse:trade_point/${site.definition.substring(11)}/start${q} |
| 整站模板 | ${q}${entry.template}${q} |
| 经济绑定／资源表 | ${q}${site.definition}${q}；唯一候选，权重 1 |

## 地面标高与验证边界

模板营业主地坪为局部 Y=2、人员脚面 Y=3，作业平台为 Y=6。单模板 groundLevelDelta=1；投影采样值记为 H，start_height=1 后模板底层为 H，主地坪表面到达 H+3，装卸平台表面为 H+7。高低平台差来自实物，不能把装卸面也强压到同一地表高度。

当前关闭地形适配（none），并将起始高度较原配置抬高 3 格。结构保留地表高度投影；不进行额外地形融合，也没有全占地平坦度筛选。群系标签不保证平缓、河岸朝向、避开水体或避开其他建筑，尤其要检查河岸、高差及基础悬空。

全部地面小站共用一组 random_spread 候选布点，spacing=${SETS.ground_stations.spacing}、separation=${SETS.ground_stations.separation}、frequency=${SETS.ground_stations.frequency}、salt=${SETS.ground_stations.salt}。单格至多生成一个小站，G06 使用较低权重；不每站另叠一套网格。参数为本次接入基线，后续密度与群系统一调整，天空站原参数保持独立。

## 指令与实机验收

${q.repeat(3)}mcfunction
/place structure cargoverse:trade_point/${site.definition.substring(11)} ~ ~ ~
/locate structure cargoverse:trade_point/${site.definition.substring(11)}
${q.repeat(3)}

指令可用于模板和经济绑定检查；自然生成只作用于新区块，地形融合须在新原版区块中验证。/place structure 不会重新融合已生成地形，/place template 不建立经济实例。逐站测试不同朝向、信息柜、装卸机与实际货柜；没有制造或注册模块的设备不提供对应服务。

[结构实录](<../结构设计/00_结构总览.md>) · [公共生成规则](<../../../结构生成规则与概率.md>) · [站点总览](<../00_总体说明.md>)
`);
}
manifest.last_recheck = date;
manifest.equipment_audit = {date, sites: manifest.structures.length, passed_sites: manifest.structures.length,
  remaining_sites: [], controllers_checked: manifest.structures.reduce((n, s) => n + s.controllers.length, 0), incomplete_multiblock_devices: 0};
manifest.pending_ground_stations = STATIONS.filter(s => !manifest.structures.some(p => p.code === s.code)).map(s => ({code: s.code, name: s.name, reason: '等待维护者重新导出完整且唯一的信息柜锚点'}));
write(manifestFile, JSON.stringify(manifest, null, 2) + '\n');
console.log(JSON.stringify({imported: pending.map(p => p.site.code), pending: manifest.pending_ground_stations,
  notes: pending.map(p => ({code: p.site.code, notes: p.entry.review_notes}))}));
