// Read-only NBT inspection for exported trade-point templates.
const fs = require('node:fs');
const zlib = require('node:zlib');
const path = require('node:path');
const assert = require('node:assert/strict');

function decode(compressed) {
  const b = zlib.gunzipSync(compressed); let o = 0;
  const byte = () => b.readUInt8(o++);
  const int = () => { const v = b.readInt32BE(o); o += 4; return v; };
  const str = () => { const n = b.readUInt16BE(o); o += 2; const v = b.toString('utf8', o, o + n); o += n; return v; };
  function tag(t) {
    if (t === 1) { const v = b.readInt8(o); o++; return v; }
    if (t === 2) { const v = b.readInt16BE(o); o += 2; return v; }
    if (t === 3) return int();
    if (t === 4) { const v = b.readBigInt64BE(o).toString(); o += 8; return v; }
    if (t === 5) { const v = b.readFloatBE(o); o += 4; return v; }
    if (t === 6) { const v = b.readDoubleBE(o); o += 8; return v; }
    if (t === 8) return str();
    if (t === 9) { const c = byte(), n = int(); assert(n >= 0 && n <= b.length); return Array.from({length: n}, () => tag(c)); }
    if (t === 10) { const out = {}; for (let c = byte(); c !== 0; c = byte()) { const k = str(); out[k] = tag(c); } return out; }
    if ([7, 11, 12].includes(t)) { const n = int(); assert(n >= 0 && n <= b.length); return Array.from({length: n}, () => tag(t === 7 ? 1 : t === 11 ? 3 : 4)); }
    throw Error('Unsupported NBT tag ' + t);
  }
  assert.equal(byte(), 10); str(); const result = tag(10); assert.equal(o, b.length); return result;
}

const CLASSES = {
  trade_point_information_cabinet: 'TradePointInformationCabinetBlock',
  warehouse_information_cabinet: 'WarehouseInformationCabinetBlock',
  warehouse_input_information_cabinet: 'WarehouseInformationCabinetBlock',
  warehouse_output_information_cabinet: 'WarehouseInformationCabinetBlock',
  cargo_manufacturing_platform: 'CargoManufacturingPlatformBlock',
  container_loader: 'ContainerLoaderBlock', cargo_unloader: 'CargoUnloaderBlock',
  license_registration_terminal_placeholder: 'LicenseRegistrationTerminalPlaceholderBlock',
  item_vending_machine: 'ItemVendingMachineBlock',
};
function audit(root, project, date = new Date().toISOString().slice(0, 10), services = {}) {
  const palette = root.palette; assert(palette, 'Expected a single palette');
  const rows = root.blocks.map(b => ({...b, state: palette[b.state]}));
  const positions = new Map(rows.map(b => [b.pos.join(','), b]));
  assert.equal(positions.size, rows.length, 'Duplicate block positions');
  const controllers = [], locators = [], issues = [], checked = new Set();
  const facing = {north: [0, -1], east: [1, 0], south: [0, 1], west: [-1, 0]};
  for (const b of rows) {
    assert(b.pos.every((v, i) => v >= 0 && v < root.size[i]), 'Block outside template');
    const name = b.state.Name, props = b.state.Properties || {};
    if (!name.startsWith('cargoverse:')) continue;
    if (props.part === 'controller') {
      controllers.push({block: name, position: b.pos, facing: props.facing});
      if (!b.nbt?.id?.startsWith('cargoverse:')) issues.push('Missing controller NBT at ' + b.pos);
      const cls = CLASSES[name.substring(11)];
      if (!cls) { issues.push('Unknown multiblock: ' + name); continue; }
      const source = fs.readFileSync(path.join(project, 'src/main/java/cn/or15/cargoverse/block', cls + '.java'), 'utf8');
      const parts = [...source.substring(source.indexOf('public enum Part')).matchAll(/\w+\("([a-z_]+)",\s*(-?\d+),\s*(-?\d+)(?:,\s*(-?\d+))?\)/g)];
      assert(parts.length > 0, 'No part layout: ' + cls);
      const [fx, fz] = facing[props.facing], [rx, rz] = [-fz, fx];
      const depthSign = source.substring(source.indexOf('public enum Part')).includes('facing.getOpposite()') ? -1 : 1;
      for (const [, part, x, y, depth = '0'] of parts) {
        const p = [b.pos[0] + rx * +x + fx * +depth * depthSign, b.pos[1] + +y, b.pos[2] + rz * +x + fz * +depth * depthSign];
        const found = positions.get(p.join(','));
        if (found?.state.Name !== name || found.state.Properties?.part !== part || found.state.Properties?.facing !== props.facing) issues.push(name + ' missing ' + part + ' at ' + p);
        else checked.add(p.join(','));
      }
    }
    if (/^cargoverse:container_(spawn|loading|unloading)_point$/.test(name)) {
      assert.equal(b.nbt?.id, 'cargoverse:cargo_locator');
      const offset = ['X', 'Y', 'Z'].map(a => b.nbt['Offset' + a]);
      const width = ['X', 'Y', 'Z'].map(a => b.nbt['Width' + a]);
      assert(offset.every(v => Number.isInteger(v) && Math.abs(v) <= 64));
      assert(width.every(v => Number.isInteger(v) && v >= 1 && v <= 32));
      const min = b.pos.map((v, i) => v + offset[i] - (i === 1 ? 0 : Math.floor(width[i] / 2)));
      locators.push({block: name, position: b.pos, offset, width, range: {min, max: min.map((v, i) => v + width[i])}});
    }
  }
  for (const b of rows) if (b.state.Name.startsWith('cargoverse:') && b.state.Properties?.part && !checked.has(b.pos.join(','))) issues.push('Orphan part at ' + b.pos);
  const required = {trade_point_information_cabinet: true,
    cargo_manufacturing_platform: services.manufacturing !== false,
    container_loader: services.sales !== false, cargo_unloader: services.acquisitions !== false};
  for (const [type, needed] of Object.entries(required)) {
    const count = controllers.filter(c => c.block === 'cargoverse:' + type).length;
    if ((needed && count !== 1) || (!needed && count > 1)) issues.push('Expected ' + (needed ? 'one ' : 'at most one ') + type);
  }
  for (const [type, needed] of Object.entries({spawn: services.manufacturing !== false,
      loading: services.sales !== false, unloading: services.acquisitions !== false})) {
    const count = locators.filter(c => c.block === 'cargoverse:container_' + type + '_point').length;
    if ((needed && count !== 1) || (!needed && count > 1)) issues.push('Expected ' + (needed ? 'one ' : 'at most one ') + type + ' locator');
  }
  if (services.manufacturing === false && (controllers.some(c => c.block === 'cargoverse:cargo_manufacturing_platform')
      || locators.some(c => c.block === 'cargoverse:container_spawn_point'))) issues.push('Ground station has manufacturing equipment without a service');
  return {controllers, locators, has_jigsaws: rows.some(b => b.state.Name === 'minecraft:jigsaw'), equipment_audit: {date, pass: issues.length === 0, multiblock_controllers: controllers.length, all_multiblock_parts_complete: issues.length === 0, all_controller_block_entities_present: !issues.some(i => i.startsWith('Missing controller')), orphan_parts: issues.filter(i => i.startsWith('Orphan')).length, issues}};
}
module.exports = {decode, audit};
