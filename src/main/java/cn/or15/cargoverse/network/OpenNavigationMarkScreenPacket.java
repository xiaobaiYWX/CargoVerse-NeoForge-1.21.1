package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the lightweight client-only naming screen with the authoritative saved value. */
public record OpenNavigationMarkScreenPacket(BlockPos pos, String name,
                                             boolean shared, boolean editable)
    implements CustomPacketPayload {
    public static final Type<OpenNavigationMarkScreenPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_navigation_mark_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenNavigationMarkScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenNavigationMarkScreenPacket::decode);

    public OpenNavigationMarkScreenPacket {
        name = NavigationMarkBlockEntity.normalizeName(name);
    }

    @Override
    public Type<OpenNavigationMarkScreenPacket> type() {
        return TYPE;
    }

    private static void encode(OpenNavigationMarkScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.name, NavigationMarkBlockEntity.MAX_NAME_LENGTH);
        buffer.writeBoolean(packet.shared);
        buffer.writeBoolean(packet.editable);
    }

    private static OpenNavigationMarkScreenPacket decode(FriendlyByteBuf buffer) {
        return new OpenNavigationMarkScreenPacket(buffer.readBlockPos(),
            buffer.readUtf(NavigationMarkBlockEntity.MAX_NAME_LENGTH),
            buffer.readBoolean(), buffer.readBoolean());
    }

    public static void handle(OpenNavigationMarkScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openNavigationMarkScreen(
            packet.pos, packet.name, packet.shared, packet.editable));
    }
}
