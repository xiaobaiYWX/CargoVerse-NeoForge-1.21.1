package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointServiceArchitectureTest {
    private static final List<String> REMOVED_FACADE_CALLS = List.of(
        "TradePointEconomyHelper.currentBuyModifier(",
        "TradePointEconomyHelper.currentSellModifier(",
        "TradePointEconomyHelper.shopPriceModifier(",
        "TradePointEconomyHelper.deltaPercent(",
        "TradePointEconomyHelper.currentProsperity(",
        "TradePointEconomyHelper.initialListCount(",
        "TradePointEconomyHelper.outputCargoUnits(",
        "TradePointEconomyHelper.consumeOutputCargoUnits(",
        "TradePointEconomyHelper.advanceTradeDays(",
        "TradePointEconomyHelper.recordPurchase(",
        "TradePointEconomyHelper.recordSale(",
        "TradePointEconomyHelper.recordShopSale("
    );

    @Test
    void businessOperationsUseTheirDomainServices() throws Exception {
        List<String> violations = new ArrayList<>();
        for (Path source : CargoVerseTestKit.javaSources(path -> true)) {
            String content = CargoVerseTestKit.read(source);
            if (REMOVED_FACADE_CALLS.stream().anyMatch(content::contains)) {
                violations.add(CargoVerseTestKit.projectRoot().relativize(source).toString());
            }
        }
        assertTrue(violations.isEmpty(), "Trade business calls returned to the legacy facade: " + violations);
    }
}
