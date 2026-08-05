package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.cargo.CargoDefinitionSelection;
import cn.or15.vstrade.trade.CargoPurchaseHelper;
import cn.or15.vstrade.menu.CargoSpawnerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public record TriggerCargoSpawnerPurchasePacket(BlockPos pos, String cargoDefinitionId) implements CustomPacketPayload {
    public static final Type<TriggerCargoSpawnerPurchasePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "trigger_buy_terminal_purchase"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerCargoSpawnerPurchasePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerCargoSpawnerPurchasePacket::decode);

    @Override
    public Type<TriggerCargoSpawnerPurchasePacket> type() {
        return TYPE;
    }

    public static void encode(TriggerCargoSpawnerPurchasePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.cargoDefinitionId() == null ? "" : packet.cargoDefinitionId(), 320);
    }

    public static TriggerCargoSpawnerPurchasePacket decode(FriendlyByteBuf buf) {
        return new TriggerCargoSpawnerPurchasePacket(buf.readBlockPos(), buf.readUtf(320));
    }

    public static void handle(TriggerCargoSpawnerPurchasePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), CargoSpawnerMenu.class)) return;
            if (!(level.getBlockEntity(packet.pos()) instanceof CargoSpawnerBlockEntity spawner)) {
                return;
            }

            List<String> displayedCargoDefinitionIds = spawner.currentDisplayedCargoDefinitionIds();
            if (!displayedCargoDefinitionIds.contains(packet.cargoDefinitionId())) {
                sendFeedback(player, false, Component.translatable("message.cargoverse.purchase.not_in_list"));
                return;
            }
            int requiredProsperity = spawner.requiredProsperity(packet.cargoDefinitionId());
            if (spawner.prosperityLevel() < requiredProsperity) {
                sendFeedback(player, false, Component.translatable("message.cargoverse.purchase.prosperity_locked", requiredProsperity, spawner.prosperityLevel()));
                return;
            }
            if (!spawner.hasStock(packet.cargoDefinitionId())) {
                sendFeedback(player, false, Component.translatable("message.cargoverse.purchase.out_of_stock"));
                return;
            }

            CargoPurchaseHelper.PurchaseResult result = CargoPurchaseHelper.purchase(player, spawner, packet.cargoDefinitionId());
            if (result.success()) {
                spawner.consumeStock(packet.cargoDefinitionId());
                sendStockUpdate(player, spawner);
            }
            sendFeedback(player, result.success(), result.message());
        });
    }

    private static void sendStockUpdate(ServerPlayer player, CargoSpawnerBlockEntity spawner) {
        Map<String, Integer> remainingStocks = new LinkedHashMap<>();
        for (String cargoDefinitionId : spawner.currentDisplayedCargoDefinitionIds()) {
            remainingStocks.put(cargoDefinitionId, spawner.displayRemainingStock(cargoDefinitionId));
        }
        PacketDistributor.sendToPlayer(player, new CargoSpawnerStockUpdatePacket(spawner.getBlockPos(), remainingStocks));
    }

    private static void sendFeedback(ServerPlayer player, boolean success, Component message) {
        PacketDistributor.sendToPlayer(player, new TerminalFeedbackPacket(
            TerminalFeedbackPacket.BUY_TERMINAL,
            success,
            message == null ? "" : message.getString()
        ));
    }
}

