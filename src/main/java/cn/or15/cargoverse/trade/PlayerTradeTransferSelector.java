package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Resolves the current cargo box and cargo-good page for player trade
 * terminals. Public trading and management warehouse transfers deliberately share
 * this selection path so their filtering rules cannot drift apart.
 */
public final class PlayerTradeTransferSelector {
    private PlayerTradeTransferSelector() {}

    public static Selection empty() {
        return Selection.EMPTY;
    }

    public static Selection select(ServerLevel level,
                                   PlayerTradePointBlockEntity core,
                                   PlayerCargoTerminalBlockEntity terminal,
                                   int preferredCargoIndex,
                                   boolean unloading,
                                   boolean managementTransfer) {
        if (level == null || core == null) return Selection.EMPTY;
        CargoContainerInstance container = terminal == null ? null
            : CargoTerminalDetectionService.detect(level, terminal);
        if (managementTransfer && container != null
            && !core.ownerId().equals(container.ownerId())) container = null;
        List<CargoGoodDefinition> goods = availableGoods(core, container,
            unloading, managementTransfer);
        int cargoIndex = goods.isEmpty() ? 0
            : Math.floorMod(preferredCargoIndex, goods.size());
        CargoGoodDefinition good = goods.isEmpty()
            ? null : goods.get(cargoIndex);
        return new Selection(container, good, cargoIndex, goods.size());
    }

    /** Management can access reserved stock; public loading only sees sale offers. */
    private static List<CargoGoodDefinition> availableGoods(
        PlayerTradePointBlockEntity core, CargoContainerInstance container,
        boolean unloading, boolean managementTransfer) {
        var data = CargoDataReloadListener.INSTANCE.get();
        if (unloading) {
            if (container == null || !container.hasCargo()) return List.of();
            ResourceLocation id = ResourceLocation.tryParse(container.load().goodId());
            return id == null ? List.of() : data.good(id).stream().toList();
        }
        return core.listingSnapshot().stream()
            .filter(listing -> managementTransfer
                ? listing.units() > 0 : listing.sellableUnits() > 0)
            .filter(listing -> CargoLoadingRules.acceptsContainer(container,
                listing.cargoGoodId()))
            .sorted(Comparator.comparing(PlayerTradeListing::cargoGoodId))
            .map(listing -> ResourceLocation.tryParse(listing.cargoGoodId()))
            .filter(Objects::nonNull)
            .map(data::good)
            .flatMap(Optional::stream)
            .toList();
    }

    public record Selection(CargoContainerInstance container,
                            CargoGoodDefinition good,
                            int cargoIndex,
                            int cargoCount) {
        private static final Selection EMPTY = new Selection(null, null, 0, 0);

        public long containerId() {
            return container == null ? -1L : container.containerId();
        }

        public String cargoGoodId() {
            return good == null ? "" : good.id().toString();
        }
    }
}
