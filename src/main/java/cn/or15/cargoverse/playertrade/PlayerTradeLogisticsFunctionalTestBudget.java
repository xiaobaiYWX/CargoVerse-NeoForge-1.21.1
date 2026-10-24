package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.config.CargoVerseConfig;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Legacy functional fixtures build and assert many routes synchronously in one
 * tick. Isolate those tests from quota contention; the dedicated budget suite
 * exercises the actual asynchronous contract with a 64-unit server allowance.
 */
@GameTestHolder("cargoverse_logistics")
public final class PlayerTradeLogisticsFunctionalTestBudget {
    private static int previous;
    private static void begin() {
        previous = CargoVerseConfig.playerTradeLogisticsWorkPerTick.get();
        CargoVerseConfig.playerTradeLogisticsWorkPerTick.set(4096);
    }
    private static void end(ServerLevel level) {
        for (var entry : PlayerTradePointSavedData.get(level).entries()) {
            var core = PlayerTradePointSavedData.get(level).resolve(level, entry.id());
            if (core != null) core.pauseTrading();
        }
        CargoVerseConfig.playerTradeLogisticsWorkPerTick.set(previous);
    }
    @BeforeBatch(batch="defaultBatch") public static void beforeDefault(ServerLevel level) { begin(); }
    @AfterBatch(batch="defaultBatch") public static void afterDefault(ServerLevel level) { end(level); }
    @BeforeBatch(batch="warehouse_management") public static void beforeWarehouse(ServerLevel level) { begin(); }
    @AfterBatch(batch="warehouse_management") public static void afterWarehouse(ServerLevel level) { end(level); }
    @BeforeBatch(batch="logistics_range_config") public static void beforeRange(ServerLevel level) { begin(); }
    @AfterBatch(batch="logistics_range_config") public static void afterRange(ServerLevel level) { end(level); }
    @BeforeBatch(batch="player_transfer_confirmation") public static void beforeConfirmation(ServerLevel level) { begin(); }
    @AfterBatch(batch="player_transfer_confirmation") public static void afterConfirmation(ServerLevel level) { end(level); }
    @BeforeBatch(batch="logistics_multi_terminal") public static void beforeMultiple(ServerLevel level) { begin(); }
    @AfterBatch(batch="logistics_multi_terminal") public static void afterMultiple(ServerLevel level) { end(level); }
    @BeforeBatch(batch="logistics_bridges") public static void beforeBridges(ServerLevel level) { begin(); }
    @AfterBatch(batch="logistics_bridges") public static void afterBridges(ServerLevel level) { end(level); }
    private PlayerTradeLogisticsFunctionalTestBudget() {}
}
