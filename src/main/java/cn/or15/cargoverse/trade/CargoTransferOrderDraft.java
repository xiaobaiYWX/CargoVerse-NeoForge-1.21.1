package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import net.minecraft.core.BlockPos;

/** Immutable, normalized parameters for one cargo transfer confirmation. */
record CargoTransferOrderDraft(CargoTransferOrderPacket.Operation operation,
                               BlockPos terminalPos, String tradePointId,
                               long containerId, String cargoGood,
                               int requestedUnits) {
    CargoTransferOrderDraft {
        terminalPos = terminalPos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
        cargoGood = ItemCargoKey.normalize(cargoGood);
        requestedUnits = Math.max(1, requestedUnits);
    }
}
