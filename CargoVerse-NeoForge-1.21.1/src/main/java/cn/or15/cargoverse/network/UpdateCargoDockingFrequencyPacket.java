package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.CargoDockingFrequencyMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateCargoDockingFrequencyPacket(int containerId, int frequency) implements CustomPacketPayload {
    public static final Type<UpdateCargoDockingFrequencyPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_cargo_docking_frequency"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateCargoDockingFrequencyPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> { buffer.writeVarInt(packet.containerId); buffer.writeInt(packet.frequency); },
            buffer -> new UpdateCargoDockingFrequencyPacket(buffer.readVarInt(), buffer.readInt()));
    @Override public Type<UpdateCargoDockingFrequencyPacket> type() { return TYPE; }

    public static void handle(UpdateCargoDockingFrequencyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof CargoDockingFrequencyMenu menu
                && menu.containerId == packet.containerId && menu.save(player, packet.frequency)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "screen.cargoverse.docking_frequency.saved",
                    cn.or15.cargoverse.blockentity.CargoDockingFrequency.format(packet.frequency)), true);
            }
        });
    }
}
