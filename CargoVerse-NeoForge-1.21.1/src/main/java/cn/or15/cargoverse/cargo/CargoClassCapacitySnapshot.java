package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoClass;

/** Immutable per-cargo-class capacity captured when a container asset is created. */
public record CargoClassCapacitySnapshot(String cargoClassId, int capacity) {
    public CargoClassCapacitySnapshot {
        String normalized = cargoClassId == null ? "" : cargoClassId.trim();
        CargoClass cargoClass = CargoClass.from(normalized);
        cargoClassId = cargoClass == CargoClass.NONE ? "" : cargoClass.id();
        capacity = Math.max(0, capacity);
    }
}
