package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ShopTerminalBlockEntity;
import cn.or15.cargoverse.shop.ShopCheckoutHelper;
import cn.or15.cargoverse.menu.ShopTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record TriggerShopCheckoutPacket(BlockPos pos, List<ShopCheckoutHelper.CartLine> cartLines) implements CustomPacketPayload {
    public static final Type<TriggerShopCheckoutPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_shop_checkout"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerShopCheckoutPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerShopCheckoutPacket::decode);

    @Override
    public Type<TriggerShopCheckoutPacket> type() {
        return TYPE;
    }

    public static void encode(TriggerShopCheckoutPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        List<ShopCheckoutHelper.CartLine> lines = packet.cartLines() == null ? List.of() : packet.cartLines();
        buf.writeVarInt(Math.min(64, lines.size()));
        for (ShopCheckoutHelper.CartLine line : lines.stream().limit(64).toList()) {
            buf.writeUtf(line.commodityId() == null ? "" : line.commodityId(), 128);
            buf.writeVarInt(Math.max(0, line.quantity()));
        }
    }

    public static TriggerShopCheckoutPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int size = Math.min(64, Math.max(0, buf.readVarInt()));
        List<ShopCheckoutHelper.CartLine> lines = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            lines.add(new ShopCheckoutHelper.CartLine(buf.readUtf(128), buf.readVarInt()));
        }
        return new TriggerShopCheckoutPacket(pos, lines);
    }

    public static void handle(TriggerShopCheckoutPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), ShopTerminalMenu.class)) return;
            if (!(level.getBlockEntity(packet.pos()) instanceof ShopTerminalBlockEntity terminal)) {
                return;
            }
            ShopCheckoutHelper.Result result = ShopCheckoutHelper.checkout(player, terminal, packet.cartLines());
            PacketDistributor.sendToPlayer(player, new TerminalFeedbackPacket(
                TerminalFeedbackPacket.SHOP_TERMINAL,
                result.success(),
                result.message() == null ? "" : result.message().getString()
            ));
        });
    }
}
