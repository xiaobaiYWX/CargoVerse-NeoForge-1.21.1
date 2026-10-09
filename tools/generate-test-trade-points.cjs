// Command-only A/B fixtures. Rebuild after adding goods or container recipes.
// Usage: node tools/generate-test-trade-points.cjs [--check]
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {decode, audit} = require('./structure-templates/trade-point-nbt.cjs');
const project = path.resolve(__dirname, '..');
const workspace = path.dirname(project);
const data = path.join(project, 'src/main/resources/data/cargoverse');
const docs = path.join(workspace, 'CargoVerse-Docs/docs/10数据包定义与模板');
const read = file => JSON.parse(fs.readFileSync(file, 'utf8'));
const walk = dir => fs.readdirSync(dir, {withFileTypes: true}).flatMap(e =>
  e.isDirectory() ? walk(path.join(dir, e.name)) : [path.join(dir, e.name)]);
const pending = new Map();
const json = (relative, value) => pending.set(path.join(data, relative), JSON.stringify(value, null, 2) + '\n');
const document = (relative, text) => pending.set(path.join(docs, relative), text.trim() + '\n');
const moduleOf = definition => ({min_prosperity_level: 0, definitions_pool: [{weight: 1, definition}]});
const catalogue = 'market/test_station/all_containers';
const manufacturingDirectory = 'trade_points/trade_points_subfunctions/cargo_manufacturing_platform_definitions';
const recipes = new Map();
for (const file of walk(path.join(data, manufacturingDirectory)).filter(f => f.includes('sky_station') && f.endsWith('.json')).sort()) {
  for (const recipe of read(file).recipes) {
    const previous = recipes.get(recipe.cargo_container_definition);
    if (previous) assert.deepEqual(previous, recipe, 'Conflicting formal recipe: ' + recipe.cargo_container_definition);
    recipes.set(recipe.cargo_container_definition, recipe);
  }
}
const containers = walk(path.join(data, 'cargo_containers')).filter(f => f.endsWith('.json'))
  .map(f => 'cargoverse:' + path.relative(path.join(data, 'cargo_containers'), f).replaceAll('\\', '/').slice(0, -5)).sort();
assert.deepEqual([...recipes.keys()].sort(), containers, 'Every container needs a formal recipe');
const orderedRecipes = containers.map(id => recipes.get(id));
json(manufacturingDirectory + '/' + catalogue + '.json', {
  schema_version: 2, display_name: '测试全型号货柜制造目录', recipes: orderedRecipes,
});

