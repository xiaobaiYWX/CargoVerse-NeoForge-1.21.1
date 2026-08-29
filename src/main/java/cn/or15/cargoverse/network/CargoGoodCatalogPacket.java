package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.CargoGoodCatalog;
import cn.or15.cargoverse.cargo.data.CargoGoodPresentation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashMap;
import java.util.Map;

/** Presentation metadata only; clients never gain authority over good definitions. */
public record CargoGoodCatalogPacket(Map<String, CargoGoodPresentation> entries, boolean first, boolean last)
    implements CustomPacketPayload {
    public static final int CHUNK_SIZE = 128;
    public static final Type<CargoGoodCatalogPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "cargo_good_catalog"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoGoodCatalogPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> packet.encode(buf), CargoGoodCatalogPacket::decode);

    public CargoGoodCatalogPacket {
        entries = Map.copyOf(entries);
        if (entries.size() > CHUNK_SIZE) throw new IllegalArgumentException("Cargo catalog chunk too large");
        for (String id : entries.keySet()) {
            if (id.length() > CargoGoodCatalog.MAX_TEXT_LENGTH) {
                throw new IllegalArgumentException("Cargo catalog ID too long");
            }
        }
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(first);
        buf.writeBoolean(last);
        buf.writeVarInt(entries.size());
        entries.forEach((id, entry) -> {
            buf.writeUtf(id, CargoGoodCatalog.MAX_TEXT_LENGTH);
            buf.writeUtf(entry.displayName(), CargoGoodCatalog.MAX_TEXT_LENGTH);
            buf.writeBoolean(entry.icon() != null);
            if (entry.icon() != null) buf.writeUtf(entry.icon().toString(), CargoGoodCatalog.MAX_TEXT_LENGTH);
        });
    }

    static CargoGoodCatalogPacket decode(FriendlyByteBuf buf) {
        boolean first = buf.readBoolean(), last = buf.readBoolean();
        int count = buf.readVarInt();
        if (count < 0 || count > CHUNK_SIZE) throw new IllegalArgumentException("Invalid catalog chunk count");
        Map<String, CargoGoodPresentation> entries = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            String id = buf.readUtf(CargoGoodCatalog.MAX_TEXT_LENGTH);
            String name = buf.readUtf(CargoGoodCatalog.MAX_TEXT_LENGTH);
            ResourceLocation icon = buf.readBoolean() ? ResourceLocation.parse(buf.readUtf(CargoGoodCatalog.MAX_TEXT_LENGTH)) : null;
            if (entries.put(id, new CargoGoodPresentation(name, icon)) != null) {
                throw new IllegalArgumentException("Duplicate cargo catalog ID: " + id);
            }
        }
        return new CargoGoodCatalogPacket(entries, first, last);
    }

    @Override public Type<CargoGoodCatalogPacket> type() { return TYPE; }
    public static void handle(CargoGoodCatalogPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncCargoGoodCatalog(packet));
    }
}
