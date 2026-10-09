package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CargoContainerSavedDataTest {
    private static final UUID OWNER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    void roundTripsEquipmentMaterialLoadAndPhysicalState() {
        CargoContainerSavedData data = new CargoContainerSavedData();
        CargoContainerInstance expected = loaded(42L);
        data.put(expected);

        CompoundTag saved = data.save(new CompoundTag(), null);
        CargoContainerInstance actual = CargoContainerSavedData.load(saved, null).get(42L);

        assertNotNull(actual);
        assertEquals(expected.ownerId(), actual.ownerId());
        assertEquals("cargoverse:aui", actual.container().manufacturerId());
        assertEquals(List.of("raw_resource"), actual.container().allowedCargoClasses());
        assertEquals("cargoverse:raw_resource/ore", actual.load().goodId());
        assertEquals(cn.or15.cargoverse.trade.CargoClass.RAW_RESOURCE, actual.load().good().cargoClass());
        assertEquals(12, actual.load().units());
        assertEquals(73.0D, actual.load().integrity());
        assertEquals("minecraft:overworld", actual.physical().dimensionId());
    }

    @Test
    void separatesEquipmentMaterialLoadAndPhysicalNbt() {
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(loaded(7L));
        CompoundTag row = data.save(new CompoundTag(), null)
            .getList("Containers", Tag.TAG_COMPOUND).getCompound(0);

        assertTrue(row.contains("Equipment", Tag.TAG_COMPOUND));
        assertTrue(row.contains("Load", Tag.TAG_COMPOUND));
        assertTrue(row.getCompound("Load").contains("Good", Tag.TAG_COMPOUND));
        assertTrue(row.getCompound("Load").getCompound("Good").contains("AffixDefinitions"));
        assertFalse(row.getCompound("Equipment").contains("AffixDefinitions"));
        assertTrue(row.getCompound("Equipment").contains("AllowedCargoClasses", Tag.TAG_LIST));
        assertTrue(row.getCompound("Equipment").contains("CargoClassCapacityProfiles", Tag.TAG_LIST));
        assertFalse(row.getCompound("Equipment").contains("CargoCompatibility"));
        assertFalse(row.contains("Durability"));
        assertFalse(row.getCompound("Equipment").contains("MaxDurability"));
        assertFalse(row.getCompound("Physical").contains("CargoGood"));
    }

    @Test
    void emptyContainerOmitsLoadAndRemainsReusableAfterCargoInvalidation() {
        CargoContainerInstance original = loaded(11L);
        CargoAffixRuntime runtime = new CargoAffixRuntime(original);
        runtime.destroyIntegrity("fragile_destroyed");
        CargoContainerInstance damaged = runtime.asset();

        assertTrue(damaged.isActive());
        assertTrue(damaged.load().isInvalid());
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(damaged.withLoad(CargoLoad.EMPTY));
        CompoundTag row = data.save(new CompoundTag(), null)
            .getList("Containers", Tag.TAG_COMPOUND).getCompound(0);
        assertFalse(row.contains("Load"));
        assertTrue(data.get(11L).isActive());
    }

    @Test
    void rejectsAllUnsupportedSaveAndEntryVersionsWithoutMigration() {
        CompoundTag unsupportedSave = new CompoundTag();
        unsupportedSave.putInt("DataVersion", 1);
        unsupportedSave.putLong("NextContainerId", 99L);
        assertTrue(CargoContainerSavedData.load(unsupportedSave, null).all().isEmpty());

        CompoundTag previousSave = new CompoundTag();
        previousSave.putInt("DataVersion", 2);
        previousSave.putLong("NextContainerId", 99L);
        assertTrue(CargoContainerSavedData.load(previousSave, null).all().isEmpty());

        CompoundTag encoded = CargoContainerInstanceCodec.encode(loaded(21L));
        encoded.putInt("FormatVersion", 1);
        assertNull(CargoContainerInstanceCodec.decode(encoded));

        CompoundTag previousContainerFormat = CargoContainerInstanceCodec.encode(loaded(22L));
        previousContainerFormat.putInt("FormatVersion", 2);
        assertNull(CargoContainerInstanceCodec.decode(previousContainerFormat));
        previousSave.putInt("DataVersion", 3);
        assertTrue(CargoContainerSavedData.load(previousSave, null).all().isEmpty());
        previousContainerFormat.putInt("FormatVersion", 3);
        assertNull(CargoContainerInstanceCodec.decode(previousContainerFormat));
    }

    @Test
    void keepsGoodNamespaceAndSnapshotWithoutDependingOnLiveRegistry() {
        CargoContainerInstance instance = loaded(30L);
        CargoGoodSnapshot good = new CargoGoodSnapshot("addon:future/ore", "Saved cargo",
            2.0D, 20, 1.0D, 1.0D, 100.0D, "", "[]");
        CargoLoad load = new CargoLoad(good, 3, 90.0D, new CompoundTag(), "cargoverse:void_byte",
            60, 1200L, "active", "", 0L);
        CargoContainerInstance decoded = CargoContainerInstanceCodec.decode(
            CargoContainerInstanceCodec.encode(instance.withLoad(load)));
        assertNotNull(decoded);
        assertEquals("addon:future/ore", decoded.load().cargoGood());
        assertEquals("Saved cargo", decoded.load().good().displayName());
        assertEquals(cn.or15.cargoverse.trade.CargoClass.NONE, decoded.load().good().cargoClass());
    }

    @Test
    void migratesLegacyDurabilityFieldsWithoutKeepingThem() {
        CompoundTag legacy = CargoContainerInstanceCodec.encode(loaded(29L));
        legacy.putInt("FormatVersion", 4);
        legacy.putDouble("Durability", 37.0D);
        legacy.getCompound("Equipment").putDouble("MaxDurability", 100.0D);

        CargoContainerInstance decoded = CargoContainerInstanceCodec.decode(legacy);

        assertNotNull(decoded);
        CompoundTag migrated = CargoContainerInstanceCodec.encode(decoded);
        assertEquals(CargoContainerInstanceCodec.FORMAT_VERSION,
            migrated.getInt("FormatVersion"));
        assertFalse(migrated.contains("Durability"));
        assertFalse(migrated.getCompound("Equipment").contains("MaxDurability"));
    }

    @Test
    void classPermissionCoversNewGoodsWithoutEnumeratingThem() {
        CargoContainerSnapshot container = loaded(31L).container();

        assertTrue(container.supports("addon:raw_resource/new_ore"));
        assertEquals(28, container.capacityFor("addon:raw_resource/new_ore"));
        assertFalse(container.supports("addon:agriculture/grain"));
        assertEquals(0, container.capacityFor("addon:agriculture/grain"));
    }

    @Test
    void migratesLegacyPerGoodCapacityProfilesToTheHighestClassCapacity() {
        CompoundTag legacy = CargoContainerInstanceCodec.encode(loaded(32L));
        legacy.putInt("FormatVersion", 5);
        CompoundTag equipment = legacy.getCompound("Equipment");
        equipment.remove("CargoClassCapacityProfiles");
        net.minecraft.nbt.ListTag profiles = new net.minecraft.nbt.ListTag();
        for (var entry : java.util.Map.of(
            "cargoverse:raw_resource/ore", 22,
            "cargoverse:raw_resource/copper", 28).entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("GoodId", entry.getKey());
            row.putInt("Capacity", entry.getValue());
            profiles.add(row);
        }
        equipment.put("CargoCapacityProfiles", profiles);

        CargoContainerInstance migrated = CargoContainerInstanceCodec.decode(legacy);

        assertNotNull(migrated);
        assertEquals(28, migrated.container()
            .capacityFor("addon:raw_resource/new_ore"));
        CompoundTag current = CargoContainerInstanceCodec.encode(migrated);
        assertTrue(current.getCompound("Equipment")
            .contains("CargoClassCapacityProfiles", Tag.TAG_LIST));
        assertFalse(current.getCompound("Equipment")
            .contains("CargoCapacityProfiles"));
    }

    @Test
    void persistsAndFairlyRotatesPhysicalRefreshWork() {
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(loaded(41L));
        data.put(loaded(42L));
        data.put(loaded(43L));
        data.queuePhysicalRefresh(41L);
        data.queuePhysicalRefresh(42L);
        data.queuePhysicalRefresh(43L);

        assertEquals(List.of(41L, 42L), data.pollPendingPhysicalRefreshes(2));
        assertEquals(List.of(43L, 41L), data.pollPendingPhysicalRefreshes(2));
        data.completePhysicalRefresh(41L);
        data.remove(42L);
        assertEquals(List.of(43L), data.pollPendingPhysicalRefreshes(10));

        CompoundTag saved = data.save(new CompoundTag(), null);
        CargoContainerSavedData restored = CargoContainerSavedData.load(saved, null);
        assertEquals(List.of(43L), restored.pollPendingPhysicalRefreshes(10));
    }

    static CargoContainerInstance loaded(long id) {
        CompoundTag state = new CompoundTag();
        state.put("cargoverse:fragile", new CompoundTag());
        CargoGoodSnapshot good = new CargoGoodSnapshot(
            "cargoverse:raw_resource/ore", "Ore", 2.0D, 20, 1.0D, 1.0D, 100.0D,
            "cargoverse:fragile", "[]");
        CargoLoad load = new CargoLoad(good, 12, 73.0D, state, "cargoverse:void_byte",
            240, 1200L, "active", "", 0L);
        CargoContainerSnapshot equipment = new CargoContainerSnapshot(
            "Atlas M", "Container", "cargoverse:cargo/aui/atlas/aui_atlas_sd_m", "cargoverse:aui",
            "M", 2, 22, 45.0D,
            List.of("raw_resource"),
            List.of(new CargoClassCapacitySnapshot("raw_resource", 28)),
            "cargoverse:void_byte", 800);
        CargoPhysicalState physical = new CargoPhysicalState(
            "minecraft:overworld", "sable", "00000000-0000-0000-0000-000000000001", 5,
            equipment.templateId(), new BlockPos(1, 2, 3), 5, 4, 7, 100);
        return new CargoContainerInstance(id, OWNER, "runtime", "cargoverse:aui/atlas_sd_m",
            equipment, load, physical, "active", "", 1000L, 0L, new BlockPos(9, 9, 9));
    }
}