const goodsRoot = path.join(data, 'cargo_goods');
const goods = walk(goodsRoot).filter(f => f.endsWith('.json')).map(f => ({
  id: path.relative(goodsRoot, f).replaceAll('\\', '/').slice(0, -5), ...read(f),
})).filter(g => !g.id.startsWith('none/')).sort((a, b) => a.id.localeCompare(b.id, 'en'));
const classes = new Map();
for (const good of goods) {
  const cls = good.id.split('/')[0];
  if (!classes.has(cls)) classes.set(cls, []);
  good.group = classes.get(cls).length % 2;
  classes.get(cls).push(good);
}
const template = 'cargoverse:trade_points/market/sky_station/civic_distributionw';
const nbt = decode(fs.readFileSync(path.join(data, 'structure', template.slice(11) + '.nbt')));
assert(audit(nbt, project, '2026-10-08').equipment_audit.pass, 'Shared template equipment must be complete');
const sourceDefinition = read(path.join(data, 'trade_points/trade_points_definitions/market/sky_station/civic_distribution.json'));
const sharedStructure = read(path.join(data, 'worldgen/structure/trade_point/market/sky_station/civic_distribution.json'));
const scalar = g => ({id: g.id.replace('/', '.'), selector: {match_mode: 'all', tags: [g.tags.find(t => t.startsWith('ingredient.'))]}});
const catalogueLink = '../../../../08_货柜制造台/market/test_station/all_containers.md';
for (const [group, letter] of ['A', 'B'].entries()) {
  const key = letter.toLowerCase(), id = 'market/test_station/' + key;
  const structure = 'cargoverse:trade_point/' + id, pool = structure + '/start';
  const sales = goods.filter(g => g.group === group), acquisitions = goods.filter(g => g.group !== group);
  const table = {schema_version: 1,
    sales: sales.map(g => ({...scalar(g), create_inventory: true, initial_amount: 10000,
      capacity_per_good: 20000, daily_restock_per_good: 10000, price_multiplier: 0.9})),
    acquisitions: acquisitions.map(g => ({...scalar(g), price_multiplier: 1.1})),
  };
  assert(table.sales.every(r => r.selector.tags[0]));
  const definition = structuredClone(sourceDefinition);
  definition.display_name = '测试贸易点 ' + letter;
  definition.node_role = 'test_exchange';
  definition.tech_level = Math.max(...goods.map(g => g.tech_level));
  definition.prosperity.initial_level = definition.prosperity.upgrade_experience.length;
  assert(definition.prosperity.initial_level >= Math.max(...orderedRecipes.map(r => r.min_prosperity_level)));
  definition.pricing.dynamic_price.enabled = false;
  definition.resource_table = 'cargoverse:' + id;
  definition.modules = {registration_point: moduleOf('cargoverse:spl_logistics'),
    cargo_manufacturing_platform: moduleOf('cargoverse:' + catalogue)};
  json('trade_points/trade_points_definitions/' + id + '.json', definition);
  json('trade_points/resource_tables/' + id + '.json', table);
  json('trade_point_structure_bindings/' + id + '.json', {schema_version: 1, structure,
    trade_point_definitions: [{weight: 1, definition: 'cargoverse:' + id}]});
  json('worldgen/template_pool/trade_point/' + id + '/start.json', {fallback: 'minecraft:empty',
    elements: [{weight: 1, element: {element_type: 'minecraft:single_pool_element', location: template,
      processors: 'minecraft:empty', projection: 'rigid'}}]});
  const worldgen = {...sharedStructure, biomes: '#minecraft:is_overworld', start_pool: pool, start_height: {absolute: 192}};
  delete worldgen.project_start_to_heightmap;
  json('worldgen/structure/trade_point/' + id + '.json', worldgen);

  const dir = '07_贸易点/market/测试贸易点' + letter;
  const other = letter === 'A' ? 'B' : 'A';
  const status = '> **已接入 · 仅限指令测试：** 不参与自然生成，不计入 40 个正式贸易点的经济与生成统计。使用新实例验证，旧测试点不会自动变成 A／B。';
  document(dir + '/00_总体说明.md', `# 测试贸易点 ${letter}

${status}

复用云港民生集配站的完整天空模板。${letter} 站出售 ${sales.length} 种商品、收购另 ${acquisitions.length} 种商品；与[${other} 站](<../测试贸易点${other}/00_总体说明.md>)的收售方向完全互补。两站合计覆盖 ${goods.length} 种正式货物，4 种 NONE 占位定义不参与交易。同一站不会同时买卖同一种货物。

每站均可制造全部 ${containers.length} 款货柜。测试身份沿用云港物流集团，并保留 SPL 注册服务；制造目录跨制造商覆盖，不代表正式站点的品牌经营范围。

| 入口 | 内容 |
| --- | --- |
| [结构设计](<结构设计/00_结构总览.md>) | 共用模板、设备、预览来源 |
| [定义设计](<定义设计/00_贸易点定义.md>) | 资源 ID、初始状态与服务 |
| [生成规则](<生成规则/00_生成规则.md>) | 生成指令与测试准备 |
| [资源表](<../../../06_资源表/${id}.md>) | 全部出售、收购商品及数量、报价 |
| [全型号制造目录](<../../../08_货柜制造台/${catalogue}.md>) | 共用配方与维护方法 |

[返回贸易点目录](<../../README.md>)`);
  document(dir + '/定义设计/00_贸易点定义.md', `# 测试贸易点 ${letter} · 定义

${status}

| 字段 | 当前值 |
| --- | --- |
| 经济定义／资源表 | \`cargoverse:${id}\` |
| manufacturer | \`cargoverse:spl\` |
| node_role | \`test_exchange\`；测试用途标记 |
| tech_level | ${definition.tech_level} |
| 初始繁荣 | ${definition.prosperity.initial_level}；满足全部制造配方的繁荣要求 |
| 贸易日 | ${definition.ticks_per_day} ticks |
| 动态价格 | 关闭，便于比较往返结果 |
| 注册模块 | \`cargoverse:spl_logistics\`，模块最低繁荣 0 |
| 制造模块 | \`cargoverse:${catalogue}\`，模块最低繁荣 0 |

商品按每个 CargoClass 内资源 ID 排序后交替分组，A 为偶数序号，B 为奇数序号；不按产业限制测试方向。对站出售目录等于本站收购目录。出售维持大额有限库存以便验证扣减与日补；收购不建库存、不设每日限额。

制造使用正式配方的实体材料、加工费与许可证门槛，保留正常服务端校验。全部 ${containers.length} 款目录采用同一份定义，不复制两份成本表。

[逐商品资源表](<../../../../06_资源表/${id}.md>) · [制造配方](<${catalogueLink}>) · [站点总览](<../00_总体说明.md>)`);
  document(dir + '/结构设计/00_结构总览.md', `# 测试贸易点 ${letter} · 结构

${status}

直接复用 \`${template}\`，尺寸 ${nbt.size.join('×')}（X×Y×Z）。A、B 的模板池指向同一份已发布 NBT，不修改建筑、装卸范围或生成点，也不复制 NBT。信息柜、制造台、注册终端、收发货信息柜与装卸机通过各自世界结构绑定到独立实例。

当前设备坐标、范围和预览统一见[云港民生集配站结构实录](<../../云港民生集配站/结构设计/00_结构总览.md>)。以贸易点信息柜显示的“测试贸易点 ${letter}”识别实例，外观保持原模板。制造生成点与已有注册服务共用，生成前清空平台；大型货柜的搬入、旋转与实际装卸仍需实机确认。

[生成指令](<../生成规则/00_生成规则.md>) · [站点总览](<../00_总体说明.md>)`);
  document(dir + '/生成规则/00_生成规则.md', `# 测试贸易点 ${letter} · 生成规则

${status}

| 项目 | 当前值 |
| --- | --- |
| 世界结构 | \`${structure}\` |
| 起始池 | \`${pool}\` |
| 模板 | \`${template}\` |
| 结构集 | 无；不得加入任何自然生成 structure_set |
| 起始高度 | absolute=192；固定高度，未投影到地表 |
| terrain_adaptation | none |
| size／投影 | 1／rigid |

在主世界、开启作弊或具有操作员权限时执行。建议两站横向相隔至少 256 格，避开已有建筑：

\`\`\`mcfunction
/place structure ${structure} ~ ~ ~
\`\`\`

使用世界结构指令完成经济绑定；直接加载 NBT 模板不会建立 A／B 的业务实例。起始高度由结构定义控制，指令的 Y 参数不用于改变固定高度；生成后飞到天空平台检查信息柜。

首次测试先在注册终端注册。需要查看全部许可证柜型时，注册后执行 \`/cargoverse license set XL\`；备齐配方材料和 VB 加工费。既有调度点、货柜类别、防护及生成净空规则仍有效。

从本站购买出售货物，运至 ${other} 站卸货；返程改装对站出售的另一组货物。验证库存扣减、资金结算与运输状态。测试跨日补货可执行 \`/cargoverse trade_point advance <实例UUID> 1\`，参数使用实例 UUID，不是经济定义资源 ID。重载资源后仍应创建新实例验证目录。

[站点总览](<../00_总体说明.md>)`);
  document('06_资源表/' + id + '.md', `# 测试贸易点 ${letter} · 资源表

仅供指令测试，不计入正式贸易网络。定义 ID：\`cargoverse:${id}\`。数量单位 t 是数量符号；每贸易日 ${definition.ticks_per_day} ticks。

## 出售 sales

${sales.length} 项；每项 create_inventory=true，初始 10000、容量 20000、日补 10000，price_multiplier=0.9。

| 货物 | 资源 ID | 匹配标签 |
| --- | --- | --- |
${sales.map(g => `| ${g.display_name} | \`cargoverse:${g.id}\` | \`${scalar(g).selector.tags[0]}\` |`).join('\n')}

