package cn.or15.cargoverse.cargo.item;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ItemCargoPayloadTest {
    private static ItemCargoIdentity identity(String item) {
        return new ItemCargoIdentity(ResourceLocation.parse(item), new CompoundTag());
    }

    @Test void ordinaryItemIdsNeedNoClassPrefix() {
        assertEquals("minecraft:iron_ingot", identity("minecraft:iron_ingot").itemId().toString());
        assertEquals("addon:folder/part", identity("addon:folder/part").itemId().toString());
        assertThrows(IllegalArgumentException.class, () -> identity("minecraft:air"));
    }

    @Test void componentsAreDefensivelyCopiedAndArePartOfIdentity() {
        CompoundTag components = new CompoundTag();
        components.putInt("minecraft:damage", 7);
        var identity = new ItemCargoIdentity(ResourceLocation.parse("minecraft:iron_sword"), components);
        components.putInt("minecraft:damage", 8);
        CompoundTag returned = identity.components();
        returned.putInt("minecraft:damage", 9);
        assertEquals(7, identity.components().getInt("minecraft:damage"));
        assertNotEquals(identity, identity("minecraft:iron_sword"));
        assertEquals(identity, new ItemCargoIdentity(identity.itemId(), identity.components()));
        assertEquals(identity.hashCode(), new ItemCargoIdentity(identity.itemId(), identity.components()).hashCode());
    }

    @Test void componentOrderDoesNotMakeAnotherVariant() {
        CompoundTag left = new CompoundTag();
        left.putInt("a", 1); left.putInt("b", 2);
        CompoundTag right = new CompoundTag();
        right.putInt("b", 2); right.putInt("a", 1);
        assertEquals(new ItemCargoIdentity(ResourceLocation.parse("test:item"), left),
            new ItemCargoIdentity(ResourceLocation.parse("test:item"), right));
    }

    @Test void rejectsOversizedComponentsInsteadOfTruncatingThem() {
        CompoundTag components = new CompoundTag();
        components.putByteArray("test:data", new byte[ItemCargoIdentity.MAX_COMPONENT_BYTES]);
        assertThrows(IllegalArgumentException.class,
            () -> new ItemCargoIdentity(ResourceLocation.parse("test:item"), components));
    }

    @Test void integerCountIsNotLimitedToAStack() {
        var payload = new ItemCargoPayload(identity("minecraft:iron_ingot"), 5_000);
        assertEquals(5_000, payload.count());
        assertEquals(4_936, payload.remove(64).orElseThrow().count());
        assertTrue(payload.remove(5_000).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> payload.remove(5_001));
        assertThrows(IllegalArgumentException.class, () -> payload.remove(-1));
        assertThrows(IllegalArgumentException.class, () -> new ItemCargoPayload(payload.identity(), 0));
    }

    @Test void appendRequiresExactVariantAndRejectsOverflow() {
        var payload = new ItemCargoPayload(identity("minecraft:iron_ingot"), 100);
        assertEquals(110, payload.append(new ItemCargoPayload(payload.identity(), 10)).count());
        assertThrows(IllegalArgumentException.class,
            () -> payload.append(new ItemCargoPayload(identity("minecraft:copper_ingot"), 10)));
        CompoundTag named = new CompoundTag(); named.putString("minecraft:custom_name", "\"Named\"");
        assertThrows(IllegalArgumentException.class, () -> payload.append(new ItemCargoPayload(
            new ItemCargoIdentity(payload.identity().itemId(), named), 10)));
        assertThrows(ArithmeticException.class, () -> new ItemCargoPayload(payload.identity(), Integer.MAX_VALUE)
            .append(new ItemCargoPayload(payload.identity(), 1)));
    }

    @Test void fixedDamageIsNotAPercentageAndNeverChangesTheInput() {
        var payload = new ItemCargoPayload(identity("minecraft:glass"), 100);
        var damaged = payload.damage(10).orElseThrow().damage(10).orElseThrow();
        assertEquals(80, damaged.count());
        assertEquals(100, payload.count());
        assertEquals(payload.identity(), damaged.identity());
        assertTrue(damaged.damage(Integer.MAX_VALUE).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> damaged.damage(-1));
    }

    @Test void newEnvelopeRoundTripsExactComponentsAndCountWithoutRegistries() {
        CompoundTag components = new CompoundTag(); components.putInt("minecraft:damage", 12);
        var payload = new ItemCargoPayload(new ItemCargoIdentity(ResourceLocation.parse("test:tool"), components), 17);
        assertEquals(payload, ItemCargoPayloadCodec.decodeEnvelope(ItemCargoPayloadCodec.encode(payload)));
    }

    @Test void rejectsWrongTypeVersionAndMalformedCountsRatherThanProducingAnEmptyLoad() {
        var valid = ItemCargoPayloadCodec.encode(new ItemCargoPayload(identity("test:item"), 5));
        for (String field : new String[]{"Version", "Type", "Count", "Item", "Components"}) {
            var missing = valid.copy(); missing.remove(field);
            assertThrows(IllegalArgumentException.class, () -> ItemCargoPayloadCodec.decodeEnvelope(missing), field);
        }
        var otherType = valid.copy(); otherType.putString("Type", "fluid");
        assertThrows(IllegalArgumentException.class, () -> ItemCargoPayloadCodec.decodeEnvelope(otherType));
        var old = valid.copy(); old.putInt("Version", 0);
        assertThrows(IllegalArgumentException.class, () -> ItemCargoPayloadCodec.decodeEnvelope(old));
        var zero = valid.copy(); zero.putInt("Count", 0);
        assertThrows(IllegalArgumentException.class, () -> ItemCargoPayloadCodec.decodeEnvelope(zero));
        var decimal = valid.copy(); decimal.putDouble("Count", 1.5);
        assertThrows(IllegalArgumentException.class, () -> ItemCargoPayloadCodec.decodeEnvelope(decimal));
    }
}
