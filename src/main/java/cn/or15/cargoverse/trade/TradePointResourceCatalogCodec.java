package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Current, deliberately non-migrating NBT format for concrete resource catalogues. */
final class TradePointResourceCatalogCodec {
    private TradePointResourceCatalogCodec() {}

    static CompoundTag encode(TradePointResourceCatalog catalog) {
        CompoundTag tag = new CompoundTag();
        ListTag sales = new ListTag();
        catalog.sales().forEach(entry -> {
            CompoundTag row = base(entry.ruleId(), entry.cargoGood(), entry.createInventory(), entry.initialAmount(), entry.capacityPerGood());
            row.putDouble("DailyRestock", entry.dailyRestockPerGood());
            sales.add(row);
        });
        ListTag acquisitions = new ListTag();
        catalog.acquisitions().forEach(entry -> {
            CompoundTag row = base(entry.ruleId(), entry.cargoGood(), entry.createInventory(), entry.initialAmount(), entry.capacityPerGood());
            row.putDouble("DailyConsumption", entry.dailyConsumptionPerGood());
            row.putBoolean("AcceptWhenFull", entry.acceptWhenFull());
            acquisitions.add(row);
        });
        tag.put("Sales", sales);
        tag.put("Acquisitions", acquisitions);
        return tag;
    }

    static TradePointResourceCatalog decode(CompoundTag tag) {
        TradePointStateCodec.requireList(tag, "Sales");
        TradePointStateCodec.requireList(tag, "Acquisitions");
        List<TradePointResourceCatalog.SaleEntry> sales = new ArrayList<>();
        for (Tag value : tag.getList("Sales", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)value;
            Base base = decodeBase(row);
            sales.add(new TradePointResourceCatalog.SaleEntry(base.ruleId, base.cargoGood, base.tracked,
                base.initialAmount, base.capacity, requiredDouble(row, "DailyRestock")));
        }
        List<TradePointResourceCatalog.AcquisitionEntry> acquisitions = new ArrayList<>();
        for (Tag value : tag.getList("Acquisitions", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)value;
            Base base = decodeBase(row);
            if (!row.contains("AcceptWhenFull", Tag.TAG_BYTE)) throw new IllegalArgumentException("Missing AcceptWhenFull");
            acquisitions.add(new TradePointResourceCatalog.AcquisitionEntry(base.ruleId, base.cargoGood, base.tracked,
                base.initialAmount, base.capacity, requiredDouble(row, "DailyConsumption"), row.getBoolean("AcceptWhenFull")));
        }
        return new TradePointResourceCatalog(sales, acquisitions);
    }

    private static CompoundTag base(String ruleId, ResourceLocation cargoGood, boolean tracked, double initial, double capacity) {
        CompoundTag row = new CompoundTag();
        row.putString("RuleId", ruleId);
        row.putString("CargoGood", cargoGood.toString());
        row.putBoolean("CreateInventory", tracked);
        row.putDouble("InitialAmount", initial);
        row.putDouble("Capacity", capacity);
        return row;
    }
    private static Base decodeBase(CompoundTag row) {
        String rule = row.getString("RuleId");
        ResourceLocation good = ResourceLocation.tryParse(row.getString("CargoGood"));
        if (!rule.matches("[a-z0-9_.-]+") || good == null || !row.contains("CreateInventory", Tag.TAG_BYTE))
            throw new IllegalArgumentException("Invalid resource catalog entry");
        return new Base(rule, good, row.getBoolean("CreateInventory"), requiredDouble(row, "InitialAmount"), requiredDouble(row, "Capacity"));
    }
    private static double requiredDouble(CompoundTag row, String name) {
        if (!row.contains(name, Tag.TAG_DOUBLE)) throw new IllegalArgumentException("Missing " + name);
        double value = row.getDouble(name);
        if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid " + name);
        return value;
    }
    private record Base(String ruleId, ResourceLocation cargoGood, boolean tracked, double initialAmount, double capacity) {}
}
