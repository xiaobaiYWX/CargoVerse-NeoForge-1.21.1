package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.menu.CargoPricePreview;
import cn.or15.cargoverse.trade.CargoContainerOfferService;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointModuleBinding;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;

/** Resolves the persisted trade-point module choice into priced container recipes. */
public final class CargoManufacturingOfferService {
    public static final String MODULE_ID = "cargo_manufacturing_platform";
    private static final String SLOT_SEPARATOR = "|";

    private CargoManufacturingOfferService() {
    }

    public static List<Offer> offers(ServerLevel level, String tradePointId) {
        return catalog(level, tradePointId).offers();
    }

    public static Catalog catalog(ServerLevel level, String tradePointId) {
        if (level == null || safe(tradePointId).isBlank()) return Catalog.EMPTY;
        TradePointModuleBinding binding = TradePointRegistrationService.moduleBinding(
            level, tradePointId, MODULE_ID);
        if (binding == null) return Catalog.EMPTY;
        CargoManufacturingPlatformDefinition definition =
            CargoManufacturingPlatformDefinitionReloadListener.INSTANCE.get(
                binding.definition().toString());
        if (definition == null) return Catalog.EMPTY;
        var state = TradePointDayProcessor.recoveredState(level, tradePointId);
        var stock = CargoManufacturingStockSnapshot.from(state);
        var cargo = CargoDataReloadListener.INSTANCE.get();
        List<Offer> offers = definition.recipes().stream()
            .filter(recipe -> CargoManufacturingMaterialMatcher.hasRequiredStockTypes(
                recipe, cargo, stock.amounts()))
            .map(recipe -> create(binding, definition, recipe))
            .flatMap(Optional::stream)
            .toList();
        return new Catalog(offers, stock, state.prosperityLevel());
    }

    public static Optional<Offer> resolve(ServerLevel level,
                                          String tradePointId,
                                          String saleSlotKey) {
        return catalog(level, tradePointId).resolve(saleSlotKey);
    }

    public static String containerDefinitionId(String saleSlotKey) {
        String safeKey = safe(saleSlotKey);
        int separator = safeKey.indexOf(SLOT_SEPARATOR);
        return separator < 0 ? safeKey : safeKey.substring(0, separator);
    }

    private static Optional<Offer> create(
        TradePointModuleBinding binding,
        CargoManufacturingPlatformDefinition definition,
        CargoManufacturingPlatformDefinition.Recipe recipe
    ) {
        return CargoContainerOfferService.resolve(
            recipe.cargoContainerDefinition().toString()).map(container ->
            new Offer(slotKey(recipe), definition, recipe, container,
                binding.minProsperityLevel(), roundedCost(recipe.currencyCost().amount())));
    }

    private static String slotKey(
        CargoManufacturingPlatformDefinition.Recipe recipe) {
        return recipe.cargoContainerDefinition() + SLOT_SEPARATOR + recipe.id();
    }

    private static int roundedCost(double amount) {
        if (!Double.isFinite(amount) || amount <= 0.0D) return 0;
        return (int) Math.min(Integer.MAX_VALUE, Math.round(amount));
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public record Offer(
        String saleSlotKey,
        CargoManufacturingPlatformDefinition definition,
        CargoManufacturingPlatformDefinition.Recipe recipe,
        CargoContainerOfferService.Offer container,
        int moduleProsperityLevel,
        int price
    ) {
        public int requiredProsperityLevel() {
            return Math.max(moduleProsperityLevel,
                recipe.minProsperityLevel());
        }

        public String currencyId() {
            return recipe.currencyCost().currency().toString();
        }

        public CargoPricePreview pricePreview() {
            return new CargoPricePreview(currencyId(), price, price, 0,
                -1.0D, true, "");
        }
    }

    public record Catalog(List<Offer> offers,
                          CargoManufacturingStockSnapshot stock,
                          int prosperityLevel) {
        private static final Catalog EMPTY = new Catalog(List.of(),
            CargoManufacturingStockSnapshot.EMPTY, 0);

        public Catalog {
            offers = offers == null ? List.of() : List.copyOf(offers);
            stock = stock == null ? CargoManufacturingStockSnapshot.EMPTY : stock;
            prosperityLevel = Math.max(0, prosperityLevel);
        }

        public Optional<Offer> resolve(String saleSlotKey) {
            String key = safe(saleSlotKey);
            return offers.stream().filter(offer ->
                offer.saleSlotKey().equals(key)).findFirst();
        }
    }
}
