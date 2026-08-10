package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.ShipIdentifierBlock;
import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TriggerShipIdentifierScanPacket(BlockPos pos) implements CustomPacketPayload {
    public static final Type<TriggerShipIdentifierScanPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_sell_terminal_scan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerShipIdentifierScanPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerShipIdentifierScanPacket::decode);

    @Override
    public Type<TriggerShipIdentifierScanPacket> type() {
        return TYPE;
    }

    public static void encode(TriggerShipIdentifierScanPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
    }

    public static TriggerShipIdentifierScanPacket decode(FriendlyByteBuf buf) {
        return new TriggerShipIdentifierScanPacket(buf.readBlockPos());
    }

    public static void handle(TriggerShipIdentifierScanPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), ShipIdentifierMenu.class)) return;
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                sensor.scanNearbyShips(level);
                sensor.markUpdated();
                ShipIdentifierBlock.openMenu(player, sensor);
            }
        });
    }
}

