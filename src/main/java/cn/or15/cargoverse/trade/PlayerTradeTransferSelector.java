package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import java.util.List;
import net.minecraft.server.level.ServerLevel;

/**
 * Resolves the current cargo box and cargo-good page for player trade
 * terminals. Public trading and owner warehouse transfers deliberately share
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
                                   boolean ownerAccess) {
        if (level == null || core == null) return Selection.EMPTY;
        CargoContainerInstance container = terminal == null ? null
            : CargoTerminalDetectionService.detect(level, terminal);
        if (ownerAccess && container != null
            && !core.ownerId().equals(container.ownerId())) container = null;
        List<CargoGoodDefinition> goods =
            PlayerTradeTransactionService.availableTransferGoods(core,
                container, unloading, ownerAccess);
        int cargoIndex = goods.isEmpty() ? 0
            : Math.floorMod(preferredCargoIndex, goods.size());
        CargoGoodDefinition good = goods.isEmpty()
            ? null : goods.get(cargoIndex);
        return new Selection(container, good, cargoIndex, goods.size());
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
