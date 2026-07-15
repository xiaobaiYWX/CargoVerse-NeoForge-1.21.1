package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.item.CargoInfoItem;
import cn.or15.vstrade.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RequestCargoInfoPacket(BlockPos pos) implements CustomPacketPayload {
    public static final Type<RequestCargoInfoPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "request_cargo_info"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestCargoInfoPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), RequestCargoInfoPacket::decode);

    @Override
    public Type<RequestCargoInfoPacket> type() {
        return TYPE;
    }

    public static void encode(RequestCargoInfoPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
    }

    public static RequestCargoInfoPacket decode(FriendlyByteBuf buf) {
        return new RequestCargoInfoPacket(buf.readBlockPos());
    }

    public static void handle(RequestCargoInfoPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.getMainHandItem().is(ModItems.CARGO_INFO.get()) && !player.getOffhandItem().is(ModItems.CARGO_INFO.get())) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.loaded(player, packet.pos())) return;
            CargoInfoItem.sendForBlock(level, player, packet.pos(), false);
        });
    }
}
