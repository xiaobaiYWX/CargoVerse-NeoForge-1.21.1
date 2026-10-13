package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import java.util.Comparator;
import java.util.List;

public final class PlayerTradeGoodCatalog {
    private PlayerTradeGoodCatalog() {}

    public static List<CargoGoodDefinition> goods() {
        return CargoDataReloadListener.INSTANCE.get().goods().stream()
            .sorted(Comparator.comparing(value -> value.id().toString())).toList();
    }

}
