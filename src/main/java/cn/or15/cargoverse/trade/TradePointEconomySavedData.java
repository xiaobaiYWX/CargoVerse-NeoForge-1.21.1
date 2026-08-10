package cn.or15.cargoverse.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class TradePointEconomySavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_point_economy";
    private static final int ECONOMY_DATA_VERSION = 6;

    private final Map<String, TradePointState> tradePoints = new LinkedHashMap<>();
    private final Map<String, TradePointRegistration> registrationsByTradePoint = new LinkedHashMap<>();
    private final Map<String, TradePointDynamicState> dynamicStates = new LinkedHashMap<>();

    public static TradePointEconomySavedData get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(TradePointEconomySavedData::new, TradePointEconomySavedData::load), DATA_NAME);
    }

    public static TradePointEconomySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        TradePointEconomySavedData data = new TradePointEconomySavedData();
        int dataVersion = tag.getInt("DataVersion");
        if (dataVersion >= 5) {
            ListTag list = tag.getList("TradePoints", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
                Tag element = list.get(i);
                if (element instanceof CompoundTag row) {
                    TradePointState state = TradePointState.fromTag(row);
                    data.tradePoints.put(safe(state.tradePointId()), state);
                }
            }
        }
        if (dataVersion >= 6) {
            ListTag dynamicList = tag.getList("TradePointDynamicStates", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(dynamicList.size(), SavedDataLimits.MAX_ENTRIES); i++) {
                if (dynamicList.get(i) instanceof CompoundTag row) {
                    TradePointDynamicState state = TradePointDynamicState.fromTag(row);
                    if (!state.tradePointId().isBlank()) data.dynamicStates.put(state.tradePointId(), state);
                }
            }
        }
        ListTag definitionList = tag.getList("TradePointDefinitions", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(definitionList.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag element = definitionList.get(i);
            if (element instanceof CompoundTag row) {
                String tradePointId = safe(row.getString("TradePointId"));
                String definitionId = safe(row.getString("DefinitionId"));
                String dimensionId = safe(row.getString("DimensionId"));
                BlockPos pos = row.contains("Pos", Tag.TAG_LONG) ? BlockPos.of(row.getLong("Pos")) : null;
                if (!tradePointId.isBlank() && !definitionId.isBlank() && !dimensionId.isBlank() && pos != null) {
                    data.registrationsByTradePoint.put(tradePointId, new TradePointRegistration(definitionId, dimensionId, pos));
                }
            }
        }
        return data;
    }

    public TradePointState getOrCreate(String tradePointId, long gameTime, TradePointDefinition definition) {
        String safeTradePointId = safe(tradePointId);
        TradePointState state = this.tradePoints.get(safeTradePointId);
        if (state == null) {
            if (this.tradePoints.size() >= SavedDataLimits.MAX_ENTRIES) return TradePointState.initial(safeTradePointId, gameTime, definition);
            state = TradePointState.initial(safeTradePointId, gameTime, definition);
            this.tradePoints.put(safeTradePointId, state);
            setDirty();
        }
        return state;
    }

    public void put(TradePointState state) {
        if (state == null) {
            return;
        }
        String key = safe(state.tradePointId());
        if (!this.tradePoints.containsKey(key) && this.tradePoints.size() >= SavedDataLimits.MAX_ENTRIES) return;
        this.tradePoints.put(key, state);
        setDirty();
    }

    public TradePointDynamicState dynamicState(String tradePointId) {
        return this.dynamicStates.get(safe(tradePointId));
    }

    public void putDynamicState(TradePointDynamicState state) {
        if (state == null || state.tradePointId().isBlank()) return;
        if (!this.dynamicStates.containsKey(state.tradePointId()) && this.dynamicStates.size() >= SavedDataLimits.MAX_ENTRIES) return;
        this.dynamicStates.put(state.tradePointId(), state);
        setDirty();
    }

    public void invalidateDynamicState(String tradePointId) {
        if (this.dynamicStates.remove(safe(tradePointId)) != null) setDirty();
    }

    public String definitionIdFor(String tradePointId) {
        TradePointRegistration registration = this.registrationsByTradePoint.get(safe(tradePointId));
        return registration == null ? "" : registration.definitionId();
    }

    public TradePointRegistration registrationFor(String tradePointId) {
        return this.registrationsByTradePoint.get(safe(tradePointId));
    }

    public void registerTradePoint(String tradePointId, String definitionId, String dimensionId, BlockPos pos) {
        String safeTradePointId = safe(tradePointId);
        String safeDefinitionId = safe(definitionId);
        String safeDimensionId = safe(dimensionId);
        if (safeTradePointId.isBlank() || safeDefinitionId.isBlank() || safeDimensionId.isBlank() || pos == null) {
            return;
        }
        TradePointRegistration registration = new TradePointRegistration(safeDefinitionId, safeDimensionId, pos.immutable());
        if (!this.registrationsByTradePoint.containsKey(safeTradePointId) && this.registrationsByTradePoint.size() >= SavedDataLimits.MAX_ENTRIES) return;
        TradePointRegistration current = this.registrationsByTradePoint.get(safeTradePointId);
        if (current != null && !current.definitionId().equals(safeDefinitionId)) {
            this.dynamicStates.remove(safeTradePointId);
        }
        TradePointRegistration previous = this.registrationsByTradePoint.put(safeTradePointId, registration);
        if (!registration.equals(previous)) {
            setDirty();
        }
    }

    public void unregisterTradePoint(String tradePointId, String dimensionId, BlockPos pos) {
        String safeTradePointId = safe(tradePointId);
        TradePointRegistration current = this.registrationsByTradePoint.get(safeTradePointId);
        if (current == null) {
            return;
        }
        boolean sameDimension = safe(dimensionId).equals(current.dimensionId());
        boolean samePos = pos != null && pos.equals(current.pos());
        if (sameDimension && samePos) {
            this.registrationsByTradePoint.remove(safeTradePointId);
            this.tradePoints.remove(safeTradePointId);
            this.dynamicStates.remove(safeTradePointId);
            setDirty();
        }
    }

    public CleanupResult cleanup(long gameTime, long cargoStatsRetentionTicks) {
        int removedTradePoints = 0;
        int removedCargoStats = 0;
        var pointIterator = this.tradePoints.entrySet().iterator();
        while (pointIterator.hasNext()) {
            Map.Entry<String, TradePointState> point = pointIterator.next();
            if (!this.registrationsByTradePoint.containsKey(point.getKey())) {
                pointIterator.remove();
                this.dynamicStates.remove(point.getKey());
                removedTradePoints++;
            }
        }

        if (cargoStatsRetentionTicks > 0L) {
            for (Map.Entry<String, TradePointState> point : new LinkedHashMap<>(this.tradePoints).entrySet()) {
                TradePointState state = point.getValue();
                Map<String, CargoTypeEconomyState> retained = new LinkedHashMap<>();
                for (Map.Entry<String, CargoTypeEconomyState> cargo : state.cargoTypeEconomy().entrySet()) {
                    CargoTypeEconomyState stats = cargo.getValue();
                    boolean pending = stats.pendingBuyTrades() > 0 || stats.pendingSellTrades() > 0;
                    if (!pending && expired(gameTime, stats.lastTradeGameTime(), cargoStatsRetentionTicks)) {
                        removedCargoStats++;
                    } else {
                        retained.put(cargo.getKey(), stats);
                    }
                }
                if (retained.size() != state.cargoTypeEconomy().size()) {
                    this.tradePoints.put(point.getKey(), state.withCargoTypeEconomy(retained));
                }
            }
        }

        if (removedTradePoints > 0 || removedCargoStats > 0) {
            setDirty();
        }
        return new CleanupResult(removedTradePoints, removedCargoStats);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", ECONOMY_DATA_VERSION);
        ListTag list = new ListTag();
        for (TradePointState state : this.tradePoints.values()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            list.add(state.toTag());
        }
        tag.put("TradePoints", list);
        ListTag definitionList = new ListTag();
        for (Map.Entry<String, TradePointRegistration> entry : this.registrationsByTradePoint.entrySet()) {
            if (definitionList.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = new CompoundTag();
            row.putString("TradePointId", safe(entry.getKey()));
            row.putString("DefinitionId", safe(entry.getValue().definitionId()));
            row.putString("DimensionId", safe(entry.getValue().dimensionId()));
            row.putLong("Pos", entry.getValue().pos().asLong());
            definitionList.add(row);
        }
        tag.put("TradePointDefinitions", definitionList);
        ListTag dynamicList = new ListTag();
        for (TradePointDynamicState state : this.dynamicStates.values()) {
            if (dynamicList.size() >= SavedDataLimits.MAX_ENTRIES) break;
            dynamicList.add(state.toTag());
        }
        tag.put("TradePointDynamicStates", dynamicList);
        return tag;
    }

    static long dayIndex(long gameTime, long ticksPerDay) {
        return Math.max(0L, gameTime / Math.max(1L, ticksPerDay));
    }

    private static String safe(String value) {
        String result = value == null ? "" : value.trim();
        return result.length() <= SavedDataLimits.MAX_STRING_LENGTH ? result : result.substring(0, SavedDataLimits.MAX_STRING_LENGTH);
    }

    private static boolean expired(long gameTime, long sinceGameTime, long retentionTicks) {
        return gameTime >= sinceGameTime && gameTime - sinceGameTime >= retentionTicks;
    }

    public record TradePointDynamicState(String tradePointId, int definitionSignature,
                                         int maximumListCount, double outputMultiplier,
                                         List<SaleSlot> saleSlots) {
        public TradePointDynamicState {
            tradePointId = safe(tradePointId);
            maximumListCount = Math.max(0, maximumListCount);
            outputMultiplier = Math.max(0.0D, outputMultiplier);
            saleSlots = saleSlots == null ? List.of() : List.copyOf(saleSlots);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("TradePointId", tradePointId);
            tag.putInt("DefinitionSignature", definitionSignature);
            tag.putInt("MaximumListCount", maximumListCount);
            tag.putDouble("OutputMultiplier", outputMultiplier);
            ListTag rows = new ListTag();
            for (SaleSlot slot : saleSlots) rows.add(slot.toTag());
            tag.put("SaleSlots", rows);
            return tag;
        }

        static TradePointDynamicState fromTag(CompoundTag tag) {
            List<SaleSlot> slots = new ArrayList<>();
            for (Tag value : tag.getList("SaleSlots", Tag.TAG_COMPOUND)) {
                if (value instanceof CompoundTag row) slots.add(SaleSlot.fromTag(row));
            }
            return new TradePointDynamicState(tag.getString("TradePointId"), tag.getInt("DefinitionSignature"),
                tag.getInt("MaximumListCount"), tag.getDouble("OutputMultiplier"), slots);
        }
    }

    public record SaleSlot(String cargoDefinitionId, String cargoType, int requiredProsperity,
                           boolean alwaysAvailable) {
        public SaleSlot {
            cargoDefinitionId = safe(cargoDefinitionId);
            cargoType = CargoType.normalize(cargoType);
            requiredProsperity = Math.max(0, requiredProsperity);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("CargoDefinitionId", cargoDefinitionId);
            tag.putString("CargoType", cargoType);
            tag.putInt("RequiredProsperity", requiredProsperity);
            tag.putBoolean("AlwaysAvailable", alwaysAvailable);
            return tag;
        }

        static SaleSlot fromTag(CompoundTag tag) {
            return new SaleSlot(tag.getString("CargoDefinitionId"), tag.getString("CargoType"),
                tag.getInt("RequiredProsperity"), tag.getBoolean("AlwaysAvailable"));
        }
    }

    public record TradePointRegistration(String definitionId, String dimensionId, BlockPos pos) {
    }

    public record CleanupResult(int removedTradePoints, int removedCargoTypeEconomyStates) {
    }

    public record TradePointState(
        String tradePointId,
        int prosperityLevel,
        double prosperityExperience,
        double activity,
        long totalTradeValue,
        int totalCargoBought,
        int totalCargoSold,
        long lastTradeGameTime,
        int inactiveDays,
        long pendingTradeValue,
        int pendingTradeCount,
        int pendingCargoBought,
        int pendingCargoSold,
        long lastProcessedDay,
        int[] recentDailyTradeCounts,
        Map<String, Double> inputsCargoUnits,
        Map<String, Double> outputCargoUnits,
        Map<String, CargoTypeEconomyState> cargoTypeEconomy
    ) {
        public TradePointState {
            tradePointId = safe(tradePointId);
            prosperityLevel = Math.max(0, Math.min(5, prosperityLevel));
            prosperityExperience = Math.max(0.0D, prosperityExperience);
            activity = Math.max(0.0D, Math.min(1.0D, activity));
            totalTradeValue = Math.max(0L, totalTradeValue);
            totalCargoBought = Math.max(0, totalCargoBought);
            totalCargoSold = Math.max(0, totalCargoSold);
            inactiveDays = Math.max(0, inactiveDays);
            pendingTradeValue = Math.max(0L, pendingTradeValue);
            pendingTradeCount = Math.max(0, pendingTradeCount);
            pendingCargoBought = Math.max(0, pendingCargoBought);
            pendingCargoSold = Math.max(0, pendingCargoSold);
            lastProcessedDay = Math.max(0L, lastProcessedDay);
            recentDailyTradeCounts = recentDailyTradeCounts == null ? new int[0] : Arrays.copyOf(recentDailyTradeCounts, recentDailyTradeCounts.length);
            inputsCargoUnits = immutableCargoUnitsMap(inputsCargoUnits);
            outputCargoUnits = immutableCargoUnitsMap(outputCargoUnits);
            cargoTypeEconomy = cargoTypeEconomy == null ? Map.of() : Map.copyOf(cargoTypeEconomy);
        }

        static TradePointState initial(String tradePointId, long gameTime, TradePointDefinition definition) {
            return new TradePointState(
                safe(tradePointId),
                definition == null ? TradePointDefinition.DEFAULT_INITIAL_PROSPERITY_LEVEL : definition.initialProsperityLevel(),
                definition == null ? TradePointDefinition.DEFAULT_INITIAL_PROSPERITY_EXPERIENCE : definition.initialProsperityExperience(),
                definition == null ? TradePointDefinition.DEFAULT_INITIAL_ACTIVITY : definition.initialActivity(),
                0L,
                0,
                0,
                0L,
                0,
                0L,
                0,
                0,
                0,
                dayIndex(gameTime, definition == null ? TradePointDefinition.DEFAULT_TICKS_PER_DAY : definition.ticksPerDay()),
                new int[Math.max(1, definition == null ? TradePointDefinition.DEFAULT_ACTIVITY_WINDOW_DAYS : definition.activityWindowDays())],
                initialInputsInventory(definition),
                initialOutputInventory(definition),
                Map.of()
            );
        }

        static TradePointState fromTag(CompoundTag tag) {
            Map<String, LegacyCargoTypeStats> legacyCargoTypes = new LinkedHashMap<>();
            ListTag typeList = tag.getList("CargoTypeStats", Tag.TAG_COMPOUND);
            for (Tag element : typeList) {
                if (element instanceof CompoundTag row) {
                    LegacyCargoTypeStats stats = LegacyCargoTypeStats.fromTag(row);
                    legacyCargoTypes.put(CargoType.normalize(stats.cargoType()), stats);
                }
            }

            Map<String, CargoTypeEconomyState> cargoEconomy = new LinkedHashMap<>();
            ListTag definitionList = tag.contains("CargoTypeEconomy", Tag.TAG_LIST)
                ? tag.getList("CargoTypeEconomy", Tag.TAG_COMPOUND)
                : tag.getList("CargoDefinitionStats", Tag.TAG_COMPOUND);
            for (Tag element : definitionList) {
                if (element instanceof CompoundTag row) {
                    CargoTypeEconomyState stats = CargoTypeEconomyState.fromTag(row);
                    cargoEconomy.put(CargoType.normalize(stats.cargoType()), stats);
                }
            }

            Map<String, Double> inputsCargoUnits = readCargoUnits(tag.getList("InputsCargoUnits", Tag.TAG_COMPOUND));
            Map<String, Double> outputCargoUnits = readCargoUnits(tag.getList("OutputCargoUnits", Tag.TAG_COMPOUND));

            int prosperityLevel = tag.contains("ProsperityLevel", Tag.TAG_INT)
                ? tag.getInt("ProsperityLevel")
                : 0;

            return new TradePointState(
                tag.getString("TradePointId"),
                prosperityLevel,
                tag.contains("ProsperityExperience", Tag.TAG_DOUBLE) ? Math.max(0.0D, tag.getDouble("ProsperityExperience")) : 0.0D,
                tag.contains("Activity", Tag.TAG_DOUBLE) ? tag.getDouble("Activity") : 0.0D,
                tag.getLong("TotalTradeValue"),
                tag.getInt("TotalCargoBought"),
                tag.getInt("TotalCargoSold"),
                tag.getLong("LastTradeGameTime"),
                tag.getInt("InactiveDays"),
                tag.getLong("PendingTradeValue"),
                tag.getInt("PendingTradeCount"),
                tag.getInt("PendingCargoBought"),
                tag.getInt("PendingCargoSold"),
                tag.getLong("LastProcessedDay"),
                tag.getIntArray("RecentDailyTradeCounts"),
                Map.copyOf(inputsCargoUnits),
                Map.copyOf(outputCargoUnits),
                Map.copyOf(mergeLegacyStats(cargoEconomy, legacyCargoTypes))
            );
        }

        private static Map<String, Double> readCargoUnits(ListTag list) {
            Map<String, Double> values = new LinkedHashMap<>();
            for (Tag element : list) {
                if (element instanceof CompoundTag row) {
                    String cargoType = CargoType.normalize(row.getString("CargoType"));
                    values.put(cargoType, Math.max(0.0D, row.getDouble("Units")));
                }
            }
            return values;
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("TradePointId", safe(this.tradePointId));
            tag.putInt("ProsperityLevel", Math.max(0, Math.min(5, this.prosperityLevel)));
            tag.putDouble("ProsperityExperience", Math.max(0.0D, this.prosperityExperience));
            tag.putDouble("Activity", this.activity);
            tag.putLong("TotalTradeValue", this.totalTradeValue);
            tag.putInt("TotalCargoBought", this.totalCargoBought);
            tag.putInt("TotalCargoSold", this.totalCargoSold);
            tag.putLong("LastTradeGameTime", this.lastTradeGameTime);
            tag.putInt("InactiveDays", this.inactiveDays);
            tag.putLong("PendingTradeValue", this.pendingTradeValue);
            tag.putInt("PendingTradeCount", this.pendingTradeCount);
            tag.putInt("PendingCargoBought", this.pendingCargoBought);
            tag.putInt("PendingCargoSold", this.pendingCargoSold);
            tag.putLong("LastProcessedDay", this.lastProcessedDay);
            tag.putIntArray("RecentDailyTradeCounts", this.recentDailyTradeCounts == null ? new int[0] : this.recentDailyTradeCounts);

            tag.put("InputsCargoUnits", writeCargoUnits(this.inputsCargoUnits));
            tag.put("OutputCargoUnits", writeCargoUnits(this.outputCargoUnits));

            ListTag definitionList = new ListTag();
            for (CargoTypeEconomyState stats : this.cargoTypeEconomy.values()) {
                definitionList.add(stats.toTag());
            }
            tag.put("CargoTypeEconomy", definitionList);
            return tag;
        }

        private static ListTag writeCargoUnits(Map<String, Double> values) {
            ListTag list = new ListTag();
            for (Map.Entry<String, Double> entry : values.entrySet()) {
                CompoundTag row = new CompoundTag();
                row.putString("CargoType", CargoType.normalize(entry.getKey()));
                row.putDouble("Units", Math.max(0.0D, entry.getValue()));
                list.add(row);
            }
            return list;
        }

        public double prosperity() {
            return this.prosperityLevel;
        }

        public PersistentState persistentState() {
            return new PersistentState(this.tradePointId, this.prosperityLevel);
        }

        public ActiveState activeState() {
            return new ActiveState(this.prosperityExperience, this.activity, this.inputsCargoUnits,
                this.outputCargoUnits, this.pendingTradeValue, this.pendingTradeCount,
                this.pendingCargoBought, this.pendingCargoSold);
        }

        public TradePointState withCargoTypeEconomy(Map<String, CargoTypeEconomyState> cargoTypeEconomy) {
            return new TradePointState(
                tradePointId,
                prosperityLevel,
                prosperityExperience,
                activity,
                totalTradeValue,
                totalCargoBought,
                totalCargoSold,
                lastTradeGameTime,
                inactiveDays,
                pendingTradeValue,
                pendingTradeCount,
                pendingCargoBought,
                pendingCargoSold,
                lastProcessedDay,
                recentDailyTradeCounts,
                inputsCargoUnits,
                outputCargoUnits,
                cargoTypeEconomy
            );
        }

        private static Map<String, CargoTypeEconomyState> mergeLegacyStats(
            Map<String, CargoTypeEconomyState> economy,
            Map<String, LegacyCargoTypeStats> legacy) {
            Map<String, CargoTypeEconomyState> merged = new LinkedHashMap<>(economy);
            legacy.forEach((type, old) -> merged.computeIfAbsent(type, ignored ->
                CargoTypeEconomyState.empty(type).withTotals(old.boughtCount(), old.soldCount(), old.tradeValue(), old.lastTradeGameTime())));
            return merged;
        }

        private static Map<String, Double> immutableCargoUnitsMap(Map<String, Double> source) {
            if (source == null || source.isEmpty()) {
                return Map.of();
            }
            Map<String, Double> out = new LinkedHashMap<>();
            for (Map.Entry<String, Double> entry : source.entrySet()) {
                out.put(CargoType.normalize(entry.getKey()), Math.max(0.0D, entry.getValue() == null ? 0.0D : entry.getValue()));
            }
            return Map.copyOf(out);
        }

        private static Map<String, Double> initialInputsInventory(TradePointDefinition definition) {
            if (definition == null) return Map.of();
            Map<String, Double> out = new LinkedHashMap<>();
            definition.consumedResources().forEach((type, resource) -> {
                if (resource.inventory().enabled()) {
                    out.put(type, (double) Math.min(resource.inventory().initial(), resource.inventory().max()));
                }
            });
            return Map.copyOf(out);
        }

        private static Map<String, Double> initialOutputInventory(TradePointDefinition definition) {
            if (definition == null) return Map.of();
            Map<String, Double> out = new LinkedHashMap<>();
            definition.outputResources().keySet().forEach(type -> out.put(type, 0.0D));
            return Map.copyOf(out);
        }
    }

    public record PersistentState(String tradePointUuid, int prosperityLevel) {
        public PersistentState {
            tradePointUuid = safe(tradePointUuid);
            prosperityLevel = Math.max(0, prosperityLevel);
        }
    }

    public record ActiveState(double prosperityExperience, double activity,
                              Map<String, Double> inputsCargoUnits, Map<String, Double> outputCargoUnits,
                              long pendingTradeValue, int pendingTradeCount,
                              int pendingCargoBought, int pendingCargoSold) {
    }

    private record LegacyCargoTypeStats(
        String cargoType,
        int boughtCount,
        int soldCount,
        long tradeValue,
        long lastTradeGameTime
    ) {
        static LegacyCargoTypeStats empty(String cargoType) {
            return new LegacyCargoTypeStats(CargoType.normalize(cargoType), 0, 0, 0L, 0L);
        }

        static LegacyCargoTypeStats fromTag(CompoundTag tag) {
            return new LegacyCargoTypeStats(
                CargoType.normalize(tag.getString("CargoType")),
                tag.getInt("BoughtCount"),
                tag.getInt("SoldCount"),
                tag.getLong("TradeValue"),
                tag.getLong("LastTradeGameTime")
            );
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("CargoType", CargoType.normalize(this.cargoType));
            tag.putInt("BoughtCount", this.boughtCount);
            tag.putInt("SoldCount", this.soldCount);
            tag.putLong("TradeValue", this.tradeValue);
            tag.putLong("LastTradeGameTime", this.lastTradeGameTime);
            return tag;
        }
    }

    public record CargoTypeEconomyState(
        String cargoType,
        double buyModifier,
        double sellModifier,
        double previousBuyModifier,
        double previousSellModifier,
        int pendingBuyTrades,
        int pendingSellTrades,
        int boughtCount,
        int soldCount,
        long tradeValue,
        long lastTradeGameTime
    ) {
        static CargoTypeEconomyState empty(String cargoType) {
            return new CargoTypeEconomyState(CargoType.normalize(cargoType), 1.0D, 1.0D, 1.0D, 1.0D, 0, 0, 0, 0, 0L, 0L);
        }

        static CargoTypeEconomyState fromTag(CompoundTag tag) {
            return new CargoTypeEconomyState(
                CargoType.normalize(tag.getString("CargoType")),
                tag.contains("BuyModifier", Tag.TAG_DOUBLE) ? tag.getDouble("BuyModifier") : 1.0D,
                tag.contains("SellModifier", Tag.TAG_DOUBLE) ? tag.getDouble("SellModifier") : 1.0D,
                tag.contains("PreviousBuyModifier", Tag.TAG_DOUBLE) ? tag.getDouble("PreviousBuyModifier") : 1.0D,
                tag.contains("PreviousSellModifier", Tag.TAG_DOUBLE) ? tag.getDouble("PreviousSellModifier") : 1.0D,
                tag.getInt("PendingBuyTrades"),
                tag.getInt("PendingSellTrades"),
                tag.getInt("BoughtCount"),
                tag.getInt("SoldCount"),
                tag.getLong("TradeValue"),
                tag.getLong("LastTradeGameTime")
            );
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("CargoType", CargoType.normalize(this.cargoType));
            tag.putDouble("BuyModifier", this.buyModifier);
            tag.putDouble("SellModifier", this.sellModifier);
            tag.putDouble("PreviousBuyModifier", this.previousBuyModifier);
            tag.putDouble("PreviousSellModifier", this.previousSellModifier);
            tag.putInt("PendingBuyTrades", this.pendingBuyTrades);
            tag.putInt("PendingSellTrades", this.pendingSellTrades);
            tag.putInt("BoughtCount", this.boughtCount);
            tag.putInt("SoldCount", this.soldCount);
            tag.putLong("TradeValue", this.tradeValue);
            tag.putLong("LastTradeGameTime", this.lastTradeGameTime);
            return tag;
        }

        CargoTypeEconomyState withTotals(int bought, int sold, long value, long lastTrade) {
            return new CargoTypeEconomyState(cargoType, buyModifier, sellModifier, previousBuyModifier,
                previousSellModifier, pendingBuyTrades, pendingSellTrades, bought, sold, value, lastTrade);
        }
    }
}
