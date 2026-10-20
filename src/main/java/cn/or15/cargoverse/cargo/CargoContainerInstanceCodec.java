package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import cn.or15.cargoverse.cargo.item.ItemCargoLoadCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Current real-item format only. Development builds intentionally do not migrate abstract cargo saves. */
final class CargoContainerInstanceCodec {
    static final int FORMAT_VERSION = 9;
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

    static CargoContainerInstance decode(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag == null) return null;
        int formatVersion = tag.getInt("FormatVersion");
        if (formatVersion != FORMAT_VERSION) return null;
        CargoContainerSnapshot equipment = decodeEquipment(compound(tag, "Equipment"),
            formatVersion);
        return new CargoContainerInstance(
            Math.max(0L, tag.getLong("ContainerId")),
            tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : NIL_UUID,
            string(tag, "InstanceId"), string(tag, "ContainerDefinitionId"), equipment,
            tag.contains("Load") ? decodeLoad(tag.get("Load"), registries) : CargoLoad.EMPTY,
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
        List<CargoClassCapacitySnapshot> capacities = decodeClassCapacities(tag);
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

    private static Tag encodeLoad(CargoLoad value) {
        if(value.isQuarantined()) return value.affixState().get("QuarantinedItemLoad").copy();
        CompoundTag tag = new CompoundTag();
        tag.put("Items", ItemCargoLoadCodec.encode(value.items()));
        tag.put("AffixState", value.affixState());
        tag.putInt("AcquisitionCost", value.acquisitionCost());
        return tag;
    }
    private static CargoLoad decodeLoad(Tag original, HolderLookup.Provider registries) {
        if(original instanceof CompoundTag tag
            && java.util.Set.of("Items","AffixState","AcquisitionCost").containsAll(tag.getAllKeys())
            && tag.contains("AffixState",Tag.TAG_COMPOUND) && tag.contains("AcquisitionCost",Tag.TAG_INT)
            && tag.contains("Items", Tag.TAG_COMPOUND)) {
            var decoded=ItemCargoLoadCodec.decode(tag.getCompound("Items"), registries);
            if(decoded instanceof ItemCargoLoadCodec.Resolved resolved && tag.getInt("AcquisitionCost")>=0) {
                return new CargoLoad(resolved.load(), compound(tag,"AffixState"),tag.getInt("AcquisitionCost"),
                    "active","",0);
            }
        }
        CompoundTag state = new CompoundTag();
        state.put("QuarantinedItemLoad",original.copy());
        return new CargoLoad(null,state,0,"invalid","unresolved_item_load",0);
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
