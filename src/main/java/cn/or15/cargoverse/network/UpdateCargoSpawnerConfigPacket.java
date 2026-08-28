package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.menu.CargoSpawnerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateCargoSpawnerConfigPacket(BlockPos pos,
                                             String tradePointId,
                                             int spawnOffsetX,
                                             int spawnOffsetY,
                                             int spawnOffsetZ) implements CustomPacketPayload {
    public static final Type<UpdateCargoSpawnerConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_cargo_assembly_terminal_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateCargoSpawnerConfigPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateCargoSpawnerConfigPacket::decode);

    @Override
    public Type<UpdateCargoSpawnerConfigPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateCargoSpawnerConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.tradePointId(), 64);
        buf.writeVarInt(packet.spawnOffsetX());
        buf.writeVarInt(packet.spawnOffsetY());
        buf.writeVarInt(packet.spawnOffsetZ());
    }

    public static UpdateCargoSpawnerConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateCargoSpawnerConfigPacket(
            buf.readBlockPos(),
            buf.readUtf(64),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt()
        );
    }

    public static void handle(UpdateCargoSpawnerConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), CargoSpawnerMenu.class)) return;
            if (!CargoVerseAdminModeSavedData.get(level).isEnabled(player.getUUID())) {
                return;
            }
            if (level.getBlockEntity(packet.pos()) instanceof CargoSpawnerBlockEntity spawner) {
                spawner.setTerminalConfig(
                    packet.tradePointId(),
                    packet.spawnOffsetX(),
                    packet.spawnOffsetY(),
                    packet.spawnOffsetZ()
                );
            }
        });
    }
}

