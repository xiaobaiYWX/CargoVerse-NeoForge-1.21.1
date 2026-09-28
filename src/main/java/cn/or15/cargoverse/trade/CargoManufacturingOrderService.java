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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Owns one-use, player-bound manufacturing confirmation sessions. */
public final class CargoManufacturingOrderService {
    private static final long SESSION_LIFETIME_TICKS = 20L * 60L;
    private static final double MAX_DISTANCE_SQUARED = 64.0D;
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private CargoManufacturingOrderService() {
    }

    public static void open(ServerPlayer player,
                            CargoManufacturingPlatformBlockEntity platform,
                            String saleSlotKey) {
        if (player == null || platform == null
            || !(player.level() instanceof ServerLevel level)) return;
        var preview = CargoManufacturingTransaction.preview(player, platform,
            level, saleSlotKey);
        UUID token = UUID.randomUUID();
        Session session = new Session(token, platform.getBlockPos(),
            saleSlotKey == null ? "" : saleSlotKey,
            preview.dataRevision(), preview.materials().fingerprint(),
            level.getGameTime());
        SESSIONS.put(player.getUUID(), session);
        PacketDistributor.sendToPlayer(player, packet(platform.getBlockPos(),
            token, preview));
    }

    public static void confirm(ServerPlayer player, BlockPos platformPos,
                               UUID token) {
        if (player == null || platformPos == null || token == null) return;
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null || !session.token().equals(token)
            || !session.platformPos().equals(platformPos)
            || player.serverLevel().getGameTime() - session.createdAt()
                > SESSION_LIFETIME_TICKS
            || player.distanceToSqr(platformPos.getX() + 0.5D,
                platformPos.getY() + 0.5D, platformPos.getZ() + 0.5D)
                > MAX_DISTANCE_SQUARED
            || !(player.serverLevel().getBlockEntity(platformPos)
                instanceof CargoManufacturingPlatformBlockEntity platform)) {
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

    private record Session(UUID token, BlockPos platformPos,
                           String saleSlotKey, long dataRevision,
                           String materialFingerprint, long createdAt) {
        private Session {
            platformPos = platformPos.immutable();
        }
    }
}
