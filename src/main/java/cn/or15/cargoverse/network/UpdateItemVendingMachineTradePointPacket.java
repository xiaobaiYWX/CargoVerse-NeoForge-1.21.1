package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.ItemVendingMachineBlockEntity;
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

/** Applies one administrator-authorized item vending machine UUID binding. */
public record UpdateItemVendingMachineTradePointPacket(
    BlockPos pos, String tradePointId
) implements CustomPacketPayload {
    public static final Type<UpdateItemVendingMachineTradePointPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_item_vending_machine_trade_point"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateItemVendingMachineTradePointPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateItemVendingMachineTradePointPacket::decode);

    public UpdateItemVendingMachineTradePointPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
    }

    @Override
    public Type<UpdateItemVendingMachineTradePointPacket> type() {
        return TYPE;
    }

    private static void encode(UpdateItemVendingMachineTradePointPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
    }

    private static UpdateItemVendingMachineTradePointPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdateItemVendingMachineTradePointPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH));
    }

    public static void handle(UpdateItemVendingMachineTradePointPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) {
                return;
            }
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof ItemVendingMachineBlockEntity machine) {
                machine.setTradePointId(packet.tradePointId);
                player.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable(
                        "message.cargoverse.item_vending_machine.bound",
                        machine.tradePointId()), true);
            }
        });
    }
}
