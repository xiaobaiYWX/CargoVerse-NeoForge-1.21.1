package cn.or15.vstrade.network;

import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.NetworkEvent;

import java.util.function.Supplier;

public record UpdateCargoSpawnerConfigPacket(BlockPos pos,
                                             String sellTemplateId,
                                             String marketId,
                                             String taskIdsRaw,
                                             int displayCount,
                                             String weightsRaw,
                                             int spawnOffsetX,
                                             int spawnOffsetY,
                                             int spawnOffsetZ) {
    public static void encode(UpdateCargoSpawnerConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.sellTemplateId(), 128);
        buf.writeUtf(packet.marketId(), 64);
        buf.writeUtf(packet.taskIdsRaw(), 4096);
        buf.writeVarInt(packet.displayCount());
        buf.writeUtf(packet.weightsRaw(), 4096);
        buf.writeVarInt(packet.spawnOffsetX());
        buf.writeVarInt(packet.spawnOffsetY());
        buf.writeVarInt(packet.spawnOffsetZ());
    }

    public static UpdateCargoSpawnerConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateCargoSpawnerConfigPacket(
            buf.readBlockPos(),
            buf.readUtf(128),
            buf.readUtf(64),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt()
        );
    }

    public static void handle(UpdateCargoSpawnerConfigPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() == null) {
                return;
            }
            ServerLevel level = context.getSender().serverLevel();
            if (level.getBlockEntity(packet.pos()) instanceof CargoSpawnerBlockEntity spawner) {
                spawner.setConfig(
                    packet.sellTemplateId(),
                    packet.marketId(),
                    packet.taskIdsRaw(),
                    packet.displayCount(),
                    packet.weightsRaw(),
                    packet.spawnOffsetX(),
                    packet.spawnOffsetY(),
                    packet.spawnOffsetZ()
                );
            }
        });
        context.setPacketHandled(true);
    }
}
