package cn.or15.cargoverse.cargo.item;

import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;

/** Explicit entry to item-only packing/trade APIs. Never coerces another cargo kind to items. */
public final class ItemCargoLoads {
    public static ItemCargoLoad get(CargoLoad load) {
        if (load.content() == null) return null;
        if (load.content() instanceof ItemCargoLoad items) return items;
        throw new IllegalArgumentException("Item cargo required, got " + load.content().kind().id());
    }
    public static ItemCargoLoad require(CargoLoad load) {
        var items = get(load);
        if (items == null) throw new IllegalArgumentException("Resolved item cargo required");
        return items;
    }
    public static ItemCargoIdentity identity(CargoLoad load) { return require(load).payload().identity(); }
    public static ItemCargoOption option(CargoLoad load) {
        var items = require(load);
        return CargoDataReloadListener.INSTANCE.get().option(items.payload().identity(), items.transport());
    }
    private ItemCargoLoads() {}
}
