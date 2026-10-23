package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Native preview/commit/projection. Session claims, revalidation and cancellation remain in the shared service. */
interface CargoTransferBackend {
    CargoKind kind();
    CargoMeasure measure();
    CargoTransferPreview preview(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft);
    Outcome commit(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft);
    CargoTransferOrderPacket result(ServerPlayer player, ServerLevel level, CargoTransferOrderDraft draft,
        UUID token, CargoTransferPreview before, Component message);
    record Outcome(boolean success, Component message) {}
}
