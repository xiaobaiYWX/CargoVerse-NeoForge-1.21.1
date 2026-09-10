package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CargoContainerLifecycleTest {
    @Test
    void resolvedContainerBaseMassRemainsSeparateFromCargoMass() {
        CargoContainerInstance original = container();
        CargoContainerInstance resolved = original.withContainer(
            original.container().withEmptyMass(65.0D));
        CargoLoad load = CargoLoadMutation.append(CargoLoad.EMPTY,
            good("cargoverse:raw_resource/ore", 2.5D, 100.0D), 4,
            1.0D, new CompoundTag(), "cargoverse:void_byte", 40, 1L);

        assertEquals(65.0D, resolved.totalMass());
        assertEquals(75.0D, resolved.withLoad(load).totalMass());
        assertEquals(40.0D, original.totalMass());
    }

    @Test
    void emptyLoadTransportPartialUnloadEmptyReloadAndRestartStayConsistent() {
        CargoContainerInstance empty = container();
        assertFalse(empty.hasCargo());
        assertEquals(40.0D, empty.totalMass());

        CargoLoad firstLoad = CargoLoadMutation.append(CargoLoad.EMPTY,
            good("cargoverse:raw_resource/ore", 2.5D, 100.0D), 12,
            1.0D, affixes("fragile"), "cargoverse:void_byte", 240, 100L);
        CargoContainerInstance loaded = roundTrip(empty.withLoad(firstLoad));
        assertEquals(12, loaded.load().units());
        assertEquals(240, loaded.load().acquisitionCost());
        assertEquals(70.0D, loaded.totalMass());

        CargoPhysicalState movedPhysical = new CargoPhysicalState(
            "minecraft:overworld", "sable",
            "00000000-0000-0000-0000-000000000099", 99,
            loaded.physical().templateId(), new BlockPos(100, 80, -40),
            5, 4, 7, 100);
        CargoContainerInstance transported = roundTrip(loaded.withPhysical(movedPhysical));
        assertEquals(new BlockPos(100, 80, -40), transported.physical().origin());
        assertEquals(12, transported.load().units());

        CargoContainerInstance partial = roundTrip(transported.withLoad(
            CargoLoadMutation.remove(transported.load(), 5)));
        assertEquals(7, partial.load().units());
        assertEquals(140, partial.load().acquisitionCost());
        assertEquals(57.5D, partial.totalMass());
        assertEquals(100.0D, partial.load().integrity());

        CargoContainerInstance unloaded = roundTrip(partial.withLoad(
            CargoLoadMutation.remove(partial.load(), 7)));
        assertFalse(unloaded.hasCargo());
        assertEquals(40.0D, unloaded.totalMass());
        assertEquals(empty.containerId(), unloaded.containerId());
        assertEquals(empty.ownerId(), unloaded.ownerId());
        assertEquals(movedPhysical, unloaded.physical());

        CargoLoad secondLoad = CargoLoadMutation.append(unloaded.load(),
            good("cargoverse:agriculture/grain", 1.0D, 80.0D), 9,
            0.75D, affixes("moisture_proof"), "cargoverse:void_byte", 90, 500L);
        CargoContainerInstance reloaded = roundTrip(unloaded.withLoad(secondLoad));
        assertEquals("cargoverse:agriculture/grain", reloaded.load().cargoGood());
        assertEquals(9, reloaded.load().units());
        assertEquals(60.0D, reloaded.load().integrity());
        assertEquals(49.0D, reloaded.totalMass());
        assertEquals(500L, reloaded.load().loadedGameTime());
    }

    private static CargoContainerInstance roundTrip(CargoContainerInstance value) {
        CargoContainerInstance decoded = CargoContainerInstanceCodec.decode(
            CargoContainerInstanceCodec.encode(value));
        assertNotNull(decoded);
        return decoded;
    }

    private static CargoContainerInstance container() {
        CargoContainerSnapshot equipment = new CargoContainerSnapshot(
            "Lifecycle", "Lifecycle container", "cargoverse:cargo/test",
            "cargoverse:test", "M", 2, 20, 40.0D, 100.0D,
            List.of("raw_resource", "agriculture"),
            List.of(new CargoGoodCapacitySnapshot("cargoverse:raw_resource/ore", 20),
                new CargoGoodCapacitySnapshot("cargoverse:agriculture/grain", 20)),
            "cargoverse:void_byte", 1000);
        CargoPhysicalState physical = new CargoPhysicalState(
            "minecraft:overworld", "sable",
            "00000000-0000-0000-0000-000000000001", 1,
            equipment.templateId(), BlockPos.ZERO, 5, 4, 7, 100);
        return new CargoContainerInstance(77L,
            UUID.fromString("11111111-2222-3333-4444-555555555555"),
            "lifecycle", "cargoverse:test", equipment, 100.0D,
            CargoLoad.EMPTY, physical, "active", "", 1L, 0L,
            BlockPos.ZERO);
    }

    private static CargoGoodSnapshot good(String id, double mass, double integrity) {
        return new CargoGoodSnapshot(id, id, mass, 10, 1.0D, 1.0D,
            integrity, "", "[]");
    }

    private static CompoundTag affixes(String id) {
        CompoundTag tag = new CompoundTag();
        tag.put("cargoverse:" + id, new CompoundTag());
        return tag;
    }
}
