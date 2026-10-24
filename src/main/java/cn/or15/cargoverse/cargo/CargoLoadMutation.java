package cn.or15.cargoverse.cargo;
/** Exact integer withdrawal. Callers apply valid numerical observations before choosing quantity. */
public final class CargoLoadMutation {
    private CargoLoadMutation() {}
    public static CargoLoad remove(CargoLoad load, int count) {
        if (load == null || load.isEmpty() || count <= 0 || count > load.units()) throw new IllegalArgumentException("Invalid removal");
        var remaining=load.content().removeAmount(count);
        if(remaining == null) return CargoLoad.EMPTY;
        int cost=(int)((long)load.acquisitionCost()*remaining.amount()/load.units());
        return new CargoLoad(remaining,
            load.affixState(),cost,load.status(),load.invalidReason(),load.statusSinceEpochMillis());
    }
}
