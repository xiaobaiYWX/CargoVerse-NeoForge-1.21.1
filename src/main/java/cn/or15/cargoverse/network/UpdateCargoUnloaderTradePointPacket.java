package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies administrator-authorized cargo-unloader scan settings. */
public record UpdateCargoUnloaderTradePointPacket(
    BlockPos pos, String tradePointId,
    int scanOffsetX, int scanOffsetY, int scanOffsetZ,
    int scanWidthX, int scanWidthY, int scanWidthZ
) implements CustomPacketPayload {
    public static final Type<UpdateCargoUnloaderTradePointPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_cargo_unloader_trade_point"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateCargoUnloaderTradePointPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateCargoUnloaderTradePointPacket::decode);

    public UpdateCargoUnloaderTradePointPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
    }

    @Override
    public Type<UpdateCargoUnloaderTradePointPacket> type() { return TYPE; }

    private static void encode(UpdateCargoUnloaderTradePointPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeInt(packet.scanOffsetX);
        buffer.writeInt(packet.scanOffsetY);
        buffer.writeInt(packet.scanOffsetZ);
        buffer.writeInt(packet.scanWidthX);
        buffer.writeInt(packet.scanWidthY);
        buffer.writeInt(packet.scanWidthZ);
    }

    private static UpdateCargoUnloaderTradePointPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdateCargoUnloaderTradePointPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH), buffer.readInt(),
            buffer.readInt(), buffer.readInt(), buffer.readInt(),
            buffer.readInt(), buffer.readInt());
    }

    public static void handle(UpdateCargoUnloaderTradePointPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) {
                return;
            }
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof CargoUnloaderBlockEntity unloader) {
                unloader.setTradeConfig(player.serverLevel(),
                    packet.tradePointId, packet.scanOffsetX,
                    packet.scanOffsetY, packet.scanOffsetZ,
                    packet.scanWidthX, packet.scanWidthY, packet.scanWidthZ);
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.cargo_unloader.bound",
                    unloader.getTradePointId()), true);
            }
        });
    }
}
