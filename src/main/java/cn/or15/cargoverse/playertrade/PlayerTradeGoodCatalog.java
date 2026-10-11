package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class PlayerTradeGoodCatalog {
    private PlayerTradeGoodCatalog() {}

    public static List<CargoGoodDefinition> goods() {
        return CargoDataReloadListener.INSTANCE.get().goods().stream()
            .sorted(Comparator.comparing(value -> value.id().toString())).toList();
    }

    public static CargoGoodDefinition at(int index) {
        List<CargoGoodDefinition> goods = goods();
        return goods.isEmpty() ? null : goods.get(Math.floorMod(index, goods.size()));
    }

    public static int indexOf(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        List<CargoGoodDefinition> goods = goods();
        for (int i = 0; i < goods.size(); i++) {
            if (goods.get(i).id().equals(parsed)) return i;
        }
        return 0;
    }
}
