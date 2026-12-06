package cn.or15.cargoverse.cargo.item;

import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** New-format-only payload codec. Unreadable assets retain their complete original envelope. */
public final class ItemCargoPayloadCodec {
    public static final int FORMAT_VERSION = 1;

    private ItemCargoPayloadCodec() {}

    public static CompoundTag encode(ItemCargoPayload payload) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", FORMAT_VERSION);
        tag.putString("Type", "item");
        tag.putString("Item", payload.identity().itemId().toString());
        tag.put("Components", payload.identity().components());
        tag.putInt("Count", payload.count());
        return tag;
    }

    public static DecodeResult decode(CompoundTag tag, HolderLookup.Provider registries) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(registries, "registries");
        try {
            ItemCargoPayload payload = decodeEnvelope(tag);
            payload.identity().restore(registries);
            return new Resolved(payload);
        } catch (RuntimeException exception) {
            return new Quarantined(tag, exception.getMessage() == null
                ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    /** Validates structure without consulting registries; no missing-mod fallback takes place. */
    static ItemCargoPayload decodeEnvelope(CompoundTag tag) {
        if(!java.util.Set.of("Version","Type","Item","Components","Count").containsAll(tag.getAllKeys()))
            throw new IllegalArgumentException("Unknown item cargo payload fields");
        if (!tag.contains("Version", Tag.TAG_INT) || tag.getInt("Version") != FORMAT_VERSION
            || !tag.contains("Type", Tag.TAG_STRING) || !"item".equals(tag.getString("Type"))) {
            throw new IllegalArgumentException("Unsupported cargo payload format or type");
        }
        if (!tag.contains("Item", Tag.TAG_STRING) || !tag.getString("Item").contains(":")
            || !tag.contains("Components", Tag.TAG_COMPOUND) || !tag.contains("Count", Tag.TAG_INT)) {
            throw new IllegalArgumentException("Missing or invalid cargo payload fields");
        }
        return new ItemCargoPayload(new ItemCargoIdentity(ResourceLocation.parse(tag.getString("Item")),
            tag.getCompound("Components")), tag.getInt("Count"));
    }

    public sealed interface DecodeResult permits Resolved, Quarantined {}
    public record Resolved(ItemCargoPayload payload) implements DecodeResult {}

    public static final class Quarantined implements DecodeResult {
        private final CompoundTag original;
        private final String reason;

        private Quarantined(CompoundTag original, String reason) {
            this.original = original.copy();
            this.reason = reason;
        }

        public CompoundTag preservedData() { return original.copy(); }
        public String reason() { return reason; }
    }
}
