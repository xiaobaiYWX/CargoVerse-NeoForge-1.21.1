package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies an administrator-authorized locator origin and range. */
public record UpdateCargoLocatorConfigPacket(
    BlockPos pos, int offsetX, int offsetY, int offsetZ,
    int widthX, int widthY, int widthZ
) implements CustomPacketPayload {
    public static final Type<UpdateCargoLocatorConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_cargo_locator_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateCargoLocatorConfigPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateCargoLocatorConfigPacket::decode);

    public UpdateCargoLocatorConfigPacket {
        pos = pos.immutable();
        offsetX = Math.clamp(offsetX, -64, 64);
        offsetY = Math.clamp(offsetY, -64, 64);
        offsetZ = Math.clamp(offsetZ, -64, 64);
        widthX = Math.clamp(widthX, 1, CargoLocatorBlockEntity.MAX_RANGE);
        widthY = Math.clamp(widthY, 1, CargoLocatorBlockEntity.MAX_RANGE);
        widthZ = Math.clamp(widthZ, 1, CargoLocatorBlockEntity.MAX_RANGE);
    }

    @Override
    public Type<UpdateCargoLocatorConfigPacket> type() { return TYPE; }

    private static void encode(UpdateCargoLocatorConfigPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeInt(packet.offsetX); buffer.writeInt(packet.offsetY);
        buffer.writeInt(packet.offsetZ); buffer.writeInt(packet.widthX);
        buffer.writeInt(packet.widthY); buffer.writeInt(packet.widthZ);
    }

    private static UpdateCargoLocatorConfigPacket decode(FriendlyByteBuf buffer) {
        return new UpdateCargoLocatorConfigPacket(buffer.readBlockPos(),
            buffer.readInt(), buffer.readInt(), buffer.readInt(),
            buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    public static void handle(UpdateCargoLocatorConfigPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) {
                return;
            }
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof CargoLocatorBlockEntity point) {
                point.setConfiguration(packet.offsetX, packet.offsetY,
                    packet.offsetZ, packet.widthX, packet.widthY, packet.widthZ);
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.cargo_locator.saved", point.locatorId()),
                    true);
            }
        });
    }
}
