package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.network.CargoInfoResponsePacket;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CargoInfoServiceTest {
    private static final String PREFIX = "item.cargoverse.cargo_info.";

    @Test
    void showsCurrentCargoAndIntegrityWithoutTransportAffixes() {
        CargoContainerInstance asset = ordinaryCargo(12, 73, 240);
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(asset);

        assertEquals("Ore", info.cargoName());
        assertEquals(12, info.cargoUnits());
        assertTrue(info.affixNameKeys().isEmpty());
        assertEquals("73% (73 / 100)", info.integrityText());
        assertEquals(69.0D, info.mass());
        assertEquals(1040L, info.purchasePrice());
        List<String> lines = CargoInfoService.buildInfoLines(null, asset);
        assertEquals(List.of("Ore", "12"), args(lines, "line.cargo"));
        assertEquals(List.of("73% (73 / 100)"), args(lines, "line.integrity"));
        assertEquals(List.of("1040"), args(lines, "line.purchase_price"));
        assertTrue(lines.stream().noneMatch(line ->
            CargoInfoResponsePacket.translationKey(line).equals(PREFIX + "line.currency")));
    }

    @Test
    void followsRemainingLoadRatherThanOriginalCargoOrLegacySnapshot() {
        CargoContainerInstance asset = ordinaryCargo(7, 40, 140);
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(asset);
        assertEquals(7, info.cargoUnits());
        assertEquals(59.0D, info.mass());
        assertEquals(940L, info.purchasePrice());
        assertEquals("40% (40 / 100)", info.integrityText());
    }

    @Test
    void emptyContainerDoesNotShowStaleCargoIntegrityOrDeadline() {
        CargoContainerInstance asset = ordinaryCargo(12, 73, 240).withLoad(CargoLoad.EMPTY);
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(asset);
        assertFalse(info.hasCargo());
        assertEquals("-", info.integrityText());
        assertEquals(-1L, info.remainingTimeTicks(2000));
        assertEquals(45.0D, info.mass());
        assertEquals(800L, info.purchasePrice());
        assertTrue(CargoInfoService.buildInfoLines(null, asset).stream().anyMatch(line ->
            CargoInfoResponsePacket.translationKey(line).equals(PREFIX + "line.empty_cargo")));
    }

    @Test
    void compactHudOmitsSizeDispatchAndStatusEvenForInvalidCargo() {
        CargoContainerInstance asset = ordinaryCargo(12, 0, 240);
        asset = asset.withLoad(asset.load().withStatus("invalid", "timeout"));
        List<String> keys = CargoInfoService.buildInfoLines(null, asset).stream()
            .map(CargoInfoResponsePacket::translationKey).toList();
        assertEquals(List.of(PREFIX + "line.name", PREFIX + "line.cargo",
            PREFIX + "line.purchase_price", PREFIX + "line.weight", "",
            PREFIX + "line.integrity", PREFIX + "line.remaining_time", PREFIX + "line.affixes",
            "", PREFIX + "line.owner"), keys);
        assertEquals(List.of("0% (0 / 100)"),
            args(CargoInfoService.buildInfoLines(null, asset), "line.integrity"));
    }

    @Test
    void readsTimeLimitFromActualDefinitionNamespaceAndSavedDeadline() {
        CompoundTag state = new CompoundTag();
        CompoundTag timer = new CompoundTag();
        timer.putLong("deadlineGameTime", 4800L);
        state.put("addon:delivery_timer", timer);
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(timedCargo(1200L, state));
        assertEquals(4800L, info.deadlineGameTime());
        assertEquals(1800L, info.remainingTimeTicks(3000L));
        assertEquals(0L, info.remainingTimeTicks(5000L));
    }

    @Test
    void derivesMissingDeadlineFromLoadTimeAndAvoidsOverflow() {
        CargoDisplayInfo info = CargoDisplayInfo.fromInstance(timedCargo(1200L, new CompoundTag()));
        assertEquals(3600L, info.deadlineGameTime());
        assertEquals(Long.MAX_VALUE, CargoDisplayInfo.fromInstance(
            timedCargo(Long.MAX_VALUE - 10L, new CompoundTag())).deadlineGameTime());
    }

    @Test
    void totalPurchaseCostDoesNotOverflowAnInteger() {
        CargoContainerInstance asset = ordinaryCargo(12, 73, Integer.MAX_VALUE);
        CargoContainerSnapshot original = asset.container();
        asset = asset.withContainer(new CargoContainerSnapshot(original.displayName(),
            original.description(), original.templateId(), original.manufacturerId(),
            original.sizeClass(), original.dispatchPoints(), original.capacity(), original.emptyMass(),
            original.allowedCargoClasses(), original.cargoClassCapacityProfiles(),
            original.purchaseCurrencyId(), Integer.MAX_VALUE));
        assertEquals(4294967294L, CargoDisplayInfo.fromInstance(asset).purchasePrice());
    }

    @Test
    void formatsMassInKpgAndRejectsNonFiniteValues() {
        assertEquals("69 Kpg", CargoMassFormatter.format(69));
        assertEquals("1.60 Kpg", CargoMassFormatter.format(1.6));
        assertEquals("0 Kpg", CargoMassFormatter.format(-1));
        assertEquals("0 Kpg", CargoMassFormatter.format(Double.NaN));
        assertEquals("0 Kpg", CargoMassFormatter.format(Double.POSITIVE_INFINITY));
    }

    private static List<String> args(List<String> lines, String key) {
        return lines.stream().filter(line ->
            CargoInfoResponsePacket.translationKey(line).equals(PREFIX + key))
            .findFirst().map(CargoInfoResponsePacket::translationArgs).orElseThrow();
    }

    private static CargoContainerInstance ordinaryCargo(int units, double integrity, int cost) {
        CargoContainerInstance asset = CargoContainerSavedDataTest.loaded(42L);
        CargoGoodSnapshot good = new CargoGoodSnapshot("cargoverse:raw_resource/ore", "Ore",
            2.0D, 20, 1.0D, 1.0D, 100.0D, "", "[]");
        return asset.withLoad(new CargoLoad(good, units, integrity, new CompoundTag(),
            "cargoverse:void_byte", cost, 1200L, "active", "", 0L));
    }

    private static CargoContainerInstance timedCargo(long loadedTime, CompoundTag state) {
        String id = "addon:delivery_timer";
        JsonObject params = new JsonObject();
        params.addProperty("time_limit_ticks", 2400);
        CargoAffixDefinition definition = new CargoAffixDefinition(
            ResourceLocation.parse(id), "Delivery Timer", "", "time_limit", params);
        CargoGoodSnapshot good = new CargoGoodSnapshot("cargoverse:raw_resource/ore", "Ore",
            2.0D, 20, 1.0D, 1.0D, 100.0D, id, CargoAffixSerialization.encode(List.of(definition)));
        return CargoContainerSavedDataTest.loaded(42L).withLoad(new CargoLoad(good, 12, 73, state,
            "cargoverse:void_byte", 240, loadedTime, "active", "", 0L));
    }
}
