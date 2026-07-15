package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.blockentity.ShopTerminalBlockEntity;
import cn.or15.vstrade.menu.ShopTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateShopTerminalConfigPacket(BlockPos pos, String shopDefinitionId, String tradePointId) implements CustomPacketPayload {
    public static final Type<UpdateShopTerminalConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "update_shop_terminal_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShopTerminalConfigPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateShopTerminalConfigPacket::decode);

    @Override
    public Type<UpdateShopTerminalConfigPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateShopTerminalConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.shopDefinitionId() == null ? "" : packet.shopDefinitionId(), 256);
        buf.writeUtf(packet.tradePointId() == null ? "" : packet.tradePointId(), 64);
    }

    public static UpdateShopTerminalConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateShopTerminalConfigPacket(buf.readBlockPos(), buf.readUtf(256), buf.readUtf(64));
    }

    public static void handle(UpdateShopTerminalConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), ShopTerminalMenu.class)) return;
            if (!CaroverseAdminModeSavedData.get(level).isEnabled(player.getUUID())) {
                return;
            }
            if (level.getBlockEntity(packet.pos()) instanceof ShopTerminalBlockEntity terminal) {
                terminal.setConfig(packet.shopDefinitionId(), packet.tradePointId());
            }
        });
    }
}
