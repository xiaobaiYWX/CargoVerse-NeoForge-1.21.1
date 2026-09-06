package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.locator.CargoLocatorType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the administrator editor of a cargo locator. */
public record OpenCargoLocatorAdminScreenPacket(
    BlockPos pos, CargoLocatorType locatorType, String locatorId,
    int offsetX, int offsetY, int offsetZ,
    int widthX, int widthY, int widthZ
) implements CustomPacketPayload {
    public static final Type<OpenCargoLocatorAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_cargo_locator_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenCargoLocatorAdminScreenPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenCargoLocatorAdminScreenPacket::decode);

    public OpenCargoLocatorAdminScreenPacket {
        pos = pos.immutable();
        locatorType = locatorType == null ? CargoLocatorType.LOADING : locatorType;
        locatorId = locatorId == null ? "" : locatorId;
    }

    @Override
    public Type<OpenCargoLocatorAdminScreenPacket> type() { return TYPE; }

    private static void encode(OpenCargoLocatorAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.locatorType.idPrefix(), 16);
        buffer.writeUtf(packet.locatorId, CargoLocatorId.MAX_LENGTH);
        buffer.writeInt(packet.offsetX); buffer.writeInt(packet.offsetY);
        buffer.writeInt(packet.offsetZ); buffer.writeInt(packet.widthX);
        buffer.writeInt(packet.widthY); buffer.writeInt(packet.widthZ);
    }

    private static OpenCargoLocatorAdminScreenPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenCargoLocatorAdminScreenPacket(buffer.readBlockPos(),
            CargoLocatorType.fromSerialized(buffer.readUtf(16)),
            buffer.readUtf(CargoLocatorId.MAX_LENGTH), buffer.readInt(),
            buffer.readInt(), buffer.readInt(), buffer.readInt(),
            buffer.readInt(), buffer.readInt());
    }

    public static void handle(OpenCargoLocatorAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openCargoLocatorAdminScreen(
            packet.pos, packet.locatorType, packet.locatorId, packet.offsetX,
            packet.offsetY, packet.offsetZ, packet.widthX, packet.widthY,
            packet.widthZ));
    }
}
