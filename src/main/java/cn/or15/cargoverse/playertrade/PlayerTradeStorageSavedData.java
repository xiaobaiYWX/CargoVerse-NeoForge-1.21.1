package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;

/** Exclusive receiver addresses, never native contents or cached Create controller addresses. */
public final class PlayerTradeStorageSavedData extends SavedData {
    public static final int MAX_VAULTS = 3, MAX_TANKS = 5;
    public static final int MAX_RECEIVERS = MAX_VAULTS + MAX_TANKS;
    private final Map<UUID, List<Binding>> bindings = new LinkedHashMap<>();

    public static PlayerTradeStorageSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(PlayerTradeStorageSavedData::new, PlayerTradeStorageSavedData::load),
            "cargoverse_player_trade_vault_receivers");
    }
    public List<Binding> bindings(UUID core) { return List.copyOf(bindings.getOrDefault(core, List.of())); }
    public Binding binding(UUID core, BlockPos receiver) {
        return bindings(core).stream().filter(value -> value.receiver.equals(receiver)).findFirst().orElse(null);
    }
    public static int limit(PlayerWarehouseType type) {
        return type == PlayerWarehouseType.SOLID ? MAX_VAULTS : type == PlayerWarehouseType.LIQUID ? MAX_TANKS : 0;
    }
    public static PlayerWarehouseType typeAt(ServerLevel level, BlockPos anchor) {
        if (!loaded(level, anchor)) return null;
        var state = level.getBlockState(anchor);
        if (state.is(AllBlocks.ITEM_VAULT.get())) return PlayerWarehouseType.SOLID;
        if (state.is(AllBlocks.FLUID_TANK.get())) return PlayerWarehouseType.LIQUID;
        return null;
    }
    /** Empty means this new address can be bound. Unloaded reservations still count against the limit. */
    public String rejection(ServerLevel level, UUID core, Binding binding) {
        if (core == null || binding == null || !binding.dimension.equals(level.dimension().location().toString()))
            return "vault_unavailable";
        var shape = Shape.capture(level, binding.anchor, binding.type);
        if (shape == null) return "vault_unavailable";
        for (var entry : bindings.entrySet()) for (var other : entry.getValue()) {
            if (!binding.dimension.equals(other.dimension)) continue;
            if (binding.receiver.equals(other.receiver) || shape.contains(other.anchor))
                return entry.getKey().equals(core) ? "storage_duplicate" : "already_bound_other";
        }
        if (bindings(core).stream().filter(value -> value.type == binding.type).count() >= limit(binding.type))
            return binding.type == PlayerWarehouseType.SOLID ? "vault_limit" : "tank_limit";
        return "";
    }
    public boolean bind(ServerLevel level, UUID core, Binding binding) {
        if (!rejection(level, core, binding).isEmpty()) return false;
        bindings.computeIfAbsent(core, ignored -> new ArrayList<>()).add(binding);
        setDirty(); return true;
    }
    private boolean conflicts(UUID core, Binding binding, Shape shape) {
        // Even unloaded competitors reserve their anchor; merging across trade points suspends both.
        return bindings.entrySet().stream().anyMatch(entry -> !entry.getKey().equals(core)
            && entry.getValue().stream().anyMatch(other -> binding.dimension.equals(other.dimension)
                && shape.contains(other.anchor)));
    }
    public List<BlockEntity> resolve(ServerLevel level, UUID core, PlayerWarehouseType type) {
        var ownerCore = PlayerTradePointSavedData.get(level).resolve(level, core);
        if (ownerCore == null) return List.of();
        var roots = new LinkedHashMap<BlockPos, BlockEntity>();
        for (var binding : bindings(core)) {
            if (binding.type != type || !binding.dimension.equals(level.dimension().location().toString())
                || !loaded(level, binding.receiver) || !PlayerTradeFacilityAccess.isStatic(level, binding.receiver)
                || !(level.getBlockEntity(binding.receiver) instanceof PlayerTradeVaultReceiverBlockEntity receiver)
                || !core.equals(receiver.tradePointId()) || !binding.anchor.equals(receiver.storagePosition())
                || !ownerCore.isBoundComponent(PlayerTradePointComponentType.VAULT_RECEIVER, binding.receiver)) continue;
            var shape = Shape.capture(level, binding.anchor, type);
            if (shape == null || conflicts(core, binding, shape)) continue;
            // Two formerly separate stores can merge inside one trade point: count their contents once.
            roots.putIfAbsent(shape.controller, level.getBlockEntity(shape.controller));
        }
        return List.copyOf(roots.values());
    }
    public void unbind(UUID core, BlockPos receiver) {
        var rows = bindings.get(core);
        if (rows == null || !rows.removeIf(value -> value.receiver.equals(receiver))) return;
        if (rows.isEmpty()) bindings.remove(core);
        setDirty();
    }
    public void unbind(UUID core) { if (core != null && bindings.remove(core) != null) setDirty(); }
    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
    static PlayerTradeStorageSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new PlayerTradeStorageSavedData();
        var rows = tag.getList("Receivers", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), 100000); i++) {
            var row = rows.getCompound(i);
            if (!row.hasUUID("Core") || !row.contains("Receiver", Tag.TAG_LONG) || !row.contains("Anchor", Tag.TAG_LONG)) continue;
            var type = PlayerWarehouseType.fromSaved(row.getString("Type"));
            if (limit(type) == 0) continue;
            var entries = data.bindings.computeIfAbsent(row.getUUID("Core"), ignored -> new ArrayList<>());
            var address = new Binding(row.getString("Dimension"), BlockPos.of(row.getLong("Receiver")),
                BlockPos.of(row.getLong("Anchor")), type);
            if (entries.stream().filter(value -> value.type == type).count() < limit(type)
                && entries.stream().noneMatch(value -> value.receiver.equals(address.receiver))) entries.add(address);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var rows = new ListTag();
        bindings.forEach((core, entries) -> entries.forEach(binding -> {
            var row = new CompoundTag(); row.putUUID("Core", core);
            row.putString("Dimension", binding.dimension); row.putLong("Receiver", binding.receiver.asLong());
            row.putLong("Anchor", binding.anchor.asLong()); row.putString("Type", binding.type.id()); rows.add(row);
        }));
        tag.put("Receivers", rows); return tag;
    }
    public record Binding(String dimension, BlockPos receiver, BlockPos anchor, PlayerWarehouseType type) {
        public Binding { receiver = receiver.immutable(); anchor = anchor.immutable(); }
    }
    private record Shape(BlockPos controller, BlockPos maximum) {
        boolean contains(BlockPos pos) {
            return pos.getX() >= controller.getX() && pos.getX() <= maximum.getX()
                && pos.getY() >= controller.getY() && pos.getY() <= maximum.getY()
                && pos.getZ() >= controller.getZ() && pos.getZ() <= maximum.getZ();
        }
        static Shape capture(ServerLevel level, BlockPos anchor, PlayerWarehouseType type) {
            if (!loaded(level, anchor) || !PlayerTradeFacilityAccess.isStatic(level, anchor)
                || typeAt(level, anchor) != type) return null;
            BlockPos root;
            if (type == PlayerWarehouseType.SOLID && level.getBlockEntity(anchor) instanceof ItemVaultBlockEntity part)
                root = part.getController();
            else if (type == PlayerWarehouseType.LIQUID && level.getBlockEntity(anchor) instanceof FluidTankBlockEntity part)
                root = part.getController();
            else return null;
            if (root == null || !loaded(level, root) || !PlayerTradeFacilityAccess.isStatic(level, root)) return null;
            BlockPos maximum;
            if (type == PlayerWarehouseType.SOLID && level.getBlockEntity(root) instanceof ItemVaultBlockEntity vault) {
                int width = vault.getWidth(), length = vault.getHeight();
                Direction.Axis axis = vault.getMainConnectionAxis();
                if (width < 1 || width > 3 || length < 1 || length > width * 3 || axis == Direction.Axis.Y) return null;
                maximum = root.offset(axis == Direction.Axis.X ? length - 1 : width - 1,
                    width - 1, axis == Direction.Axis.Z ? length - 1 : width - 1);
            } else if (type == PlayerWarehouseType.LIQUID && level.getBlockEntity(root) instanceof FluidTankBlockEntity tank) {
                int width = tank.getWidth(), height = tank.getHeight();
                if (width < 1 || width > tank.getMaxWidth() || height < 1
                    || height > tank.getMaxLength(Direction.Axis.Y, width) || !tank.hasTank()) return null;
                maximum = root.offset(width - 1, height - 1, width - 1);
            } else return null;
            var shape = new Shape(root.immutable(), maximum);
            if (!shape.contains(anchor)) return null;
            for (BlockPos pos : BlockPos.betweenClosed(root, maximum)) {
                if (!loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos) || typeAt(level, pos) != type) return null;
                var member = level.getBlockEntity(pos);
                BlockPos controller = member instanceof ItemVaultBlockEntity vault ? vault.getController()
                    : member instanceof FluidTankBlockEntity tank ? tank.getController() : null;
                if (!root.equals(controller)) return null;
            }
            return shape;
        }
    }
}
