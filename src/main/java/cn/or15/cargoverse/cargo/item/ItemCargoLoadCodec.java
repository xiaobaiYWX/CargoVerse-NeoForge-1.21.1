package cn.or15.cargoverse.cargo.item;

import cn.or15.cargoverse.cargo.transport.ItemTransportProfile;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** Persists exact items, frozen transport rules and settled time in one new-format envelope. */
public final class ItemCargoLoadCodec {
    public static final int FORMAT_VERSION = 5;
    private static final int STACK_MASS_VERSION = 4;
    private ItemCargoLoadCodec() {}

    public static CompoundTag encode(ItemCargoLoad load) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", load.transport().legacyStackMass() ? STACK_MASS_VERSION : FORMAT_VERSION);
        tag.putInt("StackSize", load.measure().transferStep());
        tag.put("Payload", ItemCargoPayloadCodec.encode(load.payload()));
        JsonObject rules = new JsonObject();
        rules.addProperty("schema_version", load.transport().schemaVersion());
        if (load.transport().schemaVersion() >= 2) rules.addProperty("admission_policy", load.transport().admissionPolicy().id());
        if (load.transport().schemaVersion() >= 3) rules.addProperty("decal", load.transport().decal().toString());
        rules.addProperty("cargo_class", load.transport().cargoClass().id());
        rules.addProperty("unit_mass", load.transport().unitMass());
        rules.add("transport_requirements", load.transport().requirements());
        rules.add("transport", cn.or15.cargoverse.cargo.transport.model.TransportJson.writeProperties(load.transport().properties()));
        tag.putString("Profile", load.transport().profileId().toString());
        tag.putString("Transport", rules.toString());
        cn.or15.cargoverse.cargo.transport.TransportSessionCodec.write(tag,load.session());
        return tag;
    }

    public static DecodeResult decode(CompoundTag tag, HolderLookup.Provider registries) {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(registries, "registries");
        try {
            var load = decodeEnvelope(tag);
            load.payload().identity().restore(registries);
            return new Resolved(load);
        } catch (RuntimeException exception) {
            return new Quarantined(tag, exception.getMessage() == null
                ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    static ItemCargoLoad decodeEnvelope(CompoundTag tag) {
        if(!java.util.Set.of("Version","StackSize","Payload","Profile","Transport","TransportSession").equals(tag.getAllKeys()))
            throw new IllegalArgumentException("Unknown item cargo load fields");
        int version = tag.getInt("Version");
        if (!tag.contains("Version", Tag.TAG_INT) || (version != FORMAT_VERSION && version != STACK_MASS_VERSION)
            || !tag.contains("Payload", Tag.TAG_COMPOUND) || !tag.contains("Profile", Tag.TAG_STRING)
            || !tag.getString("Profile").contains(":") || !tag.contains("Transport", Tag.TAG_STRING)) {
            throw new IllegalArgumentException("Unsupported or incomplete item cargo load");
        }
        String rules = tag.getString("Transport");
        if (rules.length() > 65_536) throw new IllegalArgumentException("Oversized transport snapshot");
        var transport = ItemTransportProfile.fromSnapshot(ResourceLocation.parse(tag.getString("Profile")),
            JsonParser.parseString(rules).getAsJsonObject()).snapshot().withStackSize(tag.getInt("StackSize"));
        if (version == STACK_MASS_VERSION) transport = transport.withLegacyStackMass();
        return new ItemCargoLoad(ItemCargoPayloadCodec.decodeEnvelope(tag.getCompound("Payload")), transport,
            cn.or15.cargoverse.cargo.transport.TransportSessionCodec.read(tag));
    }

    public sealed interface DecodeResult permits Resolved, Quarantined {}
    public record Resolved(ItemCargoLoad load) implements DecodeResult {}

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
