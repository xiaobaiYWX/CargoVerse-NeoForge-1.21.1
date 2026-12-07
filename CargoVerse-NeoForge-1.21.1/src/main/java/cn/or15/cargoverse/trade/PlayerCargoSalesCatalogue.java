package cn.or15.cargoverse.trade;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.content.CargoKind;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** All explicitly listed sales, independent of any container or loading-area scan. */
public final class PlayerCargoSalesCatalogue {
    public record Offer(String key, Component name, int stock, int operationStep, int price, double unitMass) {
        public CargoMeasure measure() { return new CargoMeasure(CargoSelectors.kind(key).unit(), operationStep); }
        public double massFor(int amount) { return CargoSelectors.kind(key).measure().massFor(amount, unitMass); }
    }
    public static List<Offer> offers(PlayerCargoTerminalBlockEntity core) {
        if (core == null || core.isRemoved()) return List.of();
        var rows = new ArrayList<PlayerWarehouseRow>();
        core.inventory().listingSnapshot().stream().map(PlayerWarehouseRow::fromListing).forEach(rows::add);
        rows.addAll(core.inventory().fluidWarehouseRows());
        rows.addAll(core.inventory().livingWarehouseRows());
        var data = CargoDataReloadListener.INSTANCE.get();
        var result = new ArrayList<Offer>();
        for (var row : rows) {
            if (!row.salesEnabled()) continue;
            String key = row.cargoGoodId();
            var kind = CargoSelectors.kind(key);
            double mass;
            if (kind == CargoKind.SOLID) {
                var good = data.good(ResourceLocation.tryParse(key)).orElse(null);
                if (good == null) continue;
                mass = good.unitMass();
            } else if (kind.isFluid()) {
                mass = data.fluidTransport(CargoSelectors.fluidId(key)).unitMass();
            } else {
                var definition = data.entityProperties(CargoSelectors.entityId(key)).orElse(null);
                if (definition == null) continue;
                mass = definition.transport().unitMass();
            }
            result.add(new Offer(key, row.displayName(), row.units(), row.operationStep(), row.salePrice(), mass));
        }
        result.sort(Comparator.comparing(Offer::key));
        return List.copyOf(result);
    }
    private PlayerCargoSalesCatalogue() {}
}
