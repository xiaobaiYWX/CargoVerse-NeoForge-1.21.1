package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.List;

/** Client-synchronised values shown by the large cargo manufacturing platform. */
public record CargoManufacturingPlatformDisplaySnapshot(
        int recipeIndex,
        int recipeCount,
        String displayName,
        String description,
        List<String> compatibleCargoClasses,
        int capacity,
        double emptyMass,
        int dispatchPoints,
        int price,
        String currencyName,
        List<String> protectionLevels,
        CargoStructurePreviewSnapshot preview) {
    public static final CargoManufacturingPlatformDisplaySnapshot EMPTY =
            new CargoManufacturingPlatformDisplaySnapshot(
                    0,
                    0,
                    "",
                    "",
                    List.of(),
                    0,
                    0.0D,
                    0,
                    0,
                    "",
                    List.of(),
                    CargoStructurePreviewSnapshot.EMPTY);

    public CargoManufacturingPlatformDisplaySnapshot {
        recipeIndex = Math.max(0, recipeIndex);
        recipeCount = Math.max(0, recipeCount);
        displayName = safe(displayName);
        description = safe(description);
        compatibleCargoClasses =
                (compatibleCargoClasses == null ? List.<String>of() : compatibleCargoClasses)
                        .stream()
                                .map(CargoManufacturingPlatformDisplaySnapshot::safe)
                                .filter(value -> !value.isBlank())
                                .distinct()
                                .sorted()
                                .toList();
        capacity = Math.max(0, capacity);
        emptyMass = finite(emptyMass);
        dispatchPoints = Math.max(0, dispatchPoints);
        price = Math.max(0, price);
        currencyName = safe(currencyName);
        protectionLevels =
                (protectionLevels == null ? List.<String>of() : protectionLevels)
                        .stream()
                                .map(CargoManufacturingPlatformDisplaySnapshot::safe)
                                .filter(
                                        value ->
                                                cn.or15.cargoverse.cargo.transport.model
                                                                .TransportLabels.description(value)
                                                        != null)
                                .distinct()
                                .limit(7)
                                .toList();
        preview = preview == null ? CargoStructurePreviewSnapshot.EMPTY : preview;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("RecipeIndex", recipeIndex);
        tag.putInt("RecipeCount", recipeCount);
        tag.putString("DisplayName", displayName);
        tag.putString("Description", description);
        ListTag cargoTypes = new ListTag();
        compatibleCargoClasses.forEach(
                id -> {
                    CompoundTag row = new CompoundTag();
                    row.putString("Id", id);
                    cargoTypes.add(row);
                });
        tag.put("CompatibleCargoClasses", cargoTypes);
        tag.putInt("Capacity", capacity);
        tag.putDouble("EmptyMass", emptyMass);
        tag.putInt("DispatchPoints", dispatchPoints);
        tag.putInt("Price", price);
        tag.putString("CurrencyName", currencyName);
        ListTag designs = new ListTag();
        protectionLevels.forEach(
                id -> {
                    CompoundTag row = new CompoundTag();
                    row.putString("Id", id);
                    designs.add(row);
                });
        tag.put("ProtectionLevels", designs);
        tag.put("Preview", preview.saveToTag());
        return tag;
    }

    public static CargoManufacturingPlatformDisplaySnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        ListTag designTags = tag.getList("ProtectionLevels", Tag.TAG_COMPOUND);
        java.util.ArrayList<String> designs = new java.util.ArrayList<>();
        for (int i = 0; i < Math.min(7, designTags.size()); i++) {
            designs.add(designTags.getCompound(i).getString("Id"));
        }
        ListTag cargoTags = tag.getList("CompatibleCargoClasses", Tag.TAG_COMPOUND);
        java.util.ArrayList<String> compatibleCargoClasses = new java.util.ArrayList<>();
        for (int i = 0; i < cargoTags.size(); i++) {
            compatibleCargoClasses.add(cargoTags.getCompound(i).getString("Id"));
        }
        return new CargoManufacturingPlatformDisplaySnapshot(
                tag.getInt("RecipeIndex"),
                tag.getInt("RecipeCount"),
                tag.getString("DisplayName"),
                tag.getString("Description"),
                compatibleCargoClasses,
                tag.getInt("Capacity"),
                tag.getDouble("EmptyMass"),
                tag.getInt("DispatchPoints"),
                tag.getInt("Price"),
                tag.getString("CurrencyName"),
                designs,
                tag.contains("Preview", Tag.TAG_COMPOUND)
                        ? CargoStructurePreviewSnapshot.readFromTag(tag.getCompound("Preview"))
                        : CargoStructurePreviewSnapshot.EMPTY);
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
