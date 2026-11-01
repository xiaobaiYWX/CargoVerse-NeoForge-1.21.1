package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.network.OpenCargoManufacturingOrderPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.Collections;
import java.util.WeakHashMap;

/** Owns one-use, player-bound manufacturing confirmation sessions. */
public final class CargoManufacturingOrderService {
    private static final long SESSION_LIFETIME_TICKS = 20L * 60L;
    private static final double MAX_DISTANCE_SQUARED = 64.0D;
    private static final Map<ServerPlayer, Session> SESSIONS =
        Collections.synchronizedMap(new WeakHashMap<>());

    private CargoManufacturingOrderService() {
    }

    public static UUID open(ServerPlayer player,
                            CargoManufacturingPlatformBlockEntity platform,
                            String saleSlotKey) {
        if (player == null || platform == null || !accessible(player, platform)) return null;
        ServerLevel level = player.serverLevel();
        var preview = CargoManufacturingTransaction.preview(player, platform,
            level, saleSlotKey);
        UUID token = UUID.randomUUID();
        Session session = new Session(token, platform.getBlockPos(), level.dimension().location(),
            new WeakReference<>(platform), platform.getTradePointId(),
            saleSlotKey == null ? "" : saleSlotKey,
            preview.dataRevision(), preview.materials().fingerprint(),
            level.getGameTime());
        SESSIONS.put(player, session);
        PacketDistributor.sendToPlayer(player, packet(platform.getBlockPos(),
            token, preview));
        return token;
    }

    public static void confirm(ServerPlayer player, BlockPos platformPos,
                               UUID token) {
        if (player == null || platformPos == null || token == null) return;
        Session session;
        synchronized (SESSIONS) {
            session = SESSIONS.get(player);
            // A delayed old confirmation must not consume a newer preview.
            if (session != null && session.token().equals(token)) SESSIONS.remove(player);
        }
        long elapsed = session == null ? -1 : player.serverLevel().getGameTime() - session.createdAt();
        if (session == null || !session.token().equals(token)
            || !session.platformPos().equals(platformPos)
            || !player.serverLevel().dimension().location().equals(session.dimension())
            || elapsed < 0 || elapsed > SESSION_LIFETIME_TICKS
            || player.isSpectator() || player.distanceToSqr(platformPos.getCenter()) > MAX_DISTANCE_SQUARED
            || !player.serverLevel().hasChunkAt(platformPos)
            || !(player.serverLevel().getBlockEntity(platformPos)
                instanceof CargoManufacturingPlatformBlockEntity platform)
            || session.platform().get() != platform || !accessible(player, platform)
            || !java.util.Objects.equals(session.tradePointId(), platform.getTradePointId())) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.cargo_manufacturing_platform.order_expired"),
                true);
            return;
        }
        var result = CargoManufacturingPurchaseService.purchase(player,
            platform, session.saleSlotKey(), session.dataRevision(),
            session.materialFingerprint());
        if (result.restriction()
            == CargoManufacturingPurchaseService.PurchaseRestriction.STALE) {
            player.displayClientMessage(result.message(), true);
            open(player, platform, session.saleSlotKey());
            return;
        }
        player.displayClientMessage(result.message(), true);
    }

    private static boolean accessible(ServerPlayer player, CargoManufacturingPlatformBlockEntity platform) {
        return !player.isSpectator() && !platform.isRemoved()
            && platform.getLevel() == player.serverLevel()
            && player.distanceToSqr(platform.getBlockPos().getCenter()) <= MAX_DISTANCE_SQUARED
            && player.serverLevel().hasChunkAt(platform.getBlockPos())
            && player.serverLevel().getBlockEntity(platform.getBlockPos()) == platform
            && platform.isWorldUiStructureValid() && platform.isWorldUiInteractionAllowed(player);
    }

    public static void clearPlayerSession(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SESSIONS.remove(player);
    }

    private static OpenCargoManufacturingOrderPacket packet(
        BlockPos pos, UUID token, CargoManufacturingTransaction.Preview preview
    ) {
        String name = preview.offer() == null ? ""
            : preview.offer().container().displayName();
        int price = preview.offer() == null ? 0 : preview.offer().price();
        String currency = preview.offer() == null ? ""
            : CurrencyService.displayAbbreviation(preview.offer().currencyId());
        var requirements = new ArrayList<OpenCargoManufacturingOrderPacket.RequirementLine>();
        for (var requirement : preview.materials().requirements()) {
            ResourceLocation id = requirement.representative();
            requirements.add(new OpenCargoManufacturingOrderPacket.RequirementLine(
                id.toString(), requirement.ingredient().item() == null
                    ? requirement.ingredient().displayLabel() : itemName(id),
                requirement.required(), requirement.allocated(),
                requirement.missing()));
        }
        var selected = new ArrayList<OpenCargoManufacturingOrderPacket.SelectedItemLine>();
        preview.materials().selectedItems().entrySet().stream()
            .sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
            .forEach(entry -> selected.add(
                new OpenCargoManufacturingOrderPacket.SelectedItemLine(
                    entry.getKey().toString(), itemName(entry.getKey()),
                    entry.getValue())));
        return new OpenCargoManufacturingOrderPacket(pos, token, name, price,
            currency, preview.confirmable(), preview.message(), requirements,
            selected);
    }

    private static String itemName(ResourceLocation id) {
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return "";
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? "" : item.getDescription().getString();
    }

    private record Session(UUID token, BlockPos platformPos, ResourceLocation dimension,
                           WeakReference<CargoManufacturingPlatformBlockEntity> platform, String tradePointId,
                           String saleSlotKey, long dataRevision,
                           String materialFingerprint, long createdAt) {
        private Session {
            platformPos = platformPos.immutable();
        }
    }
}
