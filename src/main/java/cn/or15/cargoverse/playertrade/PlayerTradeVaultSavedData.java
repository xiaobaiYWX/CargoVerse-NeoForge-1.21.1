package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Exclusive receiver addresses only. Vault shape/contents remain owned by Create. */
public final class PlayerTradeVaultSavedData extends SavedData {
    private final Map<UUID, Binding> bindings = new LinkedHashMap<>();
    public static PlayerTradeVaultSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(PlayerTradeVaultSavedData::new, PlayerTradeVaultSavedData::load),
            "cargoverse_player_trade_vault_receivers");
    }
    public Binding binding(UUID core) { return core == null ? null : bindings.get(core); }
    public boolean bind(ServerLevel level, UUID core, Binding binding) {
        if (core == null || binding == null || bindings.containsKey(core)) return false;
        var shape = Shape.capture(level, binding.anchor);
        if (shape == null || conflicts(core, binding, shape)) return false;
        bindings.put(core, binding); setDirty(); return true;
    }
    private boolean conflicts(UUID core, Binding binding, Shape shape) {
        // Even unloaded competitors reserve their attached vault block. A merge cannot expose shared stock.
        return bindings.entrySet().stream().anyMatch(entry -> !entry.getKey().equals(core)
            && binding.dimension.equals(entry.getValue().dimension) && shape.contains(entry.getValue().anchor));
    }
    public ItemVaultBlockEntity resolve(ServerLevel level, UUID core) {
        var binding = binding(core);
        if (binding == null || !binding.dimension.equals(level.dimension().location().toString())
            || !loaded(level, binding.receiver) || !PlayerTradeFacilityAccess.isStatic(level, binding.receiver)
            || !(level.getBlockEntity(binding.receiver) instanceof PlayerTradeVaultReceiverBlockEntity receiver)
            || !core.equals(receiver.tradePointId()) || !binding.anchor.equals(receiver.vaultPosition())) return null;
        var ownerCore = PlayerTradePointSavedData.get(level).resolve(level, core);
        if (ownerCore == null || !ownerCore.isBoundComponent(PlayerTradePointComponentType.VAULT_RECEIVER,
            binding.receiver)) return null;
        var shape = Shape.capture(level, binding.anchor);
        if (shape == null || conflicts(core, binding, shape)) return null;
        return (ItemVaultBlockEntity) level.getBlockEntity(shape.controller);
    }
    public void unbind(UUID core) { if (core != null && bindings.remove(core) != null) setDirty(); }
    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
    private static PlayerTradeVaultSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new PlayerTradeVaultSavedData();
        var rows = tag.getList("Receivers", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), 100000); i++) {
            var row = rows.getCompound(i);
            if (!row.hasUUID("Core") || !row.contains("Receiver", Tag.TAG_LONG) || !row.contains("Anchor", Tag.TAG_LONG)) continue;
            data.bindings.putIfAbsent(row.getUUID("Core"), new Binding(row.getString("Dimension"),
                BlockPos.of(row.getLong("Receiver")), BlockPos.of(row.getLong("Anchor"))));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var rows = new ListTag();
        bindings.forEach((core, binding) -> {
            var row = new CompoundTag(); row.putUUID("Core", core);
            row.putString("Dimension", binding.dimension); row.putLong("Receiver", binding.receiver.asLong());
            row.putLong("Anchor", binding.anchor.asLong()); rows.add(row);
        });
        tag.put("Receivers", rows); return tag;
    }
    public record Binding(String dimension, BlockPos receiver, BlockPos anchor) {
        public Binding { receiver = receiver.immutable(); anchor = anchor.immutable(); }
    }
    /** Re-resolve from the attached block, so split/merge never follows a stale Create controller. */
    private record Shape(BlockPos controller, BlockPos maximum) {
        boolean contains(BlockPos pos) {
            return pos.getX() >= controller.getX() && pos.getX() <= maximum.getX()
                && pos.getY() >= controller.getY() && pos.getY() <= maximum.getY()
                && pos.getZ() >= controller.getZ() && pos.getZ() <= maximum.getZ();
        }
        static Shape capture(ServerLevel level, BlockPos anchor) {
            if (!loaded(level, anchor) || !PlayerTradeFacilityAccess.isStatic(level, anchor)
                || !(level.getBlockEntity(anchor) instanceof ItemVaultBlockEntity part)) return null;
            BlockPos root = part.getController();
            if (root == null || !loaded(level, root)
                || !(level.getBlockEntity(root) instanceof ItemVaultBlockEntity vault)) return null;
            int width = vault.getWidth(), length = vault.getHeight();
            Direction.Axis axis = vault.getMainConnectionAxis();
            if (width < 1 || width > 3 || length < 1 || length > width * 3 || axis == Direction.Axis.Y) return null;
            var shape = new Shape(root.immutable(), root.offset(axis == Direction.Axis.X ? length - 1 : width - 1,
                width - 1, axis == Direction.Axis.Z ? length - 1 : width - 1));
            if (!shape.contains(anchor)) return null;
            for (BlockPos pos : BlockPos.betweenClosed(root, shape.maximum)) {
                if (!loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos)
                    || !(level.getBlockEntity(pos) instanceof ItemVaultBlockEntity member)
                    || !root.equals(member.getController())) return null;
            }
            return shape;
        }
    }
}
