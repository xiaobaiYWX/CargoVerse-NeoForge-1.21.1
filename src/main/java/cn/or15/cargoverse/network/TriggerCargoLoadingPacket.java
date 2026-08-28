package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoLoadingTerminalBlockEntity;
import cn.or15.cargoverse.menu.CargoLoadingTerminalMenu;
import cn.or15.cargoverse.trade.CargoLoadingService;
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

public record TriggerCargoLoadingPacket(BlockPos pos, long shipId, String cargoGood, int units) implements CustomPacketPayload {
    public static final Type<TriggerCargoLoadingPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_cargo_loading"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerCargoLoadingPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerCargoLoadingPacket::decode);
    @Override public Type<TriggerCargoLoadingPacket> type() { return TYPE; }
    private static void encode(TriggerCargoLoadingPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos()); buf.writeLong(packet.shipId());
        buf.writeUtf(packet.cargoGood() == null ? "" : packet.cargoGood(), 256);
        buf.writeVarInt(Math.max(0, packet.units()));
    }
    private static TriggerCargoLoadingPacket decode(FriendlyByteBuf buf) {
        return new TriggerCargoLoadingPacket(buf.readBlockPos(), buf.readLong(), buf.readUtf(256), buf.readVarInt());
    }
    public static void handle(TriggerCargoLoadingPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!ServerPacketValidation.menu(player, packet.pos(), CargoLoadingTerminalMenu.class)) return;
            CargoLoadingService.Result result;
            if (player.serverLevel().getBlockEntity(packet.pos()) instanceof CargoLoadingTerminalBlockEntity terminal) {
                result = CargoLoadingService.tryLoad(player, terminal, packet.shipId(), packet.cargoGood(), packet.units());
            } else {
                result = new CargoLoadingService.Result(false,
                    Component.translatable("screen.cargoverse.cargo_loading_terminal.reason.not_found"));
            }
            PacketDistributor.sendToPlayer(player, new TerminalFeedbackPacket(
                TerminalFeedbackPacket.CARGO_LOADING_TERMINAL, result.success(), result.message().getString(),
                result.transferredUnits()));
        });
    }
}
