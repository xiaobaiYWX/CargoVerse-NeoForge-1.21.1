package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.content.CargoKey;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Immutable typed selection and operation-step count; never confuses steps with native stored amounts. */
public record CargoTransferRequest(CargoKey cargo, int operationUnits) {
    public CargoTransferRequest {
        Objects.requireNonNull(cargo);
        if (operationUnits <= 0) throw new IllegalArgumentException("Nonpositive cargo transfer");
    }
    public static CargoTransferRequest items(String selector, int count) {
        var id = ResourceLocation.tryParse(selector);
        if (id == null || !selector.contains(":")) throw new IllegalArgumentException("Invalid item selector");
        return new CargoTransferRequest(new CargoKey(CargoKind.SOLID, id), count);
    }
    public int nativeAmount(CargoMeasure measure) { return measure.nativeAmount(operationUnits); }
}
