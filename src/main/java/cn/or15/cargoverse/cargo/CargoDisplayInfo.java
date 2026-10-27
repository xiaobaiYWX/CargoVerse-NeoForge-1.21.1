package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.transport.model.TransportPresentation;
import java.util.List;

/** Read-only HUD facts. Effective aging is not a wall-clock deadline. */
public record CargoDisplayInfo(String title, String cargoName, int cargoUnits,
                               List<String> traitNameKeys, long purchasePrice, double mass, String ownerId) {
    public static CargoDisplayInfo fromInstance(CargoContainerInstance asset) {
        if (asset == null) throw new IllegalArgumentException("asset");
        CargoLoad load=asset.load();
        boolean resolved=asset.hasCargo() && load.content()!=null;
        return new CargoDisplayInfo(asset.displayName(),resolved?load.displayName():"",resolved?load.units():0,
            resolved?TransportPresentation.compactTraitKeys(load.content().session().rules().properties()):List.of(),
            (long)asset.container().purchasePrice()+(asset.hasCargo()?load.acquisitionCost():0),
            asset.totalMass(),asset.ownerId().toString());
    }
    public boolean hasCargo() { return cargoUnits>0; }
}
