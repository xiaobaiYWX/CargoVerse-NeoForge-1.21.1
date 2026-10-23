package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.cargo.CargoClassCapacitySnapshot;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Resolves empty-container display and spawn data for manufacturing recipes. */
public final class CargoContainerOfferService {
    private CargoContainerOfferService() {}

    public static List<String> containerIds() {
        return CargoDataReloadListener.INSTANCE.get().containers().stream()
            .filter(CargoContainerDefinition::manufacturable)
            .map(CargoContainerDefinition::id)
            .sorted(Comparator.comparing(ResourceLocation::toString))
            .map(ResourceLocation::toString)
            .toList();
    }

    public static Optional<Offer> resolve(String containerId) {
        ResourceLocation id = ResourceLocation.tryParse(safe(containerId));
        if (id == null) return Optional.empty();
        CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
        CargoContainerDefinition container = data.container(id).orElse(null);
        CargoDataSet.ResolvedEmptyContainerStats stats = data.resolveEmptyContainer(id).orElse(null);
        if (container == null || stats == null || !container.manufacturable()) return Optional.empty();
        ManufacturerDefinition manufacturer = data.manufacturer(container.manufacturer()).orElse(null);
        if (manufacturer == null) return Optional.empty();
        return Optional.of(new Offer(container, manufacturer, stats,
            container.sizeClass().name()));
    }

    public record Offer(CargoContainerDefinition container,
                        ManufacturerDefinition manufacturer,
                        CargoDataSet.ResolvedEmptyContainerStats stats,
                        String cargoLevel) {
        public String displayName() { return container.displayName(); }
        public String description() { return container.description(); }

        public List<CargoClassCapacitySnapshot> capacityProfiles() {
            return container.allowedCargoClasses().stream()
                .sorted(Comparator.comparing(CargoClass::id))
                .map(cargoClass -> new CargoClassCapacitySnapshot(cargoClass.id(),
                    (int) Math.floor(container.capacity()
                        * container.capacityMultiplier(cargoClass))))
                .toList();
        }

        public List<String> allowedCargoClasses() {
            return container.allowedCargoClasses().stream()
                .map(CargoClass::id).sorted().toList();
        }

        public CargoDisplaySnapshot snapshot(String purchaseCurrencyId, int purchasePrice) {
            return snapshot(0, purchaseCurrencyId, purchasePrice);
        }

        public CargoDisplaySnapshot displaySnapshot() {
            return snapshot(stats.capacity(), "", 0);
        }

        private CargoDisplaySnapshot snapshot(int cargoUnits,
                                               String purchaseCurrencyId, int purchasePrice) {
            return new CargoDisplaySnapshot(
                CargoDisplaySnapshot.CURRENT_VERSION,
                displayName(),
                description(),
                container.template().toString(),
                ItemCargoKey.NONE.id(),
                cargoLevel,
                cargoUnits,
                0,
                0,
                0,
                0,
                purchaseCurrencyId,
                container.dispatchPoints(),
                stats.emptyMass(),
                "",
                "[]",
                purchaseCurrencyId,
                purchasePrice
            );
        }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
