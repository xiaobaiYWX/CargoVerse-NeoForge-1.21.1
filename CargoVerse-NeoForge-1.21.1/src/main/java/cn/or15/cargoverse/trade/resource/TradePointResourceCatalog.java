package cn.or15.cargoverse.trade.resource;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.Set;

/** Concrete goods and stock policy persisted when a trade-point instance is created. */
public record TradePointResourceCatalog(List<SaleEntry> sales, List<AcquisitionEntry> acquisitions) {
    public static final TradePointResourceCatalog EMPTY = new TradePointResourceCatalog(List.of(), List.of());

    public TradePointResourceCatalog {
        sales = List.copyOf(sales);
        acquisitions = List.copyOf(acquisitions);
        Set<ResourceLocation> saleGoods = sales.stream().map(SaleEntry::cargoGood).collect(java.util.stream.Collectors.toSet());
        Set<ResourceLocation> acquisitionGoods = acquisitions.stream().map(AcquisitionEntry::cargoGood).collect(java.util.stream.Collectors.toSet());
        if (saleGoods.size() != sales.size() || acquisitionGoods.size() != acquisitions.size())
            throw new IllegalArgumentException("A cargo good may match only one rule on each resource-table side");
        saleGoods.retainAll(acquisitionGoods);
        if (!saleGoods.isEmpty()) throw new IllegalArgumentException("A trade point cannot sell and acquire the same cargo good: " + saleGoods);
    }

    public Optional<SaleEntry> sale(String cargoGood) {
        return sales.stream().filter(entry -> entry.cargoGood().toString().equals(cargoGood)).findFirst();
    }
    public Optional<AcquisitionEntry> acquisition(String cargoGood) {
        return acquisitions.stream().filter(entry -> entry.cargoGood().toString().equals(cargoGood)).findFirst();
    }
    public Set<String> saleGoods() {
        Set<String> result = new LinkedHashSet<>();
        sales.forEach(entry -> result.add(entry.cargoGood().toString()));
        return java.util.Collections.unmodifiableSet(result);
    }
    public Set<String> acquisitionGoods() {
        Set<String> result = new LinkedHashSet<>();
        acquisitions.forEach(entry -> result.add(entry.cargoGood().toString()));
        return java.util.Collections.unmodifiableSet(result);
    }
    public Map<String, Double> initialSaleInventory() {
        Map<String, Double> result = new LinkedHashMap<>();
        sales.stream().filter(SaleEntry::createInventory).forEach(e -> result.put(e.cargoGood().toString(), e.initialAmount()));
        return result;
    }
    public Set<String> trackedSaleGoods() { return initialSaleInventory().keySet(); }

