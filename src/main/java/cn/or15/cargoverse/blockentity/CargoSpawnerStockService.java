package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.cargo.CargoDefinition;
import cn.or15.cargoverse.cargo.CargoDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import net.minecraft.server.level.ServerLevel;

/** Resolves and consumes trade-point output inventory for visible cargo slots. */
final class CargoSpawnerStockService {
    int available(ServerLevel level, String tradePointId, CargoSpawnerSaleRound round, String saleSlotKey) {
        SlotStock stock = resolve(round, saleSlotKey);
        if (level == null || tradePointId == null || tradePointId.isBlank() || stock == null) return 0;
        double units = TradePointInventoryService.outputUnits(level, tradePointId, stock.cargoType());
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(units / stock.cargoUnits()));
    }

    boolean consume(ServerLevel level, String tradePointId, CargoSpawnerSaleRound round, String saleSlotKey) {
        SlotStock stock = resolve(round, saleSlotKey);
        return level != null && tradePointId != null && !tradePointId.isBlank() && stock != null
            && TradePointInventoryService.consumeOutputUnits(level, tradePointId, stock.cargoType(), stock.cargoUnits());
    }

    private SlotStock resolve(CargoSpawnerSaleRound round, String saleSlotKey) {
        if (round == null || !round.contains(saleSlotKey)) return null;
        CargoDefinition definition = CargoDefinitionReloadListener.INSTANCE.get(
            CargoSpawnerSaleRound.definitionIdFromKey(saleSlotKey));
        if (definition == null) return null;
        String cargoType = round.cargoType(saleSlotKey);
        int cargoUnits = definition.cargoUnits(cargoType);
        return cargoUnits <= 0 ? null : new SlotStock(cargoType, cargoUnits);
    }

    private record SlotStock(String cargoType, int cargoUnits) {}
}
