package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Strict codec for the new runtime model. It deliberately has no legacy decoder. */
final class CargoContainerInstanceCodec {
    static final int FORMAT_VERSION = 4;
    private static final UUID NIL_UUID = new UUID(0L, 0L);

    private CargoContainerInstanceCodec() {}

    static CompoundTag encode(CargoContainerInstance value) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("FormatVersion", FORMAT_VERSION);
        tag.putLong("ContainerId", value.containerId());
        tag.putUUID("OwnerId", value.ownerId());
        tag.putString("InstanceId", value.instanceId());
        tag.putString("ContainerDefinitionId", value.containerDefinitionId());
        tag.put("Equipment", encodeEquipment(value.container()));
        tag.putDouble("Durability", value.durability());
        if (value.hasCargo()) tag.put("Load", encodeLoad(value.load()));
        if (value.physical() != null) tag.put("Physical", encodePhysical(value.physical()));
        tag.putString("Status", value.status());
        tag.putString("InvalidReason", value.invalidReason());
        tag.putLong("CreatedGameTime", value.createdGameTime());
        tag.putLong("StatusSinceEpochMillis", value.statusSinceEpochMillis());
        tag.putLong("SourceTerminal", value.sourceTerminal().asLong());
        tag.putBoolean("StarterContainer", value.starterContainer());
        return tag;
    }

    static CargoContainerInstance decode(CompoundTag tag) {
        if (tag == null || tag.getInt("FormatVersion") != FORMAT_VERSION) return null;
        CargoContainerSnapshot equipment = decodeEquipment(compound(tag, "Equipment"));
        return new CargoContainerInstance(
            Math.max(0L, tag.getLong("ContainerId")),
            tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : NIL_UUID,
            string(tag, "InstanceId"), string(tag, "ContainerDefinitionId"), equipment,
            tag.contains("Durability", Tag.TAG_DOUBLE) ? tag.getDouble("Durability") : equipment.maxDurability(),
            tag.contains("Load", Tag.TAG_COMPOUND) ? decodeLoad(tag.getCompound("Load")) : CargoLoad.EMPTY,
            tag.contains("Physical", Tag.TAG_COMPOUND) ? decodePhysical(tag.getCompound("Physical")) : null,
            string(tag, "Status"), string(tag, "InvalidReason"), tag.getLong("CreatedGameTime"),
            tag.getLong("StatusSinceEpochMillis"), BlockPos.of(tag.getLong("SourceTerminal")),
            tag.getBoolean("StarterContainer")
        );
    }

    private static CompoundTag encodeEquipment(CargoContainerSnapshot value) {
        CompoundTag tag = new CompoundTag();
        tag.putString("DisplayName", value.displayName());
        tag.putString("Description", value.description());
        tag.putString("TemplateId", value.templateId());
        tag.putString("ManufacturerId", value.manufacturerId());
        tag.putString("SizeClass", value.sizeClass());
        tag.putInt("DispatchPoints", value.dispatchPoints());
        tag.putInt("Capacity", value.capacity());
        tag.putDouble("EmptyMass", value.emptyMass());
        tag.putDouble("MaxDurability", value.maxDurability());
        ListTag allowedClasses = new ListTag();
        value.allowedCargoClasses().forEach(valueId ->
            allowedClasses.add(StringTag.valueOf(valueId)));
        tag.put("AllowedCargoClasses", allowedClasses);
        ListTag capacities = new ListTag();
        for (CargoGoodCapacitySnapshot profile : value.cargoCapacityProfiles()) {
            CompoundTag row = new CompoundTag();
            row.putString("GoodId", profile.goodId());
            row.putInt("Capacity", profile.capacity());
            capacities.add(row);
        }
        tag.put("CargoCapacityProfiles", capacities);
        tag.putString("PurchaseCurrencyId", value.purchaseCurrencyId());
        tag.putInt("PurchasePrice", value.purchasePrice());
        return tag;
    }

    private static CargoContainerSnapshot decodeEquipment(CompoundTag tag) {
        List<String> allowedClasses = new ArrayList<>();
        ListTag classList = tag.getList("AllowedCargoClasses", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(classList.size(),
            cn.or15.cargoverse.trade.CargoClass.values().length); i++) {
            allowedClasses.add(classList.getString(i));
        }
        List<CargoGoodCapacitySnapshot> capacities = new ArrayList<>();
        String capacityKey = tag.contains("CargoCapacityProfiles", Tag.TAG_LIST)
            ? "CargoCapacityProfiles" : "CargoCompatibility";
        ListTag list = tag.getList(capacityKey, Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), cn.or15.cargoverse.cargo.data.CargoGoodCatalog.MAX_GOODS); i++) {
            CompoundTag row = list.getCompound(i);
            capacities.add(new CargoGoodCapacitySnapshot(string(row, "GoodId"), row.getInt("Capacity")));
        }
        if (allowedClasses.isEmpty()) {
            capacities.stream().map(CargoGoodCapacitySnapshot::goodId)
                .map(cn.or15.cargoverse.trade.CargoGood::cargoClass)
                .map(cn.or15.cargoverse.trade.CargoClass::id)
                .distinct().forEach(allowedClasses::add);
        }
        return new CargoContainerSnapshot(
            string(tag, "DisplayName"), string(tag, "Description"), string(tag, "TemplateId"),
            string(tag, "ManufacturerId"), string(tag, "SizeClass"),
            dispatchPoints(tag), tag.getInt("Capacity"), tag.getDouble("EmptyMass"),
            tag.getDouble("MaxDurability"), List.copyOf(allowedClasses),
            List.copyOf(capacities),
            string(tag, "PurchaseCurrencyId"), tag.getInt("PurchasePrice"));
    }

    private static CompoundTag encodeGood(CargoGoodSnapshot value) {
        CompoundTag tag = new CompoundTag();
        tag.putString("GoodId", value.goodId());
        tag.putString("DisplayName", value.displayName());
        tag.putDouble("UnitMass", value.unitMass());
        tag.putInt("BaseValuePerUnit", value.baseValuePerUnit());
        tag.putDouble("LicenseExperiencePerUnit", value.licenseExperiencePerUnit());
        tag.putDouble("ProsperityExperiencePerUnit", value.prosperityExperiencePerUnit());
        tag.putDouble("BaseIntegrity", value.baseIntegrity());
        tag.putString("AffixIds", value.affixIdsRaw());
        tag.putString("AffixDefinitions", value.affixDefinitionsJson());
        return tag;
    }

    private static CargoGoodSnapshot decodeGood(CompoundTag tag) {
        return new CargoGoodSnapshot(
            string(tag, "GoodId"), string(tag, "DisplayName"), tag.getDouble("UnitMass"),
            tag.getInt("BaseValuePerUnit"), tag.getDouble("LicenseExperiencePerUnit"),
            tag.getDouble("ProsperityExperiencePerUnit"), tag.getDouble("BaseIntegrity"),
            string(tag, "AffixIds"), string(tag, "AffixDefinitions"));
    }

    private static CompoundTag encodeLoad(CargoLoad value) {
        CompoundTag tag = new CompoundTag();
        tag.put("Good", encodeGood(value.good()));
        tag.putInt("Units", value.units());
        tag.putDouble("Integrity", value.integrity());
        tag.put("AffixState", value.affixState());
        tag.putString("SettlementCurrencyId", value.settlementCurrencyId());
        tag.putInt("AcquisitionCost", value.acquisitionCost());
        tag.putLong("LoadedGameTime", value.loadedGameTime());
        tag.putString("Status", value.status());
        tag.putString("InvalidReason", value.invalidReason());
        tag.putLong("StatusSinceEpochMillis", value.statusSinceEpochMillis());
        return tag;
    }

    private static CargoLoad decodeLoad(CompoundTag tag) {
        return new CargoLoad(
            decodeGood(compound(tag, "Good")), tag.getInt("Units"), tag.getDouble("Integrity"),
            compound(tag, "AffixState"), string(tag, "SettlementCurrencyId"), tag.getInt("AcquisitionCost"),
            tag.getLong("LoadedGameTime"), string(tag, "Status"), string(tag, "InvalidReason"),
            tag.getLong("StatusSinceEpochMillis"));
    }

    private static CompoundTag encodePhysical(CargoPhysicalState value) {
        CompoundTag tag = new CompoundTag();
        tag.putString("DimensionId", value.dimensionId());
        tag.putString("PhysicsProvider", value.physicsProvider());
        tag.putString("PhysicsId", value.physicsId());
        tag.putInt("PhysicsRuntimeId", value.physicsRuntimeId());
        tag.putString("TemplateId", value.templateId());
        tag.putLong("Origin", value.origin().asLong());
        tag.putInt("SizeX", value.sizeX());
        tag.putInt("SizeY", value.sizeY());
        tag.putInt("SizeZ", value.sizeZ());
        tag.putInt("BlockCount", value.blockCount());
        return tag;
    }

    private static CargoPhysicalState decodePhysical(CompoundTag tag) {
        return new CargoPhysicalState(
            string(tag, "DimensionId"), string(tag, "PhysicsProvider"), string(tag, "PhysicsId"),
            tag.getInt("PhysicsRuntimeId"), string(tag, "TemplateId"), BlockPos.of(tag.getLong("Origin")),
            tag.getInt("SizeX"), tag.getInt("SizeY"), tag.getInt("SizeZ"), tag.getInt("BlockCount"));
    }

    private static CompoundTag compound(CompoundTag tag, String key) { return SavedDataLimits.compound(tag, key); }
    private static String string(CompoundTag tag, String key) { return SavedDataLimits.string(tag, key); }
    private static int dispatchPoints(CompoundTag tag) {
        if (tag.contains("DispatchPoints", Tag.TAG_INT)) return Math.max(1, tag.getInt("DispatchPoints"));
        return switch (string(tag, "SizeClass").toUpperCase(java.util.Locale.ROOT)) {
            case "M" -> 2;
            case "L" -> 4;
            case "X" -> 6;
            case "XL" -> 8;
            default -> 1;
        };
    }
}
