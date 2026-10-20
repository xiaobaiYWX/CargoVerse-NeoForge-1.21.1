package cn.or15.cargoverse.cargo;
/** Exact integer withdrawal. Callers settle the clock before choosing the quantity. */
public final class CargoLoadMutation {
    private CargoLoadMutation() {}
    public static CargoLoad remove(CargoLoad load, int count) {
        if (load == null || load.isEmpty() || count <= 0 || count > load.units()) throw new IllegalArgumentException("Invalid removal");
        var remaining=load.items().payload().remove(count);
        if(remaining.isEmpty()) return CargoLoad.EMPTY;
        var payload=remaining.orElseThrow();
        int cost=(int)((long)load.acquisitionCost()*payload.count()/load.units());
        return new CargoLoad(new cn.or15.cargoverse.cargo.item.ItemCargoLoad(payload,load.items().transport(),load.items().clock()),
            load.affixState(),cost,load.status(),load.invalidReason(),load.statusSinceEpochMillis());
    }
}
