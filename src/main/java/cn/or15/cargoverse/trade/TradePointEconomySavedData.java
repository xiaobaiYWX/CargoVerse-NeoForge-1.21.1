package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** SavedData lifecycle adapter over dedicated trade-point persistence stores. */
public final class TradePointEconomySavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_point_economy";

    private final TradePointStateStore states = new TradePointStateStore();
    private final TradePointRegistrationStore registrations = new TradePointRegistrationStore();
    private final TradePointDynamicStateStore dynamicStates = new TradePointDynamicStateStore();

    public static TradePointEconomySavedData get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        MinecraftServer server = serverLevel.getServer();
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(TradePointEconomySavedData::new, TradePointEconomySavedData::load), DATA_NAME);
    }

    public static TradePointEconomySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        TradePointEconomySavedData data = new TradePointEconomySavedData();
        TradePointStateCodec.Snapshot snapshot = TradePointStateCodec.decode(tag);
        data.states.load(snapshot.states());
        data.registrations.load(snapshot.registrations());
        data.dynamicStates.load(snapshot.dynamicStates());
        return data;
    }

    public TradePointState getOrCreate(String tradePointId, long gameTime, TradePointDefinition definition) {
        boolean existed = this.states.contains(tradePointId);
        TradePointState state = this.states.getOrCreate(tradePointId, gameTime, definition);
        if (!existed && this.states.contains(tradePointId)) setDirty();
        return state;
    }

    public void put(TradePointState state) {
        if (this.states.put(state)) setDirty();
    }

    public TradePointDynamicState dynamicState(String tradePointId) {
        return this.dynamicStates.get(tradePointId);
    }

    public void putDynamicState(TradePointDynamicState state) {
        if (this.dynamicStates.put(state)) setDirty();
    }

    public void invalidateDynamicState(String tradePointId) {
        if (this.dynamicStates.remove(tradePointId)) setDirty();
    }

    public String definitionIdFor(String tradePointId) {
        TradePointRegistration registration = this.registrations.get(tradePointId);
        return registration == null ? "" : registration.definitionId();
    }

    public TradePointRegistration registrationFor(String tradePointId) {
        return this.registrations.get(tradePointId);
    }

    public void registerTradePoint(String tradePointId, String definitionId,
                                   String dimensionId, BlockPos pos) {
        TradePointRegistrationStore.Change change =
            this.registrations.register(tradePointId, definitionId, dimensionId, pos);
        if (change.definitionChanged()) this.dynamicStates.remove(tradePointId);
        if (change.changed()) setDirty();
    }

    public void unregisterTradePoint(String tradePointId, String dimensionId, BlockPos pos) {
        if (!this.registrations.unregister(tradePointId, dimensionId, pos)) return;
        this.states.remove(tradePointId);
        this.dynamicStates.remove(tradePointId);
        setDirty();
    }

    public TradePointCleanupResult cleanup(long gameTime, long cargoStatsRetentionTicks) {
        TradePointCleanupResult result = TradePointStateCleanup.cleanup(
            this.states, this.registrations, this.dynamicStates, gameTime, cargoStatsRetentionTicks);
        if (result.removedTradePoints() > 0 || result.removedCargoTypeEconomyStates() > 0) setDirty();
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return TradePointStateCodec.encode(tag, this.states.snapshot(),
            this.registrations.snapshot(), this.dynamicStates.snapshot());
    }

    static long dayIndex(long gameTime, long ticksPerDay) {
        return TradePointStateSupport.dayIndex(gameTime, ticksPerDay);
    }
}
