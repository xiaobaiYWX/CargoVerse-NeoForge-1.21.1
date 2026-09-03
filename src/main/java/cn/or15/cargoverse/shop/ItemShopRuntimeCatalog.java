package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.trade.TradePointModuleBinding;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** Resolves a persisted item-shop draw against the current data-pack revision. */
public final class ItemShopRuntimeCatalog {
    public static final String MODULE_ID = "item_shop";

    private ItemShopRuntimeCatalog() {
    }

    public static Snapshot resolve(ServerLevel level, String tradePointId) {
        TradePointModuleBinding binding = TradePointRegistrationService
            .moduleBinding(level, tradePointId, MODULE_ID);
        if (binding == null) return Snapshot.EMPTY;
        ItemShopDefinition definition = ItemShopDefinitionReloadListener.INSTANCE
            .get(binding.definition().toString());
        if (definition == null) return Snapshot.EMPTY;
        return new Snapshot(binding.minProsperityLevel(), definition,
            definition.resolveSelectedOffers(binding.selectedOffers()));
    }

    public record Snapshot(int moduleUnlockProsperityLevel,
                           ItemShopDefinition definition,
                           List<ItemShopDefinition.Offer> selectedOffers) {
        private static final Snapshot EMPTY = new Snapshot(Integer.MAX_VALUE,
            null, List.of());

        public Snapshot {
            selectedOffers = List.copyOf(selectedOffers);
        }

        public boolean availableAt(int prosperityLevel) {
            return definition != null
                && prosperityLevel >= moduleUnlockProsperityLevel;
        }

        public List<ItemShopDefinition.Offer> visibleOffersAt(
            int prosperityLevel) {
            if (!availableAt(prosperityLevel)) return List.of();
            return selectedOffers.stream().filter(offer -> prosperityLevel
                >= offer.unlockProsperityLevel()).toList();
        }
    }
}
