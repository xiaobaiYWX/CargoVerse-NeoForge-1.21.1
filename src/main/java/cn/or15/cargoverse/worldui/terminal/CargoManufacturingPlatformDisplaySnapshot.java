package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.List;

/** Client-synchronised values shown by the large cargo manufacturing platform. */
public record CargoManufacturingPlatformDisplaySnapshot(
    int recipeIndex, int recipeCount, String displayName, String description,
    List<String> compatibleCargoClasses, int capacity, double maxDurability, double emptyMass,
    int dispatchPoints, int price, String currencyName,
    int stockPage, int stockPageCount, List<StockRow> stockRows,
    List<String> specialDesigns, CargoStructurePreviewSnapshot preview
) {
    public static final CargoManufacturingPlatformDisplaySnapshot EMPTY =
        new CargoManufacturingPlatformDisplaySnapshot(0, 0, "", "", List.of(),
            0, 0.0D, 0.0D, 0, 0, "", 0, 0, List.of(), List.of(),
            CargoStructurePreviewSnapshot.EMPTY);

    public CargoManufacturingPlatformDisplaySnapshot {
        recipeIndex = Math.max(0, recipeIndex);
        recipeCount = Math.max(0, recipeCount);
        displayName = safe(displayName);
        description = safe(description);
        compatibleCargoClasses = (compatibleCargoClasses == null ? List.<String>of()
            : compatibleCargoClasses)
            .stream().map(CargoManufacturingPlatformDisplaySnapshot::safe)
            .filter(value -> !value.isBlank()).distinct().sorted().toList();
        capacity = Math.max(0, capacity);
        maxDurability = finite(maxDurability);
        emptyMass = finite(emptyMass);
        dispatchPoints = Math.max(0, dispatchPoints);
        price = Math.max(0, price);
        currencyName = safe(currencyName);
        stockPage = Math.max(0, stockPage);
        stockPageCount = Math.max(0, stockPageCount);
        stockRows = List.copyOf(stockRows == null ? List.of() : stockRows);
        specialDesigns = (specialDesigns == null ? List.<String>of() : specialDesigns)
            .stream().map(CargoManufacturingPlatformDisplaySnapshot::safe)
            .filter(value -> !value.isBlank()).limit(5).toList();
        preview = preview == null ? CargoStructurePreviewSnapshot.EMPTY : preview;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("RecipeIndex", recipeIndex);
        tag.putInt("RecipeCount", recipeCount);
        tag.putString("DisplayName", displayName);
        tag.putString("Description", description);
        ListTag cargoTypes = new ListTag();
        compatibleCargoClasses.forEach(id -> {
            CompoundTag row = new CompoundTag();
            row.putString("Id", id);
            cargoTypes.add(row);
        });
        tag.put("CompatibleCargoClasses", cargoTypes);
        tag.putInt("Capacity", capacity);
        tag.putDouble("MaxDurability", maxDurability);
        tag.putDouble("EmptyMass", emptyMass);
        tag.putInt("DispatchPoints", dispatchPoints);
        tag.putInt("Price", price);
        tag.putString("CurrencyName", currencyName);
        tag.putInt("StockPage", stockPage);
        tag.putInt("StockPageCount", stockPageCount);
        ListTag rows = new ListTag();
        stockRows.forEach(row -> rows.add(row.write()));
        tag.put("StockRows", rows);
        ListTag designs = new ListTag();
        specialDesigns.forEach(id -> {
            CompoundTag row = new CompoundTag();
            row.putString("Id", id);
            designs.add(row);
        });
        tag.put("SpecialDesigns", designs);
        tag.put("Preview", preview.saveToTag());
        return tag;
    }

    public static CargoManufacturingPlatformDisplaySnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        ListTag rowTags = tag.getList("StockRows", Tag.TAG_COMPOUND);
        java.util.ArrayList<StockRow> rows = new java.util.ArrayList<>();
        for (int i = 0; i < Math.min(3, rowTags.size()); i++) {
            rows.add(StockRow.read(rowTags.getCompound(i)));
        }
        ListTag designTags = tag.getList("SpecialDesigns", Tag.TAG_COMPOUND);
        java.util.ArrayList<String> designs = new java.util.ArrayList<>();
        for (int i = 0; i < Math.min(5, designTags.size()); i++) {
            designs.add(designTags.getCompound(i).getString("Id"));
        }
        ListTag cargoTags = tag.getList("CompatibleCargoClasses", Tag.TAG_COMPOUND);
        java.util.ArrayList<String> compatibleCargoClasses = new java.util.ArrayList<>();
        for (int i = 0; i < cargoTags.size(); i++) {
            compatibleCargoClasses.add(cargoTags.getCompound(i).getString("Id"));
        }
        return new CargoManufacturingPlatformDisplaySnapshot(
            tag.getInt("RecipeIndex"), tag.getInt("RecipeCount"),
            tag.getString("DisplayName"), tag.getString("Description"),
            compatibleCargoClasses, tag.getInt("Capacity"),
            tag.getDouble("MaxDurability"), tag.getDouble("EmptyMass"),
            tag.getInt("DispatchPoints"), tag.getInt("Price"),
            tag.getString("CurrencyName"), tag.getInt("StockPage"),
            tag.getInt("StockPageCount"), rows, designs,
            tag.contains("Preview", Tag.TAG_COMPOUND)
                ? CargoStructurePreviewSnapshot.readFromTag(tag.getCompound("Preview"))
                : CargoStructurePreviewSnapshot.EMPTY);
    }

    public record StockRow(String label, String cargoGood, double amount,
                           boolean available) {
        public StockRow {
            label = safe(label);
            cargoGood = safe(cargoGood);
            amount = finite(amount);
        }

        CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Label", label);
            tag.putString("CargoGood", cargoGood);
            tag.putDouble("Amount", amount);
            tag.putBoolean("Available", available);
            return tag;
        }

        static StockRow read(CompoundTag tag) {
            return new StockRow(tag.getString("Label"), tag.getString("CargoGood"),
                tag.getDouble("Amount"), tag.getBoolean("Available"));
        }
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
