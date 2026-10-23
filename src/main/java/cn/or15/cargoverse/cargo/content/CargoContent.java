package cn.or15.cargoverse.cargo.content;

import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.CargoLossClock;

/** One real loaded representation. Append/extraction and native storage transactions remain type-specific. */
public interface CargoContent {
    CargoIdentity identity();
    int amount();
    CargoMeasure measure();
    CargoTransportRules transport();
    CargoLossClock clock();
    double cargoMass();
    String displayName();
    int capacityIn(CargoContainerSnapshot container);
    /** Returns null only when the real amount is exhausted. */
    CargoContent settled(long gameTime);
    CargoContent removeAmount(int nativeAmount);
    default CargoKind kind() { return identity().kind(); }
}
