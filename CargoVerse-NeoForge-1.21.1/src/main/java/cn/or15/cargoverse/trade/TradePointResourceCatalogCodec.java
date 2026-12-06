package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Current exact-item station quote snapshot, including local prices and acquisition experience. */
final class TradePointResourceCatalogCodec {
    private TradePointResourceCatalogCodec() {}

    static CompoundTag encode(TradePointResourceCatalog catalog) {
        CompoundTag tag = new CompoundTag();
        ListTag sales = new ListTag();
        catalog.sales().forEach(entry -> {
            CompoundTag row = base(entry.ruleId(), entry.cargoGood(), entry.createInventory(), entry.initialAmount(), entry.capacityPerGood());
            row.putDouble("DailyRestock", entry.dailyRestockPerGood());
            row.putDouble("PriceMultiplier", entry.priceMultiplier());
            row.putInt("UnitPrice", entry.unitPrice());
            row.putInt("MinProsperityLevel", entry.minProsperityLevel());
            sales.add(row);
        });
        ListTag acquisitions = new ListTag();
        catalog.acquisitions().forEach(entry -> {
            CompoundTag row = new CompoundTag();
            row.putString("RuleId", entry.ruleId());
            row.putString("ItemCargoKey", entry.cargoGood().toString());
            row.putBoolean("DailyLimitEnabled", entry.dailyLimitEnabled());
            row.putInt("DailyLimitPerGood", entry.dailyLimitPerGood());
            row.putDouble("PriceMultiplier", entry.priceMultiplier());
            row.putInt("UnitPrice", entry.unitPrice());
            row.putInt("MinProsperityLevel", entry.minProsperityLevel());
            row.putInt("LicenseExperiencePerItem", entry.licenseExperiencePerItem());
            row.putInt("ProsperityExperiencePerItem", entry.prosperityExperiencePerItem());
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
                base.initialAmount, base.capacity, requiredDouble(row, "DailyRestock"),
                priceMultiplier(row), requiredInt(row, "UnitPrice"), row.getInt("MinProsperityLevel")));
        }
        List<TradePointResourceCatalog.AcquisitionEntry> acquisitions = new ArrayList<>();
        for (Tag value : tag.getList("Acquisitions", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag)value;
            // Acquisition quotas are separate from sale inventory.
            boolean limited = row.contains("DailyLimitEnabled", Tag.TAG_BYTE)
                && row.getBoolean("DailyLimitEnabled");
            int dailyLimit = limited ? row.getInt("DailyLimitPerGood") : 0;
            acquisitions.add(new TradePointResourceCatalog.AcquisitionEntry(
                row.getString("RuleId"),
                ResourceLocation.parse(row.getString("ItemCargoKey")), limited,
                dailyLimit, priceMultiplier(row), requiredInt(row, "UnitPrice"),
                requiredInt(row, "LicenseExperiencePerItem"), row.getInt("ProsperityExperiencePerItem"), row.getInt("MinProsperityLevel")));
        }
        return new TradePointResourceCatalog(sales, acquisitions);
    }

    private static CompoundTag base(String ruleId, ResourceLocation cargoGood, boolean tracked, double initial, double capacity) {
        CompoundTag row = new CompoundTag();
        row.putString("RuleId", ruleId);
        row.putString("ItemCargoKey", cargoGood.toString());
        row.putBoolean("CreateInventory", tracked);
        row.putDouble("InitialAmount", initial);
        row.putDouble("Capacity", capacity);
        return row;
    }
    private static Base decodeBase(CompoundTag row) {
        String rule = row.getString("RuleId");
        ResourceLocation good = ResourceLocation.tryParse(row.getString("ItemCargoKey"));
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
    private static int requiredInt(CompoundTag row, String name) {
        if (!row.contains(name, Tag.TAG_INT) || row.getInt(name) < 0)
            throw new IllegalArgumentException("Invalid/missing " + name);
        return row.getInt(name);
    }
    private static double priceMultiplier(CompoundTag row) {
        if (!row.contains("PriceMultiplier")) return 1.0D;
        double value = requiredDouble(row, "PriceMultiplier");
        if (value > ResourceTableDefinition.MAX_PRICE_MULTIPLIER) {
            throw new IllegalArgumentException("Invalid PriceMultiplier");
        }
        return value;
    }
    private record Base(String ruleId, ResourceLocation cargoGood, boolean tracked, double initialAmount, double capacity) {}
}