    public record SaleEntry(String ruleId, ResourceLocation cargoGood, boolean createInventory,
                            double initialAmount, double capacityPerGood,
                            double dailyRestockPerGood, double priceMultiplier, int unitPrice, int minProsperityLevel) {
        public SaleEntry(String ruleId, ResourceLocation cargoGood, boolean createInventory, double initialAmount,
                         double capacityPerGood, double dailyRestockPerGood, double priceMultiplier, int unitPrice) {
            this(ruleId, cargoGood, createInventory, initialAmount, capacityPerGood, dailyRestockPerGood, priceMultiplier, unitPrice, 0);
        }
        public SaleEntry(String ruleId, ResourceLocation cargoGood, boolean createInventory,
                         double initialAmount, double capacityPerGood, double dailyRestockPerGood, double priceMultiplier) {
            this(ruleId, cargoGood, createInventory, initialAmount, capacityPerGood, dailyRestockPerGood, priceMultiplier, 0);
        }
        public SaleEntry(String ruleId, ResourceLocation cargoGood,
                         boolean createInventory, double initialAmount,
                         double capacityPerGood, double dailyRestockPerGood) {
            this(ruleId, cargoGood, createInventory, initialAmount,
                capacityPerGood, dailyRestockPerGood, 1.0D, 0);
        }

        public SaleEntry {
            validateEntry(ruleId, cargoGood, createInventory, initialAmount,
                capacityPerGood, dailyRestockPerGood);
            validatePriceMultiplier(cargoGood, priceMultiplier);
            if (unitPrice < 0 || minProsperityLevel < 0 || minProsperityLevel > 100) throw new IllegalArgumentException("Negative sale price");
        }
    }
    public record AcquisitionEntry(String ruleId, ResourceLocation cargoGood,
                                   boolean dailyLimitEnabled,
                                   int dailyLimitPerGood,
                                   double priceMultiplier, int unitPrice,
                                   int licenseExperiencePerItem, int prosperityExperiencePerItem, int minProsperityLevel) {
        public AcquisitionEntry(String ruleId, ResourceLocation cargoGood, boolean dailyLimitEnabled,
                                int dailyLimitPerGood, double priceMultiplier, int unitPrice,
                                int licenseExperiencePerItem, int prosperityExperiencePerItem) {
            this(ruleId, cargoGood, dailyLimitEnabled, dailyLimitPerGood, priceMultiplier, unitPrice,
                licenseExperiencePerItem, prosperityExperiencePerItem, 0);
        }
        public AcquisitionEntry(String ruleId, ResourceLocation cargoGood, boolean dailyLimitEnabled,
                                int dailyLimitPerGood, double priceMultiplier) {
            this(ruleId, cargoGood, dailyLimitEnabled, dailyLimitPerGood, priceMultiplier, 0, 0, 0);
        }
        public AcquisitionEntry(String ruleId, ResourceLocation cargoGood) {
            this(ruleId, cargoGood, false, 0, 1.0D, 0, 0, 0);
        }

        public AcquisitionEntry(String ruleId, ResourceLocation cargoGood,
                                boolean dailyLimitEnabled,
                                int dailyLimitPerGood) {
            this(ruleId, cargoGood, dailyLimitEnabled, dailyLimitPerGood, 1.0D, 0, 0, 0);
        }

        public AcquisitionEntry {
            Objects.requireNonNull(cargoGood, "cargoGood");
            if (ruleId == null || !ruleId.matches("[a-z0-9_.-]+")
                || dailyLimitEnabled != (dailyLimitPerGood > 0)) {
                throw new IllegalArgumentException("Invalid acquisition entry for " + cargoGood);
            }
            validatePriceMultiplier(cargoGood, priceMultiplier);
            if (unitPrice < 0 || licenseExperiencePerItem < 0 || prosperityExperiencePerItem < 0 || minProsperityLevel < 0 || minProsperityLevel > 100)
                throw new IllegalArgumentException("Negative acquisition price or experience");
        }
    }

    private static void validatePriceMultiplier(ResourceLocation cargoGood,
                                                double priceMultiplier) {
        if (!Double.isFinite(priceMultiplier) || priceMultiplier < 0.0D
            || priceMultiplier > ResourceTableDefinition.MAX_PRICE_MULTIPLIER) {
            throw new IllegalArgumentException("Invalid price multiplier for " + cargoGood);
        }
    }

    private static void validateEntry(String ruleId, ResourceLocation cargoGood,
                                      boolean createInventory, double initialAmount,
                                      double capacityPerGood, double dailyChangePerGood) {
        Objects.requireNonNull(cargoGood, "cargoGood");
        if (ruleId == null || ruleId.isBlank()
            || !Double.isFinite(initialAmount) || initialAmount < 0.0D
            || !Double.isFinite(capacityPerGood) || capacityPerGood < 0.0D
            || !Double.isFinite(dailyChangePerGood) || dailyChangePerGood < 0.0D) {
            throw new IllegalArgumentException("Invalid resource catalogue entry for " + cargoGood);
        }
        if (createInventory) {
            if (capacityPerGood <= 0.0D || initialAmount > capacityPerGood) {
                throw new IllegalArgumentException("Invalid tracked inventory for " + cargoGood);
            }
        } else if (initialAmount != 0.0D || capacityPerGood != 0.0D
            || dailyChangePerGood != 0.0D) {
            throw new IllegalArgumentException("Stockless entry contains inventory values for " + cargoGood);
        }
    }
}
