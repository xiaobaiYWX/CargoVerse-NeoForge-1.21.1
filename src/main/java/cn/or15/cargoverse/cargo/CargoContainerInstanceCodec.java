package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Codec for the current runtime model with a narrow migration path from pre-removal durability data. */
final class CargoContainerInstanceCodec {
    static final int FORMAT_VERSION = 6;
    private static final int LEGACY_GOOD_CAPACITY_FORMAT_VERSION = 5;
    private static final int LEGACY_DURABILITY_FORMAT_VERSION = 4;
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
        if (tag == null) return null;
        int formatVersion = tag.getInt("FormatVersion");
        if (formatVersion != FORMAT_VERSION
            && formatVersion != LEGACY_GOOD_CAPACITY_FORMAT_VERSION
            && formatVersion != LEGACY_DURABILITY_FORMAT_VERSION) return null;
        CargoContainerSnapshot equipment = decodeEquipment(compound(tag, "Equipment"),
            formatVersion);
        return new CargoContainerInstance(
            Math.max(0L, tag.getLong("ContainerId")),
            tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : NIL_UUID,
            string(tag, "InstanceId"), string(tag, "ContainerDefinitionId"), equipment,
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
        ListTag allowedClasses = new ListTag();
        value.allowedCargoClasses().forEach(valueId ->
            allowedClasses.add(StringTag.valueOf(valueId)));
        tag.put("AllowedCargoClasses", allowedClasses);
        ListTag capacities = new ListTag();
        for (CargoClassCapacitySnapshot profile : value.cargoClassCapacityProfiles()) {
            CompoundTag row = new CompoundTag();
            row.putString("CargoClass", profile.cargoClassId());
            row.putInt("Capacity", profile.capacity());
            capacities.add(row);
        }
        tag.put("CargoClassCapacityProfiles", capacities);
        tag.putString("PurchaseCurrencyId", value.purchaseCurrencyId());
        tag.putInt("PurchasePrice", value.purchasePrice());
        return tag;
    }

    private static CargoContainerSnapshot decodeEquipment(CompoundTag tag,
                                                           int formatVersion) {
        List<String> allowedClasses = new ArrayList<>();
        ListTag classList = tag.getList("AllowedCargoClasses", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(classList.size(),
            cn.or15.cargoverse.trade.CargoClass.values().length); i++) {
            allowedClasses.add(classList.getString(i));
        }
        List<CargoClassCapacitySnapshot> capacities = formatVersion >= FORMAT_VERSION
            ? decodeClassCapacities(tag) : migrateGoodCapacities(tag);
        return new CargoContainerSnapshot(
            string(tag, "DisplayName"), string(tag, "Description"), string(tag, "TemplateId"),
            string(tag, "ManufacturerId"), string(tag, "SizeClass"),
            Math.max(1, tag.getInt("DispatchPoints")), tag.getInt("Capacity"),
            tag.getDouble("EmptyMass"),
            List.copyOf(allowedClasses),
            List.copyOf(capacities),
            string(tag, "PurchaseCurrencyId"), tag.getInt("PurchasePrice"));
    }

    private static List<CargoClassCapacitySnapshot> decodeClassCapacities(
        CompoundTag tag) {
        List<CargoClassCapacitySnapshot> capacities = new ArrayList<>();
        ListTag list = tag.getList("CargoClassCapacityProfiles", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(),
            cn.or15.cargoverse.trade.CargoClass.values().length); i++) {
            CompoundTag row = list.getCompound(i);
            capacities.add(new CargoClassCapacitySnapshot(
                string(row, "CargoClass"), row.getInt("Capacity")));
        }
        return List.copyOf(capacities);
    }

    /** V4/V5 stored one row per good; the highest class value preserves old specialist bonuses. */
    private static List<CargoClassCapacitySnapshot> migrateGoodCapacities(
        CompoundTag tag) {
        Map<String, Integer> byClass = new TreeMap<>();
        ListTag list = tag.getList("CargoCapacityProfiles", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(),
            cn.or15.cargoverse.cargo.data.CargoGoodCatalog.MAX_GOODS); i++) {
            CompoundTag row = list.getCompound(i);
            String cargoClass = cn.or15.cargoverse.trade.CargoGood
                .cargoClass(string(row, "GoodId")).id();
            if (!cn.or15.cargoverse.trade.CargoClass.NONE.id().equals(cargoClass)) {
                byClass.merge(cargoClass, Math.max(0, row.getInt("Capacity")), Math::max);
            }
        }
        return byClass.entrySet().stream()
            .map(entry -> new CargoClassCapacitySnapshot(entry.getKey(), entry.getValue()))
            .toList();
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
}
