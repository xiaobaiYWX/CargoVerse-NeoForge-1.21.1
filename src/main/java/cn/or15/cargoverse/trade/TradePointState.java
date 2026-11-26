package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import java.util.*;

public record TradePointState(String tradePointId, int prosperityLevel, double prosperityExperience,
    long totalTradeValue, int totalCargoBought, int totalCargoSold, long lastTradeGameTime,
    long currentDayTradeValue, long lastSettledDay, TradePointResourceCatalog resourceCatalog,
    Map<String, Double> outputCargoUnits,
    Map<String, Integer> currentDayAcquisitionUnits,
    Map<String, Integer> currentDayShopSales,
    Map<String, ItemMarketEconomyState> cargoGoodEconomy, TradePointSupplyProgress supply) {
    public TradePointState(String tradePointId, int prosperityLevel, double prosperityExperience,
        long totalTradeValue, int totalCargoBought, int totalCargoSold, long lastTradeGameTime,
        long currentDayTradeValue, long lastSettledDay, TradePointResourceCatalog resourceCatalog,
        Map<String, Double> outputCargoUnits, Map<String, Integer> currentDayAcquisitionUnits,
        Map<String, Integer> currentDayShopSales, Map<String, ItemMarketEconomyState> cargoGoodEconomy) {
        this(tradePointId, prosperityLevel, prosperityExperience, totalTradeValue, totalCargoBought, totalCargoSold,
            lastTradeGameTime, currentDayTradeValue, lastSettledDay, resourceCatalog, outputCargoUnits,
            currentDayAcquisitionUnits, currentDayShopSales, cargoGoodEconomy, TradePointSupplyProgress.EMPTY);
    }
    public TradePointState {
        tradePointId = TradePointStateSupport.safe(tradePointId);
        prosperityLevel = Math.max(0, Math.min(100, prosperityLevel));
        prosperityExperience = finite(prosperityExperience);
        totalTradeValue = Math.max(0,totalTradeValue);
        totalCargoBought = Math.max(0,totalCargoBought); totalCargoSold = Math.max(0,totalCargoSold);
        currentDayTradeValue = Math.max(0L, currentDayTradeValue);
        lastSettledDay = Math.max(0L, lastSettledDay);
        Objects.requireNonNull(resourceCatalog);
        Objects.requireNonNull(supply);
        outputCargoUnits = TradePointStateSupport.immutableCargoUnits(outputCargoUnits);
        if (!resourceCatalog.trackedSaleGoods().equals(outputCargoUnits.keySet()))
            throw new IllegalArgumentException("Stock keys must exactly match tracked resource-table entries");
        currentDayAcquisitionUnits = dailyAcquisitions(
            currentDayAcquisitionUnits, resourceCatalog);
        currentDayShopSales = dailyShopSales(currentDayShopSales);
        cargoGoodEconomy = Map.copyOf(cargoGoodEconomy);
    }
    static TradePointState initial(String id, long time, TradePointDefinition definition) {
        var snapshot = CargoDataReloadListener.INSTANCE.snapshot();
        var config = Objects.requireNonNull(definition, "definition");
        var catalog = config.resourceTable() == null ? TradePointResourceCatalog.EMPTY
            : snapshot.resourceTables().resolve(config.resourceTable()).orElseThrow(() ->
                new IllegalStateException("Missing resource table " + config.resourceTable()
                    + " for trade point " + config.id()));
        return initial(id,time,config,catalog);
    }
    static TradePointState empty(String id, long time) {
        return new TradePointState(id, 0, 0, 0, 0, 0, 0, 0,
            TradePointStateSupport.dayIndex(time,
                TradePointDefinition.DEFAULT_TICKS_PER_DAY),
            TradePointResourceCatalog.EMPTY, Map.of(), Map.of(), Map.of(),
            Map.of());
    }
    static TradePointState initial(String id,long time,TradePointDefinition config,TradePointResourceCatalog catalog) {
        return new TradePointState(id,config.initialProsperityLevel(),0,0,0,0,0,0,
            TradePointStateSupport.dayIndex(time,config.ticksPerDay()),catalog,
            catalog.initialSaleInventory(), Map.of(), Map.of(), Map.of());
    }
    private static double finite(double value) { return !Double.isFinite(value) || value < 0 ? 0 : value; }
    public Optional<TradePointResourceCatalog.SaleEntry> sale(String good) {
        return resourceCatalog.sale(good).filter(row -> row.minProsperityLevel() <= prosperityLevel);
    }

    public Optional<TradePointResourceCatalog.AcquisitionEntry> acquisition(String good) {
        return resourceCatalog.acquisition(good).filter(row -> row.minProsperityLevel() <= prosperityLevel);
    }

    public List<TradePointResourceCatalog.SaleEntry> sales() {
        return resourceCatalog.sales().stream().filter(row -> row.minProsperityLevel() <= prosperityLevel).toList();
    }

    public List<TradePointResourceCatalog.AcquisitionEntry> acquisitions() {
        return resourceCatalog.acquisitions().stream().filter(row -> row.minProsperityLevel() <= prosperityLevel).toList();
    }

    public List<String> saleGoods() {
        return sales().stream().map(row -> row.cargoGood().toString()).toList();
    }

    public List<String> acquisitionGoods() {
        return acquisitions().stream().map(row -> row.cargoGood().toString()).toList();
    }

    TradePointState withLifetimeTotals(TradePointState previous) {
        return new TradePointState(tradePointId, prosperityLevel, prosperityExperience,
            previous.totalTradeValue(), previous.totalCargoBought(), previous.totalCargoSold(),
            previous.lastTradeGameTime(), currentDayTradeValue, lastSettledDay, resourceCatalog,
            outputCargoUnits, currentDayAcquisitionUnits, currentDayShopSales, cargoGoodEconomy, supply);
    }

    TradePointState withSupply(int level, TradePointSupplyProgress progress) {
        return new TradePointState(tradePointId, level, 0, totalTradeValue, totalCargoBought,
            totalCargoSold, lastTradeGameTime, currentDayTradeValue, lastSettledDay,
            resourceCatalog, outputCargoUnits, currentDayAcquisitionUnits, currentDayShopSales, cargoGoodEconomy, progress);
    }

    public double prosperity() { return prosperityLevel; }
    public TradePointState withCargoGoodEconomy(Map<String,ItemMarketEconomyState> economy) {
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,currentDayTradeValue,lastSettledDay,resourceCatalog,outputCargoUnits,currentDayAcquisitionUnits,currentDayShopSales,economy,supply);
    }
    public TradePointState withOutputInventory(Map<String,Double> outputs) {
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,currentDayTradeValue,lastSettledDay,resourceCatalog,outputs,currentDayAcquisitionUnits,currentDayShopSales,cargoGoodEconomy,supply);
    }
    public TradePointState withCurrentDayAcquisitionUnits(
        Map<String,Integer> acquisitions) {
        return new TradePointState(tradePointId,prosperityLevel,
            prosperityExperience,totalTradeValue,totalCargoBought,
            totalCargoSold,lastTradeGameTime,currentDayTradeValue,
            lastSettledDay,resourceCatalog,outputCargoUnits,acquisitions,
            currentDayShopSales,cargoGoodEconomy,supply);
    }
    public TradePointState withCurrentDayShopSales(Map<String,Integer> sales) {
        return new TradePointState(tradePointId,prosperityLevel,
            prosperityExperience,totalTradeValue,totalCargoBought,
            totalCargoSold,lastTradeGameTime,currentDayTradeValue,
            lastSettledDay,resourceCatalog,outputCargoUnits,
            currentDayAcquisitionUnits,sales,cargoGoodEconomy,supply);
    }
    private static Map<String,Integer> dailyAcquisitions(
        Map<String,Integer> values, TradePointResourceCatalog catalog) {
        Map<String,Integer> result = new LinkedHashMap<>();
        if (values != null) values.forEach((good, units) -> {
            var acquisition = catalog.acquisition(good).orElseThrow(() ->
                new IllegalArgumentException(
                    "Daily acquisition key is not in the resource catalogue: "
                        + good));
            int safeUnits = units == null ? -1 : units;
            // Stored counters are native pcs/mB; the catalogue limit is in operation units.
            // The transactional check owns the exact item's frozen denominator.
            if (!acquisition.dailyLimitEnabled() || safeUnits < 0) {
                throw new IllegalArgumentException(
                    "Invalid daily acquisition count for " + good);
            }
            if (safeUnits > 0) result.put(good, safeUnits);
        });
        return Collections.unmodifiableMap(result);
    }
    private static Map<String,Integer> dailyShopSales(
        Map<String,Integer> values) {
        if (values == null || values.isEmpty()) return Map.of();
        if (values.size() > 256) {
            throw new IllegalArgumentException("Too many daily shop sales");
        }
        Map<String,Integer> result = new LinkedHashMap<>();
        values.forEach((offer, units) -> {
            int safeUnits = units == null ? -1 : units;
            if (offer == null || !offer.matches("[a-z0-9_.-]+")
                || safeUnits <= 0 || result.putIfAbsent(offer, safeUnits) != null) {
                throw new IllegalArgumentException(
                    "Invalid daily shop sale for " + offer);
            }
        });
        return Collections.unmodifiableMap(result);
    }
}
