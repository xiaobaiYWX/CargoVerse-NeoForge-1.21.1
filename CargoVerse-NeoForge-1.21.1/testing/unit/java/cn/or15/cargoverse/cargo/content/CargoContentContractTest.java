package cn.or15.cargoverse.cargo.content;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;
import cn.or15.cargoverse.cargo.transport.model.*;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoContentContractTest {
    /** Test-only native content; not registered as a production fluid implementation. */
    private record NativeIdentity(CargoKind kind, ResourceLocation key) implements CargoIdentity {}
    private record NativeContent(int amount, CargoKind kind) implements CargoContent {
        public CargoIdentity identity() { return new NativeIdentity(kind, ResourceLocation.parse("test:water")); }
        public CargoMeasure measure() { return CargoMeasure.LIQUID; }
        public CargoTransportRules transport() { return RULES; }
        public TransportSession session() { return TransportSession.draft(TransportProperties.NONE); }
        public CargoContent withSession(TransportSession session) { return this; }
        public double cargoMass() { return measure().massFor(amount, 1); }
        public Component displayName() { return Component.literal("Test water"); }
        public int capacityIn(CargoContainerSnapshot container) { return 5000; }
        public CargoContent settled(long time) { return this; }
        public CargoContent removeAmount(int count) {
            if (count < 0 || count > amount) throw new IllegalArgumentException();
            return count == amount ? null : new NativeContent(amount - count, kind);
        }
    }
    private static final CargoTransportRules RULES = new CargoTransportRules() {
        public CargoClass cargoClass() { return CargoClass.LIQUID; }
        public ResourceLocation decal() { return ResourceLocation.parse("test:liquid"); }
        public TransportProperties properties() { return TransportProperties.NONE; }
        public double unitMass() { return .001; }
        public double massFor(int amount) { return CargoMeasure.LIQUID.massFor(amount, 1); }
        public String affixIdsRaw() { return ""; }
        public String affixDefinitionsJson() { return "[]"; }
    };
    private CargoLoad load() { return new CargoLoad(new NativeContent(1300, CargoKind.LIQUID), new CompoundTag(), 130, "active", "", 0); }

    @Test void assetEnvelopeAndProportionalCostDoNotDependOnItemPayloads() {
        var original = load();
        assertEquals(1.3, original.cargoMass(), 1e-12);
        assertEquals(Component.literal("Test water"), original.displayName());
        var left = CargoLoadMutation.remove(original, 300);
        assertEquals(1000, left.units()); assertEquals(100, left.acquisitionCost());
        assertEquals(original.identity(), left.identity());
        assertEquals(1, left.cargoMass());
        assertTrue(CargoLoadMutation.remove(left, 1000).isEmpty());
    }
    @Test void replacementCannotGrowOrChangeNativeRepresentation() {
        assertThrows(IllegalArgumentException.class, () -> load().withContent(new NativeContent(1400, CargoKind.LIQUID)));
        assertThrows(IllegalArgumentException.class, () -> load().withContent(new NativeContent(1000, CargoKind.LIVING)));
    }
    @Test void unregisteredNativeContentNeverFallsBackToItemPackingOrSerialization() {
        assertThrows(IllegalArgumentException.class, () -> ItemCargoLoads.require(load()));
        assertThrows(IllegalArgumentException.class, () -> CargoContentCodec.encode(load().content()));
    }
}