## 收购 acquisitions

${acquisitions.length} 项；无库存、无每日限额，price_multiplier=1.1。每项 selector.match_mode=all，并仅匹配对应 ingredient 标签。

| 货物 | 资源 ID | 匹配标签 |
| --- | --- | --- |
${acquisitions.map(g => `| ${g.display_name} | \`cargoverse:${g.id}\` | \`${scalar(g).selector.tags[0]}\` |`).join('\n')}

[站点总览](<../../../07_贸易点/market/测试贸易点${letter}/00_总体说明.md>)`);
}
document('08_货柜制造台/' + catalogue + '.md', `# 测试全型号货柜制造目录

A、B 共用 \`cargoverse:${catalogue}\`，覆盖全部 ${containers.length} 个 cargo_containers 定义。逐型号的材料、加工费、许可证和繁荣门槛完整取自正式天空站配方，重复型号须完全一致才允许合并。测试点初始繁荣为满级，材料、资金、许可证、调度点与净空校验正常执行。

| 货柜定义 | 配方 ID | 许可证 | 最低繁荣 | 加工费（VB） |
| --- | --- | --- | --- | --- |
${orderedRecipes.map(r => `| \`${r.cargo_container_definition}\` | \`${r.id}\` | ${r.required_license_level} | ${r.min_prosperity_level} | ${r.currency_cost.amount} |`).join('\n')}

实体材料的唯一运行定义为 \`trade_points/trade_points_subfunctions/cargo_manufacturing_platform_definitions/${catalogue}.json\`，对应正式设计见[制造配方总表](<../../制造配方与投放总表.md>)。该目录只供测试，两站各显示完整 ${containers.length} 款，不计入正式站点的 93 条配方统计。

增加正式商品或货柜配方后，在模组工程运行 \`node tools/generate-test-trade-points.cjs\` 更新测试资源与本文档；\`--check\` 只检查是否同步。生成器不会修改正式站点、原始模板或自然结构集。

[测试 A](<../../../07_贸易点/market/测试贸易点A/00_总体说明.md>) · [测试 B](<../../../07_贸易点/market/测试贸易点B/00_总体说明.md>)`);
const check = process.argv.includes('--check');
assert(process.argv.slice(2).every(a => a === '--check'), 'Unknown argument');
const stale = [];
for (const [file, text] of pending) {
  if (fs.existsSync(file) && fs.readFileSync(file, 'utf8') === text) continue;
  stale.push(path.relative(workspace, file));
  if (!check) {fs.mkdirSync(path.dirname(file), {recursive: true}); fs.writeFileSync(file, text);}
}
if (check) assert.equal(stale.length, 0, 'Out-of-date test fixtures:\n' + stale.join('\n'));
console.log(JSON.stringify({goods: goods.length, salesPerStation: [0, 1].map(i => goods.filter(g => g.group === i).length),
  containers: containers.length, sharedTemplate: template, files: pending.size, changed: stale.length, check}));
