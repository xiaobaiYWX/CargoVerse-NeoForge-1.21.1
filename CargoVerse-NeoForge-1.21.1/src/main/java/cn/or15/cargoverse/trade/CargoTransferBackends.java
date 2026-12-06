package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.content.CargoKind;
import java.util.Map;

/** Only real implementations are registered. Warehouse connectivity never grants a transport backend. */
final class CargoTransferBackends {
    private static final Map<CargoKind, CargoTransferBackend> BACKENDS = Map.of(
        CargoKind.SOLID, new ItemCargoTransferBackend(), CargoKind.LIQUID, new FluidCargoTransferBackend(), CargoKind.LIVING, new LivingCargoTransferBackend());
    static boolean supports(CargoKind kind) { return BACKENDS.containsKey(kind); }
    static CargoTransferBackend require(CargoKind kind) {
        var backend = BACKENDS.get(kind);
        if (backend == null) throw new IllegalArgumentException("Transport not implemented for " + kind);
        return backend;
    }
    private CargoTransferBackends() {}
}
