package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.trade.TradePointIds;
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

/** Saves the administrator configuration of a cargo manufacturing platform. */
public record UpdateCargoManufacturingPlatformConfigPacket(
    BlockPos pos, String tradePointId,
    int spawnOffsetX, int spawnOffsetY, int spawnOffsetZ
) implements CustomPacketPayload {
    public static final Type<UpdateCargoManufacturingPlatformConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_cargo_manufacturing_platform_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateCargoManufacturingPlatformConfigPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> encode(packet, buffer),
            UpdateCargoManufacturingPlatformConfigPacket::decode);

    public UpdateCargoManufacturingPlatformConfigPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
        spawnOffsetX = clamp(spawnOffsetX);
        spawnOffsetY = clamp(spawnOffsetY);
        spawnOffsetZ = clamp(spawnOffsetZ);
    }

    @Override
    public Type<UpdateCargoManufacturingPlatformConfigPacket> type() {
        return TYPE;
    }

    private static void encode(
        UpdateCargoManufacturingPlatformConfigPacket packet,
        FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeInt(packet.spawnOffsetX);
        buffer.writeInt(packet.spawnOffsetY);
        buffer.writeInt(packet.spawnOffsetZ);
    }

    private static UpdateCargoManufacturingPlatformConfigPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdateCargoManufacturingPlatformConfigPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readInt(), buffer.readInt(), buffer.readInt());
    }

    public static void handle(UpdateCargoManufacturingPlatformConfigPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) {
                return;
            }
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof CargoManufacturingPlatformBlockEntity platform) {
                platform.setTerminalConfig(packet.tradePointId,
                    packet.spawnOffsetX, packet.spawnOffsetY,
                    packet.spawnOffsetZ);
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.cargo_manufacturing_platform.bound",
                    platform.getTradePointId()), true);
            }
        });
    }

    private static int clamp(int value) {
        return Math.max(-64, Math.min(64, value));
    }
}
