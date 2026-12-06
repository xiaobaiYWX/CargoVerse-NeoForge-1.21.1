package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog;
import cn.or15.cargoverse.cargo.data.ItemCargoPresentation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashMap;
import java.util.Map;

/** Presentation metadata only; clients never gain authority over good definitions. */
public record ItemCargoCatalogPacket(Map<String, ItemCargoPresentation> entries, boolean first, boolean last)
    implements CustomPacketPayload {
    public static final int CHUNK_SIZE = 128;
    public static final Type<ItemCargoCatalogPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "item_cargo_catalog"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemCargoCatalogPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> packet.encode(buf), ItemCargoCatalogPacket::decode);

    public ItemCargoCatalogPacket {
        entries = Map.copyOf(entries);
        if (entries.size() > CHUNK_SIZE) throw new IllegalArgumentException("Cargo catalog chunk too large");
        for (String id : entries.keySet()) {
            if (id.length() > ItemCargoPresentationCatalog.MAX_TEXT_LENGTH) {
                throw new IllegalArgumentException("Cargo catalog ID too long");
            }
        }
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(first);
        buf.writeBoolean(last);
        buf.writeVarInt(entries.size());
        entries.forEach((id, entry) -> {
            buf.writeUtf(id, ItemCargoPresentationCatalog.MAX_TEXT_LENGTH);
            buf.writeUtf(entry.displayName(), ItemCargoPresentationCatalog.MAX_TEXT_LENGTH);
            buf.writeBoolean(entry.icon() != null);
            if (entry.icon() != null) buf.writeUtf(entry.icon().toString(), ItemCargoPresentationCatalog.MAX_TEXT_LENGTH);
        });
    }

    static ItemCargoCatalogPacket decode(FriendlyByteBuf buf) {
        boolean first = buf.readBoolean(), last = buf.readBoolean();
        int count = buf.readVarInt();
        if (count < 0 || count > CHUNK_SIZE) throw new IllegalArgumentException("Invalid catalog chunk count");
        Map<String, ItemCargoPresentation> entries = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            String id = buf.readUtf(ItemCargoPresentationCatalog.MAX_TEXT_LENGTH);
            String name = buf.readUtf(ItemCargoPresentationCatalog.MAX_TEXT_LENGTH);
            ResourceLocation icon = buf.readBoolean() ? ResourceLocation.parse(buf.readUtf(ItemCargoPresentationCatalog.MAX_TEXT_LENGTH)) : null;
            if (entries.put(id, new ItemCargoPresentation(name, icon)) != null) {
                throw new IllegalArgumentException("Duplicate cargo catalog ID: " + id);
            }
        }
        return new ItemCargoCatalogPacket(entries, first, last);
    }

    @Override public Type<ItemCargoCatalogPacket> type() { return TYPE; }
    public static void handle(ItemCargoCatalogPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncCargoGoodCatalog(packet));
    }
}
