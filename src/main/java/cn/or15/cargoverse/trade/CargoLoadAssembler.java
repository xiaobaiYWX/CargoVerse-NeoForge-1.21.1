package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.cargo.item.ItemCargoLoad;
import cn.or15.cargoverse.cargo.item.ItemCargoPayload;
import net.minecraft.nbt.CompoundTag;
/** Exact items only; no synthetic snapshots, integrity averaging or conversion. */
final class CargoLoadAssembler {
    private CargoLoadAssembler() {}
    static CargoContainerInstance append(CargoContainerInstance asset, CargoContainerDefinition container,
        ItemCargoOption option, int count, String currency, int cost, long gameTime) {
        var payload = new ItemCargoPayload(option.identity(), count);
        var transport = cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
            .transportFor(option.identity().itemId(), container);
        ItemCargoLoad items = asset.hasCargo()
            ? asset.load().items().append(payload, transport, asset.container(), gameTime).load().orElseThrow()
            : ItemCargoLoad.load(payload, transport, asset.container(), gameTime);
        return asset.withLoad(new CargoLoad(items,
            asset.hasCargo() ? asset.load().affixState() : new CompoundTag(),
            Math.addExact(asset.hasCargo() ? asset.load().acquisitionCost() : 0, cost),
            "active", "", 0));
    }
}
