package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Stable server entry point for large-platform manufacturing requests. */
public final class CargoManufacturingPurchaseService {
    private CargoManufacturingPurchaseService() {
    }

    public static PurchaseResult purchase(
        ServerPlayer player, CargoManufacturingPlatformBlockEntity platform,
        String saleSlotKey, long expectedDataRevision,
        String expectedMaterialFingerprint
    ) {
        if (player == null || platform == null
            || !(player.level() instanceof ServerLevel level)) {
            return PurchaseResult.failure(Component.translatable(
                "message.cargoverse.cargo_manufacturing_platform.missing"));
        }
        return CargoTradeSerialExecutor.execute(level,
            () -> CargoManufacturingTransaction.execute(player, platform,
                level, saleSlotKey, expectedDataRevision,
                expectedMaterialFingerprint));
    }

    public enum PurchaseRestriction {
        NONE,
        PROSPERITY,
        LICENSE,
        FUNDS,
        MATERIALS,
        DISPATCH_POINTS,
        INVALID_DATA,
        SPAWN_BLOCKED,
        STALE
    }

    public record PurchaseResult(boolean success, Component message,
                                 PurchaseRestriction restriction) {
        public PurchaseResult {
            message = message == null ? Component.empty() : message;
            restriction = restriction == null
                ? PurchaseRestriction.NONE : restriction;
        }

        public static PurchaseResult success(Component message) {
            return new PurchaseResult(true, message, PurchaseRestriction.NONE);
        }

        public static PurchaseResult failure(Component message) {
            return failure(PurchaseRestriction.SPAWN_BLOCKED, message);
        }

        public static PurchaseResult failure(PurchaseRestriction restriction,
                                             Component message) {
            return new PurchaseResult(false, message, restriction);
        }
    }
}
