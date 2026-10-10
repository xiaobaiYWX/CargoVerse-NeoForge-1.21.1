package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.locator.CargoLocatorId;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies one admin-authorized production terminal UUID binding. */
public record UpdateProductionLineTerminalTradePointPacket(BlockPos pos,
                                                            String tradePointId,
                                                            String locatorBindings)
    implements CustomPacketPayload {
    public static final Type<UpdateProductionLineTerminalTradePointPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_production_line_terminal_trade_point"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateProductionLineTerminalTradePointPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateProductionLineTerminalTradePointPacket::decode);

    public UpdateProductionLineTerminalTradePointPacket {
        tradePointId = TradePointIds.normalize(tradePointId);
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }

    @Override
    public Type<UpdateProductionLineTerminalTradePointPacket> type() {
        return TYPE;
    }

    private static void encode(UpdateProductionLineTerminalTradePointPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings, CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }

    private static UpdateProductionLineTerminalTradePointPacket decode(FriendlyByteBuf buffer) {
        return new UpdateProductionLineTerminalTradePointPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }

    public static void handle(UpdateProductionLineTerminalTradePointPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) return;
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof ProductionLineTerminalBlockEntity terminal) {
                terminal.setConfiguration(packet.tradePointId,
                    packet.locatorBindings);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.cargoverse.production_line_terminal.bound",
                    terminal.tradePointId()), true);
            }
        });
    }
}
