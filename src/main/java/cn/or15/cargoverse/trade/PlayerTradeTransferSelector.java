package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** Resolves the single detected cargo box and public trade offer page. */
public final class PlayerTradeTransferSelector {
    private PlayerTradeTransferSelector() {}

    public static Selection empty() {
        return Selection.EMPTY;
    }

    public static Selection select(ServerLevel level,
                                   PlayerTradePointBlockEntity core,
                                   PlayerCargoTerminalBlockEntity terminal,
                                   int preferredCargoIndex,
                                   boolean unloading) {
        if (level == null || core == null) return Selection.EMPTY;
        CargoContainerInstance container = terminal == null ? null
            : CargoTerminalDetectionService.detect(level, terminal);
        List<ItemCargoOption> goods = availableGoods(core, container,
            unloading);
        int cargoIndex = goods.isEmpty() ? 0
            : Math.floorMod(preferredCargoIndex, goods.size());
        ItemCargoOption good = goods.isEmpty()
            ? null : goods.get(cargoIndex);
        return new Selection(container, good, cargoIndex, goods.size());
    }

    /** Public loading offers only currently stocked, explicitly listed exact variants. */
    private static List<ItemCargoOption> availableGoods(
        PlayerTradePointBlockEntity core, CargoContainerInstance container,
        boolean unloading) {
        var data = CargoDataReloadListener.INSTANCE.get();
        if (unloading) {
            if (container == null || !container.hasCargo()) return List.of();
            return container.load().isInvalid() ? List.of() : List.of(ItemCargoLoads.option(container.load()));
        }
        return core.listingSnapshot().stream()
            .filter(listing -> listing.sellableUnits() > 0)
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
                            ItemCargoOption good,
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
