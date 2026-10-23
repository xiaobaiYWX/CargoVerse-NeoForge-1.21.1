package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.CargoClass;
import net.minecraft.resources.ResourceLocation;
import java.util.List;

/** Pure proposal only; committed together with new cargo, never during read/preview or while loaded. */
public final class CargoEquipmentUpgrade {
    public static CargoContainerInstance forLoading(CargoContainerInstance asset) {
        if(asset==null || asset.hasCargo() || asset.container().allowedCargoClasses().stream()
            .anyMatch(id->CargoClass.from(id).current())) return asset;
        var definition=CargoDataReloadListener.INSTANCE.get().container(ResourceLocation.tryParse(asset.containerDefinitionId())).orElse(null);
        if(definition==null || !definition.manufacturable() || definition.capacity() <= 0) return asset;
        var old=asset.container();
        return asset.withContainer(new CargoContainerSnapshot(definition.displayName(),definition.description(),
            definition.template().toString(),old.manufacturerId(),definition.sizeClass().name(),definition.dispatchPoints(),
            definition.capacity(),definition.emptyMass(),definition.allowedCargoClasses().stream().map(CargoClass::id).toList(),
            List.of(),old.purchaseCurrencyId(),old.purchasePrice()));
    }
    private CargoEquipmentUpgrade() {}
}
