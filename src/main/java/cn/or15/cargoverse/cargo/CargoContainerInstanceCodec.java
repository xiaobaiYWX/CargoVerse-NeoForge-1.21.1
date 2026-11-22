package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import cn.or15.cargoverse.cargo.content.CargoContentCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Typed native-content format. Development builds intentionally do not migrate old asset formats. */
final class CargoContainerInstanceCodec {
    static final int FORMAT_VERSION = 14;
    private static final UUID NIL_UUID = new UUID(0L, 0L);

    private CargoContainerInstanceCodec() {}

    static CompoundTag encode(CargoContainerInstance value) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("FormatVersion", FORMAT_VERSION);
        tag.putLong("ContainerId", value.containerId());
        tag.putLong("TransportLoss", value.transportLoss());
        tag.putDouble("LastDamagingImpactSpeed", value.lastDamagingImpactSpeed());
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
        if(value.thermalSettings()!=null) {
            var settings=new CompoundTag(); settings.putString("Mode",value.thermalSettings().mode().name()); settings.putDouble("Target",value.thermalSettings().target());
            tag.put("ThermalSettings",settings);
        }
        return tag;
    }

    static CargoContainerInstance decode(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag == null) return null;
        int formatVersion = tag.getInt("FormatVersion");
        if (formatVersion != FORMAT_VERSION) return null;
        CargoContainerSnapshot equipment = decodeEquipment(compound(tag, "Equipment"));
        return new CargoContainerInstance(
            Math.max(0L, tag.getLong("ContainerId")),
            tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : NIL_UUID,
            string(tag, "InstanceId"), string(tag, "ContainerDefinitionId"), equipment,
            tag.contains("Load") ? decodeLoad(tag.get("Load"), registries) : CargoLoad.EMPTY,
            tag.contains("Physical", Tag.TAG_COMPOUND) ? decodePhysical(tag.getCompound("Physical")) : null,
            string(tag, "Status"), string(tag, "InvalidReason"), tag.getLong("CreatedGameTime"),
            tag.getLong("StatusSinceEpochMillis"), BlockPos.of(tag.getLong("SourceTerminal")),
            tag.getBoolean("StarterContainer"), decodeSettings(tag), Math.max(0L, tag.getLong("TransportLoss")),tag.getDouble("LastDamagingImpactSpeed")
        );
    }
    private static cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Settings decodeSettings(CompoundTag tag) {
        if(!tag.contains("ThermalSettings",Tag.TAG_COMPOUND)) return null;
        var settings=tag.getCompound("ThermalSettings");
        return new cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Settings(
            cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Mode.valueOf(settings.getString("Mode")),settings.getDouble("Target"));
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

    private static CargoContainerSnapshot decodeEquipment(CompoundTag tag) {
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
            Math.max(0, tag.getInt("DispatchPoints")), tag.getInt("Capacity"),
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
        if(value.isQuarantined()) return value.affixState().get("QuarantinedCargoLoad").copy();
        CompoundTag tag = new CompoundTag();
        tag.put("Content", CargoContentCodec.encode(value.content()));
        tag.put("AffixState", value.affixState());
        tag.putInt("AcquisitionCost", value.acquisitionCost());
        return tag;
    }
    private static CargoLoad decodeLoad(Tag original, HolderLookup.Provider registries) {
        if(original instanceof CompoundTag tag
            && java.util.Set.of("Content","AffixState","AcquisitionCost").equals(tag.getAllKeys())
            && tag.contains("AffixState",Tag.TAG_COMPOUND) && tag.contains("AcquisitionCost",Tag.TAG_INT)
            && tag.contains("Content", Tag.TAG_COMPOUND) && tag.getInt("AcquisitionCost") >= 0) {
            try {
                return new CargoLoad(CargoContentCodec.decode(tag.getCompound("Content"), registries),
                    compound(tag,"AffixState"),tag.getInt("AcquisitionCost"), "active","",0);
            } catch (RuntimeException invalid) { /* Preserve the entire unresolved envelope below. */ }
        }
        CompoundTag state = new CompoundTag();
        state.put("QuarantinedCargoLoad",original.copy());
        return new CargoLoad(null,state,0,"invalid","unresolved_cargo_load",0);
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
        tag.put("Layout",value.layout().save());
        return tag;
    }

    private static CargoPhysicalState decodePhysical(CompoundTag tag) {
        return new CargoPhysicalState(
            string(tag, "DimensionId"), string(tag, "PhysicsProvider"), string(tag, "PhysicsId"),
            tag.getInt("PhysicsRuntimeId"), string(tag, "TemplateId"), BlockPos.of(tag.getLong("Origin")),
            tag.getInt("SizeX"), tag.getInt("SizeY"), tag.getInt("SizeZ"), tag.getInt("BlockCount"),
            CargoPhysicalLayout.load(tag.getCompound("Layout")));
    }

    private static CompoundTag compound(CompoundTag tag, String key) { return SavedDataLimits.compound(tag, key); }
    private static String string(CompoundTag tag, String key) { return SavedDataLimits.string(tag, key); }
}
