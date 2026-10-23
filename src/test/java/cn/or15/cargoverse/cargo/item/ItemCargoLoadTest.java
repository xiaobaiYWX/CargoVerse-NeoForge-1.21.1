package cn.or15.cargoverse.cargo.item;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.CargoClassCapacitySnapshot;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.ItemTransportProfile;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemCargoLoadTest {
    @Test void explicitDecalSurvivesSaveAndReloadInsteadOfFollowingLatestItemRules() {
        var json=JsonParser.parseString("""
            {"schema_version":1,"form":"solid","unit_mass":0.1,"decal":"cargoverse:decal_food",
             "admission_policy":"standard","transport_requirements":[]}
            """).getAsJsonObject();
        var rules=cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition.fromJson(
            ResourceLocation.parse("minecraft:solid/iron_ingot"),json).snapshot();
        var loaded=ItemCargoLoad.load(new ItemCargoPayload(IRON,3),rules,CONTAINER,0);
        var decoded=ItemCargoLoadCodec.decodeEnvelope(ItemCargoLoadCodec.encode(loaded));
        assertEquals(loaded,decoded);assertEquals(ResourceLocation.parse("cargoverse:decal_food"),decoded.transport().decal());
        json.addProperty("decal","cargoverse:decal_raw_resource");
        assertNotEquals(decoded.transport(),cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition.fromJson(
            ResourceLocation.parse("minecraft:solid/iron_ingot"),json).snapshot());
    }
    private static final ItemCargoIdentity IRON = new ItemCargoIdentity(ResourceLocation.parse("minecraft:iron_ingot"), new CompoundTag());
    private static final ItemCargoIdentity COPPER = new ItemCargoIdentity(ResourceLocation.parse("minecraft:copper_ingot"), new CompoundTag());
    private static final CargoContainerSnapshot CONTAINER = new CargoContainerSnapshot("Test", "", "test:box", "",
        "S", 1, 100, 5, List.of("solid"), List.of(), "", 0);

    private static ItemTransportSnapshot profile(double mass, boolean timed) {
        var json = JsonParser.parseString("""
            {"schema_version":2,"admission_policy":"standard","cargo_class":"solid","unit_mass":2,"transport_requirements":[]}
            """).getAsJsonObject();
        json.addProperty("unit_mass", mass);
        if (timed) json.add("transport_requirements", JsonParser.parseString("""
            [{"id":"cargoverse:time_limit","protection_ticks":100,"loss_interval_ticks":20,"loss_count":10}]
            """));
        return ItemTransportProfile.fromSnapshot(ResourceLocation.parse("test:metal"), json).snapshot();
    }

    @Test void explicitClassControlsCompatibilityAndIntegerCapacity() {
        var transport = profile(2, false);
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 100), transport, CONTAINER, 0);
        assertEquals(200, load.cargoMass());
        assertTrue(CONTAINER.supports(transport));
        assertEquals(100, CONTAINER.capacityFor(transport));
        assertThrows(IllegalArgumentException.class,
            () -> ItemCargoLoad.load(new ItemCargoPayload(IRON, 101), transport, CONTAINER, 0));
        var profiled = new CargoContainerSnapshot("", "", "", "", "S", 1, 100, 5,
            List.of("solid"), List.of(new CargoClassCapacitySnapshot("solid", 75)), "", 0);
        assertEquals(75, profiled.capacityFor(transport));
        assertEquals(0, CargoContainerSnapshot.EMPTY.capacityFor(transport));
    }

    @Test void fixedLossImmediatelyChangesCountAndMass() {
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 100), profile(2, false), CONTAINER, 0);
        var damaged = load.damage(10).load().orElseThrow().damage(10).load().orElseThrow();
        assertEquals(80, damaged.payload().count());
        assertEquals(160, damaged.cargoMass());
        assertEquals(5, CONTAINER.emptyMass());
        assertTrue(damaged.damage(100).load().isEmpty());
    }
    @Test void zeroMassCargoStillConsumesCapacityAndLosesItemsNormally() {
        var zero = profile(0, false);
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 100), zero, CONTAINER, 0);
        assertEquals(0, load.cargoMass());
        assertEquals(100, load.payload().count());
        assertEquals(5, CONTAINER.emptyMass());
        assertThrows(IllegalArgumentException.class,
            () -> load.append(new ItemCargoPayload(IRON, 1), zero, CONTAINER, 1));
        var damaged = load.damage(10).load().orElseThrow();
        assertEquals(90, damaged.payload().count());
        assertEquals(0, damaged.cargoMass());
        assertEquals(10, damaged.withdraw(10, 2).output().count());
        assertThrows(IllegalArgumentException.class,
            () -> damaged.append(new ItemCargoPayload(IRON, 1), profile(0.1, false), CONTAINER, 2));
    }

    @Test void reloadAndVariantMismatchCannotChangeLoadedRules() {
        var transport = profile(2, false);
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 50), transport, CONTAINER, 0);
        assertThrows(IllegalArgumentException.class,
            () -> load.append(new ItemCargoPayload(IRON, 1), profile(5, false), CONTAINER, 0));
        assertThrows(IllegalArgumentException.class,
            () -> load.append(new ItemCargoPayload(COPPER, 1), transport, CONTAINER, 0));
        assertEquals(100, load.cargoMass());
    }

    @Test void timedAppendSettlesThenRefreshesAndPartialWithdrawalDoesNot() {
        var transport = profile(2, true);
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 100), transport, CONTAINER, 0);
        var appended = load.append(new ItemCargoPayload(IRON, 5), transport, CONTAINER, 140);
        assertEquals(20, appended.lostItems());
        var refreshed = appended.load().orElseThrow();
        assertEquals(85, refreshed.payload().count());
        var taken = refreshed.withdraw(5, 200);
        assertEquals(5, taken.output().count());
        assertEquals(80, taken.remaining().orElseThrow().payload().count());
        assertEquals(140, taken.remaining().orElseThrow().clock().refreshedAt());
        assertEquals(70, taken.remaining().orElseThrow().settle(260).load().orElseThrow().payload().count());
    }

    @Test void noExtraRoundingDamageAtTransferAndEmptyHasNoClock() {
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 3), profile(2, false), CONTAINER, 0);
        var result = load.withdraw(3, 100_000);
        assertEquals(3, result.output().count());
        assertEquals(0, result.lostItems());
        assertTrue(result.remaining().isEmpty());
        var timed = ItemCargoLoad.load(new ItemCargoPayload(IRON, 3), profile(2, true), CONTAINER, 0);
        assertTrue(timed.settle(120).load().isEmpty());
    }

    @Test void newLoadEnvelopeRestoresFrozenRulesAndClockTogether() {
        var loaded = ItemCargoLoad.load(new ItemCargoPayload(IRON, 100), profile(2, true), CONTAINER, 0)
            .settle(120).load().orElseThrow();
        var encoded = ItemCargoLoadCodec.encode(loaded);
        var decoded = ItemCargoLoadCodec.decodeEnvelope(encoded);
        assertEquals(loaded, decoded);
        assertEquals(80, decoded.settle(140).load().orElseThrow().payload().count());
        encoded.remove("Clock");
        assertThrows(IllegalArgumentException.class, () -> ItemCargoLoadCodec.decodeEnvelope(encoded));
        var mismatched = ItemCargoLoadCodec.encode(loaded);
        mismatched.getCompound("Clock").putInt("AmountPerInterval", 999);
        assertThrows(IllegalArgumentException.class, () -> ItemCargoLoadCodec.decodeEnvelope(mismatched));
    }
}
