package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Map;

/** SavedData lifecycle adapter over dedicated trade-point persistence stores. */
public final class TradePointEconomySavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_point_economy";

    private final TradePointStateStore states = new TradePointStateStore();
    private final TradePointRegistrationStore registrations = new TradePointRegistrationStore();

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
        if (tag.getInt("DataVersion") == 9
            || tag.getInt("DataVersion") == 10
            || tag.getInt("DataVersion") == 11
            || tag.getInt("DataVersion") == 12) data.setDirty();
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

    public String definitionIdFor(String tradePointId) {
        TradePointRegistration registration = this.registrations.get(tradePointId);
        return registration == null ? "" : registration.definitionId();
    }

    public TradePointRegistration registrationFor(String tradePointId) {
        return this.registrations.get(tradePointId);
    }

    /** Read-only world directory used by systems that select an existing instance. */
    public Map<String, TradePointRegistration> registrations() {
        return this.registrations.snapshot();
    }

    public void registerTradePoint(String tradePointId, TradePointRegistration registration) {
        TradePointRegistrationStore.Change change =
            this.registrations.register(tradePointId, registration);
        if (change.definitionChanged()) this.states.remove(tradePointId);
        if (change.changed()) setDirty();
    }

    public void unregisterTradePoint(String tradePointId, String dimensionId, BlockPos pos) {
        if (!this.registrations.unregister(tradePointId, dimensionId, pos)) return;
        this.states.remove(tradePointId);
        setDirty();
    }

    public TradePointCleanupResult cleanup(long gameTime, long cargoStatsRetentionTicks) {
        TradePointCleanupResult result = TradePointStateCleanup.cleanup(
            this.states, this.registrations, gameTime, cargoStatsRetentionTicks);
        if (result.removedTradePoints() > 0 || result.removedCargoGoodEconomyStates() > 0) setDirty();
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return TradePointStateCodec.encode(tag, this.states.snapshot(), this.registrations.snapshot());
    }

    static long dayIndex(long gameTime, long ticksPerDay) {
        return TradePointStateSupport.dayIndex(gameTime, ticksPerDay);
    }
}
