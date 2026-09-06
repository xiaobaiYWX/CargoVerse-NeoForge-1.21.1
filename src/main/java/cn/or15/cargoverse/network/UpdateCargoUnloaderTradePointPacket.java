package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.locator.CargoLocatorId;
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

/** Applies unloader trade-point and unloading-locator bindings. */
public record UpdateCargoUnloaderTradePointPacket(
    BlockPos pos, String tradePointId, String locatorBindings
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
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }

    @Override public Type<UpdateCargoUnloaderTradePointPacket> type() { return TYPE; }

    private static void encode(UpdateCargoUnloaderTradePointPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings,
            CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }

    private static UpdateCargoUnloaderTradePointPacket decode(FriendlyByteBuf buffer) {
        return new UpdateCargoUnloaderTradePointPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }

    public static void handle(UpdateCargoUnloaderTradePointPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) return;
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof CargoUnloaderBlockEntity unloader) {
                unloader.setTerminalConfig(packet.tradePointId,
                    packet.locatorBindings);
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.cargo_unloader.bound",
                    unloader.getTradePointId()), true);
            }
        });
    }
}
