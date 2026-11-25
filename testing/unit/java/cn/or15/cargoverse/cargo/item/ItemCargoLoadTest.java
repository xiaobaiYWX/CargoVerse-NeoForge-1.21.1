package cn.or15.cargoverse.cargo.item;

import static org.junit.jupiter.api.Assertions.*;
import cn.or15.cargoverse.cargo.CargoClassCapacitySnapshot;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.ItemTransportProfile;
import cn.or15.cargoverse.cargo.transport.ItemTransportSnapshot;
import com.google.gson.JsonParser;
import cn.or15.cargoverse.cargo.transport.model.*;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemCargoLoadTest {
    @Test void explicitDecalSurvivesSaveAndReloadInsteadOfFollowingLatestItemRules() {
        var json=JsonParser.parseString("""
            {"schema_version":3,"form":"solid","mass_per_item":0.1,"decal":"cargoverse:decal_food",
             "admission_policy":"standard","transport_conditions":{}}
            """).getAsJsonObject();
        var rules=cn.or15.cargoverse.cargo.transport.ItemPropertyDefinition.fromJson(
            ResourceLocation.parse("minecraft:solid/iron_ingot"),json).snapshot().withStackSize(1);
        var loaded=ItemCargoLoad.load(new ItemCargoPayload(IRON,3),rules,CONTAINER,0);
        var decoded=ItemCargoLoadCodec.decodeEnvelope(ItemCargoLoadCodec.encode(loaded));
        assertEquals(loaded.payload(),decoded.payload()); assertEquals(loaded.session().paused(),decoded.session());assertEquals(ResourceLocation.parse("cargoverse:decal_food"),decoded.transport().decal());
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
        if (timed) json.add("transport", JsonParser.parseString("""
            {"aging":{"budget_ticks":100,"temperature_rates":{"breakpoints":[],"rates":[1]},
             "loss":{"interval_ticks":20,"amount":10}}}
            """));
        return ItemTransportProfile.fromSnapshot(ResourceLocation.parse("test:metal"), json).snapshot().withStackSize(1);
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

    @Test void appendAndPartialWithdrawalKeepNumericalAgeAndExposure() {
        var transport=profile(2,true);
        var draft=ItemCargoLoad.load(new ItemCargoPayload(IRON,80),transport,CONTAINER,0);
        var state=new TransportState(TransportInteriorState.UNKNOWN,90,java.util.Map.of(
            TransportState.Factor.AGING,new TransportState.ViolationTimer(10,0)),0,false,null);
        var session=new TransportSession(draft.session().rules(),draft.session().settings(),state,TransportImpactSampler.State.INITIAL);
        var original=draft.withSession(session);
        var appended=original.append(new ItemCargoPayload(IRON,5),transport,CONTAINER,140).load().orElseThrow();
        assertEquals(85,appended.amount()); assertSame(session,appended.session());
        var taken=appended.withdraw(5,100_000);
        assertEquals(80,taken.remaining().orElseThrow().amount());
        assertSame(session,taken.remaining().orElseThrow().session());
        assertEquals(0,taken.lostItems());
    }

    @Test void noExtraRoundingDamageAtTransferAndEmptyHasNoClock() {
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 3), profile(2, false), CONTAINER, 0);
        var result = load.withdraw(3, 100_000);
        assertEquals(3, result.output().count());
        assertEquals(0, result.lostItems());
        assertTrue(result.remaining().isEmpty());
        var timed = ItemCargoLoad.load(new ItemCargoPayload(IRON, 3), profile(2, true), CONTAINER, 0);
        assertEquals(3,timed.withdraw(3,Long.MAX_VALUE).output().count());
    }

    @Test void newLoadEnvelopeRestoresSessionAndRejectsMissingFutureAndLegacyFormats() {
        var loaded=ItemCargoLoad.load(new ItemCargoPayload(IRON,100),profile(2,true),CONTAINER,0);
        var session=loaded.session();
        loaded=loaded.withSession(new TransportSession(session.rules(),session.settings(),
            TransportEvaluator.initialize(session.rules(),new TransportObservation(0,"test",40.0,1.0,false,0,null,null,null,null)),session.impactSampler()));
        var encoded=ItemCargoLoadCodec.encode(loaded);
        var decoded=ItemCargoLoadCodec.decodeEnvelope(encoded);
        assertEquals(loaded.payload(),decoded.payload());
        assertEquals(loaded.transport(),decoded.transport());
        assertEquals(loaded.session().paused(),decoded.session());
        encoded.remove("TransportSession");
        assertThrows(IllegalArgumentException.class,()->ItemCargoLoadCodec.decodeEnvelope(encoded));
        var future=ItemCargoLoadCodec.encode(loaded);
        var json=JsonParser.parseString(future.getString("TransportSession")).getAsJsonObject();
        json.addProperty("format_version",99); future.putString("TransportSession",json.toString());
        assertThrows(IllegalArgumentException.class,()->ItemCargoLoadCodec.decodeEnvelope(future));
        var legacy=ItemCargoLoadCodec.encode(loaded); legacy.putInt("Version",2);
        assertThrows(IllegalArgumentException.class,()->ItemCargoLoadCodec.decodeEnvelope(legacy));
    }

    @Test void previousStackMassSnapshotsCanStillUnloadWithoutReweighingStoredItems() {
        var load = ItemCargoLoad.load(new ItemCargoPayload(IRON, 64), profile(2, false).withStackSize(64), CONTAINER, 0);
        var previousSave = ItemCargoLoadCodec.encode(load);
        previousSave.putInt("Version", 4);
        var restored = ItemCargoLoadCodec.decodeEnvelope(previousSave);
        assertEquals(128, load.cargoMass());
        assertEquals(2, restored.cargoMass());
        assertEquals(64, restored.measure().transferStep());
        assertEquals(1, restored.removeAmount(32).cargoMass());
        assertEquals(4, ItemCargoLoadCodec.encode(restored).getInt("Version"));
    }
}
