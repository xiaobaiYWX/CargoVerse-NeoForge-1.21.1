package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import net.minecraft.core.BlockPos;

/** Immutable, normalized parameters for one cargo transfer confirmation. */
record CargoTransferOrderDraft(CargoTransferOrderPacket.Operation operation,
                               BlockPos terminalPos, String tradePointId,
                               long containerId, CargoTransferRequest request) {
    CargoTransferOrderDraft {
        terminalPos = terminalPos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
        java.util.Objects.requireNonNull(operation);
        java.util.Objects.requireNonNull(request);
    }
    static CargoTransferOrderDraft forSelection(CargoTransferOrderPacket.Operation operation,
        BlockPos terminalPos, String tradePointId, long containerId, String selector, int count) {
        return new CargoTransferOrderDraft(operation, terminalPos, tradePointId, containerId,
            new CargoTransferRequest(new cn.or15.cargoverse.cargo.content.CargoKey(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(selector), net.minecraft.resources.ResourceLocation.parse(selector)),count));
    }
    String cargoGood() { return request.cargo().selector().toString(); }
    int requestedUnits() { return request.operationUnits(); }
}
