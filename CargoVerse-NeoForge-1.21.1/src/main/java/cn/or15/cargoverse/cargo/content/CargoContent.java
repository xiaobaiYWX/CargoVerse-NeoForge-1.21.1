package cn.or15.cargoverse.cargo.content;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.model.TransportSession;

/** One real loaded representation. Append/extraction and native storage transactions remain type-specific. */
public interface CargoContent {
    CargoIdentity identity();
    int amount();
    CargoMeasure measure();
    CargoTransportRules transport();
    TransportSession session();
    CargoContent withSession(TransportSession session);
    double cargoMass();
    default double massPerNativeUnit() { return cargoMass() / amount(); }
    Component displayName();
    int capacityIn(CargoContainerSnapshot container);
    /** Returns null only when the real amount is exhausted; never settles time implicitly. */
    CargoContent removeAmount(int nativeAmount);
    default CargoKind kind() { return identity().kind(); }
}
