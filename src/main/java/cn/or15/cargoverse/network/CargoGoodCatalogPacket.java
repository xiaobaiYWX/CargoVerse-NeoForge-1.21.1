package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.data.CargoGoodCatalog;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashMap;
import java.util.Map;

/** Presentation metadata only; clients never gain authority over good definitions. */
public record CargoGoodCatalogPacket(Map<String, String> names, boolean first, boolean last)
    implements CustomPacketPayload {
    public static final int CHUNK_SIZE = 128;
    public static final Type<CargoGoodCatalogPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "cargo_good_catalog"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CargoGoodCatalogPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> packet.encode(buf), CargoGoodCatalogPacket::decode);

    public CargoGoodCatalogPacket {
        names = Map.copyOf(names);
        if (names.size() > CHUNK_SIZE) throw new IllegalArgumentException("Cargo catalog chunk too large");
    }

    private void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(first);
        buf.writeBoolean(last);
        buf.writeVarInt(names.size());
        names.forEach((id, name) -> {
            buf.writeUtf(id, CargoGoodCatalog.MAX_TEXT_LENGTH);
            buf.writeUtf(name, CargoGoodCatalog.MAX_TEXT_LENGTH);
        });
    }

    private static CargoGoodCatalogPacket decode(FriendlyByteBuf buf) {
        boolean first = buf.readBoolean(), last = buf.readBoolean();
        int count = buf.readVarInt();
        if (count < 0 || count > CHUNK_SIZE) throw new IllegalArgumentException("Invalid catalog chunk count");
        Map<String, String> names = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) names.put(buf.readUtf(CargoGoodCatalog.MAX_TEXT_LENGTH),
            buf.readUtf(CargoGoodCatalog.MAX_TEXT_LENGTH));
        return new CargoGoodCatalogPacket(names, first, last);
    }

    @Override public Type<CargoGoodCatalogPacket> type() { return TYPE; }
    public static void handle(CargoGoodCatalogPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncCargoGoodCatalog(packet));
    }
}
