package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy;
import cn.or15.cargoverse.cargo.transport.ItemTransportMassTier;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.LinkedHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Bounded classification metadata only, never authority for loading or trading. */
public record ItemCargoClassificationsPacket(ItemCargoClassifications classifications, boolean first, boolean last)
    implements CustomPacketPayload {
    public static final int CHUNK_SIZE = 256;
    public static final Type<ItemCargoClassificationsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "item_cargo_classifications"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemCargoClassificationsPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> packet.encode(buf), ItemCargoClassificationsPacket::decode);

    public ItemCargoClassificationsPacket {
        if (classifications.overrides().size() > CHUNK_SIZE)
            throw new IllegalArgumentException("Classification chunk too large");
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(first);
        buf.writeBoolean(last);
        buf.writeUtf(classifications.defaultClass().id(), 64);
        buf.writeVarInt(classifications.overrides().size());
        classifications.overrides().forEach((item, type) -> {
            buf.writeUtf(item.toString(), ItemCargoClassifications.MAX_ID_LENGTH);
            buf.writeUtf(type.id(), 64);
            var detail = classifications.details().get(item);
            buf.writeBoolean(detail != null);
            if (detail != null) {
                buf.writeUtf(detail.admission().id(), 32);
                buf.writeVarInt(detail.traits());
                buf.writeByte(detail.massTier().ordinal());
            }
        });
    }

    static ItemCargoClassificationsPacket decode(FriendlyByteBuf buf) {
        boolean first = buf.readBoolean(), last = buf.readBoolean();
        CargoClass fallback = readClass(buf);
        int count = buf.readVarInt();
        if (count < 0 || count > CHUNK_SIZE) throw new IllegalArgumentException("Invalid classification count");
        var entries = new LinkedHashMap<ResourceLocation, CargoClass>();
        var details = new LinkedHashMap<ResourceLocation, ItemCargoClassifications.Detail>();
        for (int i = 0; i < count; i++) {
            var item = ResourceLocation.parse(buf.readUtf(ItemCargoClassifications.MAX_ID_LENGTH));
            if (entries.put(item, readClass(buf)) != null) throw new IllegalArgumentException("Duplicate classification item");
            if (buf.readBoolean()) details.put(item, new ItemCargoClassifications.Detail(
                ItemAdmissionPolicy.require(buf.readUtf(32)), buf.readVarInt(),
                ItemTransportMassTier.byNetworkId(buf.readUnsignedByte())));
        }
        return new ItemCargoClassificationsPacket(new ItemCargoClassifications(fallback, entries, details), first, last);
    }

    private static CargoClass readClass(FriendlyByteBuf buf) {
        return CargoClass.require(buf.readUtf(64));
    }

    @Override public Type<ItemCargoClassificationsPacket> type() { return TYPE; }

    public static void handle(ItemCargoClassificationsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncItemCargoClassifications(packet));
    }
}
