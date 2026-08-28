package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoDisplaySnapshot;
import cn.or15.cargoverse.cargo.CargoCompatibilitySnapshot;
import cn.or15.cargoverse.cargo.data.CargoContainerDefinition;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.ManufacturerDefinition;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Builds the empty-container offers exposed by the cargo assembly terminal. */
public final class CargoContainerOfferService {
    private CargoContainerOfferService() {}

    public static List<String> containerIds() {
        return CargoDataReloadListener.INSTANCE.get().containers().stream()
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
        if (container == null || stats == null) return Optional.empty();
        ManufacturerDefinition manufacturer = data.manufacturer(container.manufacturer()).orElse(null);
        if (manufacturer == null) return Optional.empty();
        return Optional.of(new Offer(container, manufacturer, stats, container.tradeCurrency().toString(),
            container.sizeClass().name()));
    }

    public static Map<String, CargoPricePreview> pricePreviews(List<String> ids) {
        Map<String, CargoPricePreview> out = new LinkedHashMap<>();
        if (ids == null) return out;
        for (String id : ids) resolve(id).ifPresent(offer -> out.put(id, new CargoPricePreview(
            offer.currencyId(), offer.stats().baseValue(), offer.stats().baseValue(), 0, -1.0D,
            !offer.currencyId().isBlank(), offer.currencyId().isBlank() ? "missing_currency" : "")));
        return out;
    }

    public static Map<String, CargoDisplaySnapshot> displaySnapshots(List<String> ids) {
        Map<String, CargoDisplaySnapshot> out = new LinkedHashMap<>();
        if (ids == null) return out;
        for (String id : ids) resolve(id).ifPresent(offer -> out.put(id, offer.displaySnapshot()));
        return out;
    }

    public static Map<String, CargoStructurePreviewSnapshot> structurePreviews(ServerLevel level, List<String> ids) {
        Map<String, CargoStructurePreviewSnapshot> out = new LinkedHashMap<>();
        if (level == null || ids == null) return out;
        for (String id : ids) resolve(id).ifPresent(offer ->
            out.put(id, CargoStructurePreviewSnapshot.read(level, offer.displaySnapshot())));
        return out;
    }

    public record Offer(CargoContainerDefinition container,
                        ManufacturerDefinition manufacturer,
                        CargoDataSet.ResolvedEmptyContainerStats stats,
                        String currencyId,
                        String cargoLevel) {
        public String displayName() { return container.displayName(); }
        public String description() { return container.description(); }

        public List<CargoCompatibilitySnapshot> compatibility() {
            CargoDataSet data = CargoDataReloadListener.INSTANCE.get();
            return container.allowedCargo().stream().sorted().map(goodId -> new CargoCompatibilitySnapshot(
                goodId.toString(), data.resolveContainer(container.id(), goodId)
                    .map(CargoDataSet.ResolvedContainerStats::capacity).orElse(0))).toList();
        }

        public CargoDisplaySnapshot snapshot(String purchaseCurrencyId, int purchasePrice) {
            return snapshot(0, 0.0D, purchaseCurrencyId, purchasePrice);
        }

        public CargoDisplaySnapshot displaySnapshot() {
            return snapshot(stats.capacity(), stats.maxDurability(), "", 0);
        }

        private CargoDisplaySnapshot snapshot(int cargoUnits, double maxIntegrity,
                                               String purchaseCurrencyId, int purchasePrice) {
            return new CargoDisplaySnapshot(
                CargoDisplaySnapshot.CURRENT_VERSION,
                displayName(),
                description(),
                container.template().toString(),
                CargoGood.NONE.id(),
                cargoLevel,
                cargoUnits,
                stats.baseValue(),
                0,
                0,
                0,
                currencyId,
                container.maxOwned(),
                maxIntegrity,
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
