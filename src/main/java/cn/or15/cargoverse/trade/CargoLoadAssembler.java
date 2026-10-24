package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;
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
    static CargoContainerInstance append(net.minecraft.server.level.ServerLevel level,CargoContainerInstance asset, CargoContainerDefinition container,
        ItemCargoOption option, int count, String currency, int cost, long gameTime) {
        String reason = CargoLoadingRules.loadingReason(asset, option.id().toString());
        if (reason != null) throw new IllegalArgumentException(reason);
        asset=cn.or15.cargoverse.cargo.CargoEquipmentUpgrade.forLoading(asset);
        if(asset.hasCargo() && ItemCargoLoads.require(asset.load()).transport().schemaVersion()<3)
            throw new IllegalArgumentException("Empty legacy cargo before appending");
        cn.or15.cargoverse.cargo.item.ItemCargoAdmission.requirePackable(option.identity().restore(
            cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().registries()), option.transport().admissionPolicy());
        var payload = new ItemCargoPayload(option.identity(), count);
        var transport = cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
            .transportFor(option.identity().itemId(), container);
        ItemCargoLoad items = asset.hasCargo()
            ? ItemCargoLoads.require(asset.load()).append(payload, transport, asset.container(), gameTime).load().orElseThrow()
            : ItemCargoLoad.load(payload, transport, asset.container(), gameTime);
        items=(ItemCargoLoad)cn.or15.cargoverse.cargo.transport.CargoTransportService.prepare(level,asset,items,container);
        return asset.withLoad(new CargoLoad(items,
            asset.hasCargo() ? asset.load().affixState() : new CompoundTag(),
            Math.addExact(asset.hasCargo() ? asset.load().acquisitionCost() : 0, cost),
            "active", "", 0));
    }
}
