package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-timed hold protocol for permanently clearing a player warehouse. */
public record ClearPlayerWarehousePacket(BlockPos pos, Action action)
    implements CustomPacketPayload {
    public static final long HOLD_MILLIS = 5_000L;
    public static final Type<ClearPlayerWarehousePacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "clear_player_warehouse"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        ClearPlayerWarehousePacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            ClearPlayerWarehousePacket::decode);

    public ClearPlayerWarehousePacket {
        pos = pos.immutable();
        action = action == null ? Action.CANCEL : action;
    }

    @Override public Type<ClearPlayerWarehousePacket> type() { return TYPE; }

    private static void encode(ClearPlayerWarehousePacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeEnum(packet.action);
    }

    private static ClearPlayerWarehousePacket decode(FriendlyByteBuf buffer) {
        return new ClearPlayerWarehousePacket(buffer.readBlockPos(),
            buffer.readEnum(Action.class));
    }

    public static void handle(ClearPlayerWarehousePacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof PlayerTradeInventoryMenu menu)
                || !menu.blockPos().equals(packet.pos)
                || !ServerPacketValidation.loaded(player, packet.pos)) return;
            switch (packet.action) {
                case START -> menu.startWarehouseClear(player);
                case CANCEL -> menu.cancelWarehouseClear();
                case CONFIRM -> menu.confirmWarehouseClear(player);
            }
        });
    }

    public enum Action { START, CANCEL, CONFIRM }
}
