package cn.or15.cargoverse.client;

import cn.or15.cargoverse.client.screen.CargoSpawnerScreen;
import cn.or15.cargoverse.client.screen.TerminalFeedbackClient;
import cn.or15.cargoverse.client.screen.TradePointTerminalScreen;
import cn.or15.cargoverse.network.CargoDamageFlashPacket;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import cn.or15.cargoverse.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;

/** Client-only implementation of the common packet dispatch bridge. */
final class CargoVerseClientPacketHandler implements ClientPacketDispatcher.Handler {
    static final CargoVerseClientPacketHandler INSTANCE = new CargoVerseClientPacketHandler();

    @Override
    public void updateCargoInfo(boolean found, List<String> lines) {
        CargoInfoHud.update(found, lines);
    }

    @Override
    public void flashCargoDamage(CargoDamageFlashPacket packet) {
        CargoDamageFlashRenderer.receive(packet);
    }

    @Override
    public void updateCargoSpawnerStock(BlockPos pos, Map<String, Integer> remainingStocks) {
        CargoSpawnerScreen.handleStockUpdate(pos, remainingStocks);
    }

    @Override
    public void terminalFeedback(String terminal, boolean success, String message) {
        TerminalFeedbackClient.handle(terminal, success, message);
    }

    @Override
    public void syncTradePointState(BlockPos pos, TradePointEconomyHelper.TradePointSnapshot snapshot) {
        TradePointTerminalScreen.handleStateSync(pos, snapshot);
    }

    private CargoVerseClientPacketHandler() {
    }
}
