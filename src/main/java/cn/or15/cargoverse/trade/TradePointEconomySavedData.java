package cn.or15.cargoverse.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Map;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import cn.or15.cargoverse.maintenance.SavedDataLimits;

/** SavedData lifecycle adapter over dedicated trade-point persistence stores. */
public final class TradePointEconomySavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_point_economy";

    private final TradePointStateStore states = new TradePointStateStore();
    private final TradePointRegistrationStore registrations = new TradePointRegistrationStore();
    private static final int MAX_TERMINALS = 512;
    private final Map<String, Set<BlockPos>> terminalPositions = new LinkedHashMap<>();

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
        if (TradePointStateCodec.accepts(tag)) {
            ListTag rows = tag.getList("TerminalBindings", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); i++) {
                CompoundTag row = rows.getCompound(i);
                String id = TradePointIds.normalize(row.getString("TradePointId"));
                if (id.isBlank()) continue;
                long[] positions = row.getLongArray("Positions");
                Set<BlockPos> members = new LinkedHashSet<>();
                for (int k = 0; k < Math.min(positions.length, MAX_TERMINALS); k++)
                    members.add(BlockPos.of(positions[k]));
                if (!members.isEmpty()) data.terminalPositions.put(id, members);
            }
        }
        if (TradePointStateCodec.needsRewrite(tag)) data.setDirty();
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

    public TradePointState currentState(String tradePointId) {
        return this.states.current(tradePointId);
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

    boolean replaceDefinition(String tradePointId, TradePointRegistration registration, TradePointState initial) {
        var old = registrations.get(tradePointId);
        if (old != null && (!old.dimensionId().equals(registration.dimensionId())
            || !old.pos().equals(registration.pos()))) return false;
        if (!states.contains(tradePointId) && !states.hasCapacity()) return false;
        var change = registrations.register(tradePointId, registration, false);
        if (!registration.equals(registrations.get(tradePointId))) return false;
        boolean stateChanged = states.put(initial);
        if (change.changed() || stateChanged) setDirty();
        return true;
    }

    public Set<BlockPos> boundTerminals(String id) {
        return Set.copyOf(terminalPositions.getOrDefault(id, Set.of()));
    }

    public boolean addTerminal(String id, BlockPos pos) {
        if (id.isBlank() || (!terminalPositions.containsKey(id)
            && terminalPositions.size() >= SavedDataLimits.MAX_ENTRIES)) return false;
        Set<BlockPos> members = terminalPositions.computeIfAbsent(id, key -> new LinkedHashSet<>());
        if (members.contains(pos)) return true;
        if (members.size() >= MAX_TERMINALS) return false;
        members.add(pos.immutable());
        setDirty();
        return true;
    }

    public void removeTerminal(String id, BlockPos pos) {
        Set<BlockPos> members = terminalPositions.get(id);
        if (members == null || !members.remove(pos)) return;
        if (members.isEmpty()) terminalPositions.remove(id);
        setDirty();
    }

    public void unregisterTradePoint(String tradePointId, String dimensionId, BlockPos pos) {
        if (!this.registrations.unregister(tradePointId, dimensionId, pos)) return;
        this.states.remove(tradePointId);
        terminalPositions.remove(tradePointId);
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
        TradePointStateCodec.encode(tag, this.states.snapshot(), this.registrations.snapshot());
        ListTag bindings = new ListTag();
        terminalPositions.forEach((id, members) -> {
            var row = new CompoundTag();
            row.putString("TradePointId", id);
            row.putLongArray("Positions", members.stream().mapToLong(BlockPos::asLong).toArray());
            bindings.add(row);
        });
        tag.put("TerminalBindings", bindings);
        return tag;
    }

    static long dayIndex(long gameTime, long ticksPerDay) {
        return TradePointStateSupport.dayIndex(gameTime, ticksPerDay);
    }
}
