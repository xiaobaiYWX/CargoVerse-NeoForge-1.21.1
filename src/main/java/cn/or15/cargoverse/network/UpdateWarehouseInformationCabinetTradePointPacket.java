package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies one administrator-authorized warehouse cabinet UUID binding. */
public record UpdateWarehouseInformationCabinetTradePointPacket(
    BlockPos pos, String tradePointId
) implements CustomPacketPayload {
    public static final Type<UpdateWarehouseInformationCabinetTradePointPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_warehouse_information_cabinet_trade_point"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateWarehouseInformationCabinetTradePointPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateWarehouseInformationCabinetTradePointPacket::decode);

    public UpdateWarehouseInformationCabinetTradePointPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
    }

    @Override
    public Type<UpdateWarehouseInformationCabinetTradePointPacket> type() {
        return TYPE;
    }

    private static void encode(UpdateWarehouseInformationCabinetTradePointPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
    }

    private static UpdateWarehouseInformationCabinetTradePointPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdateWarehouseInformationCabinetTradePointPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH));
    }

    public static void handle(UpdateWarehouseInformationCabinetTradePointPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) return;
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof WarehouseInformationCabinetBlockEntity cabinet) {
                cabinet.setTradePointId(packet.tradePointId);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.cargoverse.warehouse_information_cabinet.bound",
                    cabinet.tradePointId()), true);
            }
        });
    }
}
