package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.content.CargoMeasure;

/** Preview and commit share the same native clamp, including partial operation units. */
public final class CargoTransactionQuantity {
    private CargoTransactionQuantity() {}
    public static Loading loading(int requested,double nativeStock,int space,CargoMeasure measure) {
        int available=CargoNumbers.wholeNonNegativeInt(nativeStock);
        return new Loading(measure.transferableAmount(requested,available,Math.max(0,space)));
    }
    public record Loading(int effectiveUnits) {}
}
