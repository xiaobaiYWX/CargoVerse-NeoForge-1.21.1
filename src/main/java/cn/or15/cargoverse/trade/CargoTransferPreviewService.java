package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Shared typed dispatch; it does not inspect item registries or mutate native storage. */
final class CargoTransferPreviewService {
    static CargoTransferPreview create(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        var backend = backend(draft);
        return backend.preview(player, level, draft);
    }
    static CargoTransferBackend.Outcome commit(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft) {
        return backend(draft).commit(player, level, draft);
    }
    static CargoTransferOrderPacket resultPacket(ServerPlayer player, ServerLevel level,
        CargoTransferOrderDraft draft, UUID token, CargoTransferPreview before, Component message) {
        return backend(draft).result(player, level, draft, token, before, message);
    }
    private static CargoTransferBackend backend(CargoTransferOrderDraft draft) {
        var backend = CargoTransferBackends.require(draft.request().cargo().kind());
        draft.request().nativeAmount(backend.measure()); // overflow validation before preview or mutation
        return backend;
    }
    private CargoTransferPreviewService() {}
}
