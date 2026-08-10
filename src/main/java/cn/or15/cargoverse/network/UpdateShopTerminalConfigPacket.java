package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.ShopTerminalBlockEntity;
import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateShopTerminalConfigPacket(BlockPos pos, String tradePointId) implements CustomPacketPayload {
    public static final Type<UpdateShopTerminalConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_shop_terminal_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShopTerminalConfigPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateShopTerminalConfigPacket::decode);

    @Override
    public Type<UpdateShopTerminalConfigPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateShopTerminalConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.tradePointId() == null ? "" : packet.tradePointId(), 64);
    }

    public static UpdateShopTerminalConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateShopTerminalConfigPacket(buf.readBlockPos(), buf.readUtf(64));
    }

    public static void handle(UpdateShopTerminalConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), ShopTerminalMenu.class)) return;
            if (!CargoVerseAdminModeSavedData.get(level).isEnabled(player.getUUID())) {
                return;
            }
            if (level.getBlockEntity(packet.pos()) instanceof ShopTerminalBlockEntity terminal) {
                terminal.setConfig(packet.tradePointId());
            }
        });
    }
}
