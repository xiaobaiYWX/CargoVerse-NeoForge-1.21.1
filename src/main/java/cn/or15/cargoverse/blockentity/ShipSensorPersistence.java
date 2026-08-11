package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

final class ShipSensorPersistence {
    private ShipSensorPersistence() {
    }

    static void write(CompoundTag tag, AbstractShipSensorBlockEntity sensor) {
        tag.putString("SensorId", sensor.sensorId);
        tag.putString("TradePointId", sensor.tradePointId);
        sensor.syncTradePointDefinitionCache();
        tag.putString("CachedTradePointDefinitionId", sensor.cachedTradePointDefinitionId);
        tag.putInt("ScanWidthX", sensor.scanWidthX);
        tag.putInt("ScanWidthY", sensor.scanWidthY);
        tag.putInt("ScanWidthZ", sensor.scanWidthZ);
        tag.putInt("ScanOffsetX", sensor.scanOffsetX);
        tag.putInt("ScanOffsetY", sensor.scanOffsetY);
        tag.putInt("ScanOffsetZ", sensor.scanOffsetZ);
        tag.putLong("LastScanGameTime", sensor.lastScanGameTime);
        tag.putLong("PrimaryShipId", sensor.primaryShipId);
        tag.putInt("ShipCount", sensor.shipCount);
        tag.put("PrimaryData", sensor.primaryData.copy());
        ListTag list = new ListTag();
        for (CompoundTag candidate : sensor.candidates) list.add(candidate.copy());
        tag.put("Candidates", list);
    }

    static void read(CompoundTag tag, AbstractShipSensorBlockEntity sensor) {
        sensor.sensorId = tag.getString("SensorId");
        sensor.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        sensor.cachedTradePointDefinitionId = normalize(tag.getString("CachedTradePointDefinitionId"), 256);
        sensor.scanWidthX = AbstractShipSensorBlockEntity.clampScanWidth(
            tag.contains("ScanWidthX", Tag.TAG_INT) ? tag.getInt("ScanWidthX") : sensor.defaultScanWidth());
        sensor.scanWidthY = AbstractShipSensorBlockEntity.clampScanWidth(
            tag.contains("ScanWidthY", Tag.TAG_INT) ? tag.getInt("ScanWidthY") : sensor.defaultScanWidth());
        sensor.scanWidthZ = AbstractShipSensorBlockEntity.clampScanWidth(
            tag.contains("ScanWidthZ", Tag.TAG_INT) ? tag.getInt("ScanWidthZ") : sensor.defaultScanHeight());
        sensor.scanOffsetX = AbstractShipSensorBlockEntity.clampOffset(
            tag.contains("ScanOffsetX", Tag.TAG_INT) ? tag.getInt("ScanOffsetX") : 0);
        sensor.scanOffsetY = AbstractShipSensorBlockEntity.clampOffset(
            tag.contains("ScanOffsetY", Tag.TAG_INT) ? tag.getInt("ScanOffsetY") : 0);
        sensor.scanOffsetZ = AbstractShipSensorBlockEntity.clampOffset(
            tag.contains("ScanOffsetZ", Tag.TAG_INT) ? tag.getInt("ScanOffsetZ") : 0);
        sensor.lastScanGameTime = tag.getLong("LastScanGameTime");
        sensor.primaryShipId = tag.getLong("PrimaryShipId");
        sensor.shipCount = tag.getInt("ShipCount");
        sensor.primaryData = tag.contains("PrimaryData", Tag.TAG_COMPOUND)
            ? tag.getCompound("PrimaryData").copy() : new CompoundTag();
        sensor.candidates.clear();
        for (Tag entry : tag.getList("Candidates", Tag.TAG_COMPOUND)) {
            if (entry instanceof CompoundTag candidate) sensor.candidates.add(candidate.copy());
        }
    }

    private static String normalize(String value, int maxLength) {
        String safe = value == null ? "" : value.trim();
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }
}
