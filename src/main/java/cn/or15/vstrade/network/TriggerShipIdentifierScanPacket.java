package cn.or15.vstrade.network;

import cn.or15.vstrade.block.ShipIdentifierBlock;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TriggerShipIdentifierScanPacket(BlockPos pos) {
    public static void encode(TriggerShipIdentifierScanPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
    }

    public static TriggerShipIdentifierScanPacket decode(FriendlyByteBuf buf) {
        return new TriggerShipIdentifierScanPacket(buf.readBlockPos());
    }

    public static void handle(TriggerShipIdentifierScanPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() == null) {
                return;
            }
            ServerLevel level = context.getSender().serverLevel();
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                sensor.scanNearbyShips(level);
                sensor.markUpdated();
                ShipIdentifierBlock.openMenu(context.getSender(), sensor);
            }
        });
        context.setPacketHandled(true);
    }
}
