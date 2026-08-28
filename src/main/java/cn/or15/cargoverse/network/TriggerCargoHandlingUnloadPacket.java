package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoHandlingTerminalBlockEntity;
import cn.or15.cargoverse.menu.CargoHandlingTerminalMenu;
import cn.or15.cargoverse.trade.CargoHandlingService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TriggerCargoHandlingUnloadPacket(BlockPos pos, long shipId, int units) implements CustomPacketPayload {
    public static final Type<TriggerCargoHandlingUnloadPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_cargo_handling_unload"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerCargoHandlingUnloadPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerCargoHandlingUnloadPacket::decode);

    @Override public Type<TriggerCargoHandlingUnloadPacket> type() { return TYPE; }
    private static void encode(TriggerCargoHandlingUnloadPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeLong(packet.shipId());
        buf.writeVarInt(Math.max(0, packet.units()));
    }
    private static TriggerCargoHandlingUnloadPacket decode(FriendlyByteBuf buf) {
        return new TriggerCargoHandlingUnloadPacket(buf.readBlockPos(), buf.readLong(), buf.readVarInt());
    }
    public static void handle(TriggerCargoHandlingUnloadPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            CargoHandlingService.Result result;
            if (!ServerPacketValidation.menu(player, packet.pos(), CargoHandlingTerminalMenu.class)) return;
            if (player.serverLevel().getBlockEntity(packet.pos()) instanceof CargoHandlingTerminalBlockEntity terminal) {
                result = CargoHandlingService.tryUnload(player, terminal, packet.shipId(), packet.units());
            } else {
                result = new CargoHandlingService.Result(false,
                    Component.translatable("screen.cargoverse.cargo_handling_terminal.reason.not_found"));
            }
            PacketDistributor.sendToPlayer(player, new TerminalFeedbackPacket(
                TerminalFeedbackPacket.CARGO_HANDLING_TERMINAL, result.success(), result.message().getString(),
                result.transferredUnits()));
        });
    }
}
